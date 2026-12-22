package com.idoz.taskmanager.increment11

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.BadgeCatalog
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.data.BackupFormat
import com.idoz.taskmanager.data.ImportParse
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Incrément 11 côté données : calcul et stockage des badges (BAD-01..03), popin (BAD-06),
 * galerie (BAD-04), outils de test (BAD-08), sauvegarde v3. Aujourd'hui : mardi 15 déc. 2026.
 */
@RunWith(AndroidJUnit4::class)
class BadgeRepositoryTest {

    private val env = TestEnv()
    private val other = TestEnv()
    // Sans `now` de TestEnv (1970) : la date de début d'Hokori serait en 1970.
    private fun repo(e: TestEnv) = TaskRepository(e.db, FixedClock(DEMO_DAY), badgeRandom = Random(1))
    private val repo = repo(env)

    @After fun tearDown() {
        env.close()
        other.close()
    }

    private suspend fun done(name: String) {
        repo.createOneOffTask(name, DEMO_DAY)
        repo.markDone(repo.todayItems().first { it.taskName == name }.occurrenceId)
    }

    @Test
    fun cocher_une_tache_gagne_premier_pas_non_vu_puis_vu() = runBlocking<Unit> {
        done("Arroser")
        val unseen = repo.badges.observeUnseen().first()
        assertTrue(unseen.any { it.code == "S01" && it.year == 2026 && it.on == DEMO_DAY })
        repo.badges.markSeen(unseen)
        assertTrue(repo.badges.observeUnseen().first().isEmpty())
        // Recalcul : rien n'est ajouté deux fois, rien n'est retiré.
        repo.refreshDay()
        assertEquals(unseen.size, repo.badges.state().earned.size)
    }

    @Test
    fun coche_depuis_un_jour_passe_compte_pour_deja_fait_R05() = runBlocking<Unit> {
        // Décision du 22 déc. : cocher depuis un jour passé du calendrier compte comme « Déjà faite ».
        repo.createOneOffTask("Arroser", DEMO_DAY)
        repo.createOneOffTask("Balai", DEMO_DAY)
        val items = repo.todayItems()
        repo.markDone(items.first { it.taskName == "Arroser" }.occurrenceId, fromPastDay = true)
        repo.markDone(items.first { it.taskName == "Balai" }.occurrenceId)
        val rows = env.db.occurrenceDao().forTask(items.first { it.taskName == "Arroser" }.taskId) +
            env.db.occurrenceDao().forTask(items.first { it.taskName == "Balai" }.taskId)
        assertEquals(listOf(true, false), rows.map { it.alreadyDone })
        assertEquals(1, com.idoz.taskmanager.core.BadgeEngine.score("R05", 2026, repo.badges.history(), DEMO_DAY))
    }

    @Test
    fun badge_gagne_jamais_retire() = runBlocking<Unit> {
        done("Arroser")
        repo.deleteTask(repo.badges.history().tasks.first().id)
        repo.refreshDay()
        assertTrue(repo.badges.state().has("S01", 2026))
    }

    @Test
    fun galerie_de_l_annee_sans_heritage() = runBlocking<Unit> {
        done("Arroser")
        val g = repo.badges.gallery()
        assertEquals(2026, g.current.year)
        assertEquals(12, g.current.yearly.size)
        assertTrue(g.current.earnedCount >= 1)
        assertFalse(g.showHeritage)
        assertTrue(g.past.isEmpty())
    }

    @Test
    fun outils_de_test_debloquer_effacer_retirer() = runBlocking<Unit> {
        repo.createOneOffTask("Arroser", DEMO_DAY.plusDays(1))
        repo.badges.unlockAll()
        val g = repo.badges.gallery()
        assertEquals(g.current.total, g.current.earnedCount)
        assertTrue(g.showHeritage)
        assertEquals(BadgeCatalog.heritage.size, g.heritage.count { it.earned })
        repo.badges.clearAll()
        assertTrue(repo.badges.state().earned.isEmpty())
        assertTrue(repo.badges.state().draws.isEmpty())
        repo.badges.redraw()
        assertTrue(repo.badges.state().draws.all { it.year == 2026 })
    }

    @Test
    fun sauvegarde_v3_exporte_et_reimporte_les_badges() = runBlocking<Unit> {
        done("Arroser")
        val json = repo.exportJson("0.11.0")
        val root = JSONObject(json)
        assertEquals(com.idoz.taskmanager.data.BackupFormat.FORMAT_VERSION, root.getInt("formatVersion"))
        val badges = root.getJSONObject("badges")
        assertTrue(badges.getJSONArray("earned").length() >= 1)
        assertEquals(DEMO_DAY.toString(), badges.getString("startDate"))

        val data = assertIs<ImportParse.Valid>(BackupFormat.parse(json)).data
        val target = repo(other)
        target.importBackup(data)
        val state = target.badges.state()
        assertTrue(state.has("S01", 2026))
        // Badges importés : déjà vus, pas de popin sur le nouveau téléphone.
        assertTrue(target.badges.observeUnseen().first().isEmpty())
    }

    @Test
    fun sauvegarde_sans_badges_recalcule_depuis_l_historique() = runBlocking<Unit> {
        done("Arroser")
        val root = JSONObject(repo.exportJson("0.10.0"))
        root.remove("badges")
        root.put("formatVersion", 2)
        val data = assertIs<ImportParse.Valid>(BackupFormat.parse(root.toString())).data
        val target = repo(other)
        target.importBackup(data)
        assertTrue(target.badges.state().has("S01", 2026))
        // Recalculés depuis l'historique : montrés dans la popin.
        assertTrue(target.badges.observeUnseen().first().any { it.code == "S01" })
    }

    @Test
    fun import_refuse_un_badge_inconnu() = runBlocking<Unit> {
        done("Arroser")
        val root = JSONObject(repo.exportJson("0.11.0"))
        root.getJSONObject("badges").getJSONArray("earned").getJSONObject(0).put("code", "Z99")
        assertIs<ImportParse.Invalid>(BackupFormat.parse(root.toString()))
    }
}
