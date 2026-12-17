package com.idoz.taskmanager.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerAllocator
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Incrément 6 côté données : restauration d'un export (US-35) et choix de gommette (US-07).
 * Aujourd'hui : mardi 15 décembre 2026.
 */
@RunWith(AndroidJUnit4::class)
class ImportRepositoryTest {

    private val env = TestEnv()
    private val repo = env.repository
    private val other = TestEnv() // « nouveau téléphone »

    @After fun tearDown() {
        env.close()
        other.close()
    }

    private fun day(n: Int) = LocalDate.of(2026, 12, n)

    private suspend fun all(r: TaskRepository = repo): List<OccurrenceView> =
        r.observeBetween(DEMO_DAY.minusYears(1), DEMO_DAY.plusYears(1)).first()

    private fun valid(json: String): BackupData = assertIs<ImportParse.Valid>(BackupFormat.parse(json)).data

    private fun invalid(json: String): String = assertIs<ImportParse.Invalid>(BackupFormat.parse(json)).reason

    /** Jeu de données varié : récurrence, créneau fixé, faite, ferme, absence et conflit tranché. */
    private suspend fun sample() {
        repo.createTask("Balai", Schedule.Slot(day(14), day(20), Recurrence.EveryWeeks(1)))
        repo.createTask("Loyer", Schedule.Fixed(day(22), Recurrence.MonthlySameDate))
        repo.createTask("Poubelles", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(1)), firm = true, awayOk = true)
        val balai = all().first { it.taskName == "Balai" }
        repo.pinDay(balai.occurrenceId, day(16))
        repo.markDone(all().first { it.taskName == "Poubelles" && it.date == DEMO_DAY }.occurrenceId)
        repo.addAbsence("Vacances", day(21), day(30))
        repo.resolveConflicts(emptyMap())
    }

    @Test
    fun `export puis import sur un autre telephone - tout est restaure a l'identique`() = runBlocking {
        sample()
        // Inc.11 : comme à l'ouverture de l'app, badges et tirage à jour avant l'export (l'absence
        // ajoutée en dernier peut rendre une surprise impossible : remplacement dès septembre).
        repo.refreshDay()
        val json = repo.exportJson("0.6.0")
        other.repository.importBackup(valid(json))
        assertEquals(repo.observeTasks().first(), other.repository.observeTasks().first())
        assertEquals(all(), all(other.repository))
        assertEquals(repo.observeAbsences().first(), other.repository.observeAbsences().first())
        // Ré-export identique (hors date d'export).
        fun strip(s: String) = JSONObject(s).apply { remove("exportedAt") }.toString()
        assertEquals(strip(json), strip(other.repository.exportJson("0.6.0")))
    }

    @Test
    fun `l'import remplace les donnees existantes`() = runBlocking {
        sample()
        other.repository.createTask("Ancienne tâche", Schedule.Fixed(DEMO_DAY))
        other.repository.addAbsence("Ancienne absence", day(28), day(29))
        other.repository.importBackup(valid(repo.exportJson("0.6.0")))
        val names = other.repository.observeTasks().first().map { it.name }
        assertEquals(listOf("Balai", "Loyer", "Poubelles"), names)
        assertEquals(listOf("Vacances"), other.repository.observeAbsences().first().map { it.name })
        // Les nouvelles tâches reprennent après les identifiants importés.
        other.repository.createTask("Nouvelle", Schedule.Fixed(DEMO_DAY))
        assertEquals(4, other.repository.observeTasks().first().size)
    }

    @Test
    fun `apres l'import les statuts sont remis au jour courant`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(day(10))) // date flexible passée, jamais ouverte depuis
        val raw = JSONObject(repo.exportJson("0.6.0"))
        // Export d'un téléphone resté le 10 : l'occurrence est encore « à faire » le 10.
        raw.getJSONArray("occurrences").getJSONObject(0).put("start", "2026-12-10").put("end", "2026-12-10").put("shifts", 0).put("status", "TODO")
        other.repository.importBackup(valid(raw.toString()))
        // 2 décalages au plus (11, 12) puis manquée le 13 : rattrapage comme à l'ouverture de l'app.
        assertEquals(OccurrenceStatus.MISSED, all(other.repository).single().status)
    }

    @Test
    fun `export d'une version anterieure (increment 2, sans firm ni absences) accepte`() = runBlocking {
        val old = """
            {"format":"hokori-export","formatVersion":1,"appVersion":"0.2.0","exportedAt":"2026-12-10T08:00:00Z",
             "tasks":[{"id":3,"name":"Balai","sticker":{"shape":"STAR","color":"PEACH"},"type":"SLOT",
                       "start":"2026-12-14","end":"2026-12-20","recurrence":"WEEKS","intervalWeeks":1,
                       "active":true,"createdAt":"2026-12-10T08:00:00Z"}],
             "occurrences":[{"id":7,"taskId":3,"start":"2026-12-14","end":"2026-12-20","pinned":"2026-12-16",
                             "status":"TODO","doneAt":null}]}
        """.trimIndent()
        val data = valid(old)
        repo.importBackup(data)
        val task = repo.observeTasks().first().single()
        assertEquals(Schedule.Slot(day(14), day(20), Recurrence.EveryWeeks(1)), task.schedule)
        assertEquals(Sticker(StickerShape.STAR, StickerColor.PEACH), task.sticker)
        assertEquals(false, task.firm)
        assertEquals(false, task.awayOk)
        val first = all().first { it.date == day(14) }
        assertEquals(day(16), first.pinnedDate)
        assertTrue(all().size > 40) // horizon d'un an recréé
    }

    @Test
    fun `fichiers invalides refuses sans rien modifier`() = runBlocking {
        sample()
        val good = JSONObject(repo.exportJson("0.6.0"))
        fun mutate(f: JSONObject.() -> Unit) = JSONObject(good.toString()).apply(f).toString()
        assertTrue(invalid("pas du json").contains("JSON"))
        assertTrue(invalid("""{"format":"autre","formatVersion":1}""").contains("Hokori"))
        assertTrue(invalid(mutate { put("formatVersion", BackupFormat.FORMAT_VERSION + 1) }).contains("plus récente"))
        assertTrue(invalid(mutate { remove("tasks") }).contains("tasks"))
        invalid(mutate { getJSONArray("occurrences").getJSONObject(0).put("taskId", 999) })
        invalid(mutate { getJSONArray("occurrences").getJSONObject(0).put("status", "PEUT-ÊTRE") })
        invalid(mutate { getJSONArray("tasks").getJSONObject(0).put("name", "  ") })
        invalid(mutate { getJSONArray("tasks").getJSONObject(0).getJSONObject("sticker").put("shape", "LUNE") })
        invalid(mutate { getJSONArray("absences").getJSONObject(0).put("end", "2026-12-01") })
        invalid(mutate { getJSONArray("tasks").getJSONObject(0).put("start", "15/12/2026") })
        // Rien n'a été importé : les données d'origine sont intactes.
        assertEquals(3, repo.observeTasks().first().size)
    }

    // ------------------------------------------------------------------ US-07 choix de gommette

    private val heart = Sticker(StickerShape.HEART, StickerColor.AQUA)

    @Test
    fun `creer avec une gommette libre choisie`() = runBlocking {
        val allocation = repo.createTask("Plantes", Schedule.Fixed(DEMO_DAY), sticker = heart)
        assertEquals(heart, allocation.sticker)
        assertEquals(heart, repo.observeTasks().first().single().sticker)
    }

    @Test
    fun `gommette deja prise - attribution automatique`() = runBlocking {
        repo.createTask("Plantes", Schedule.Fixed(DEMO_DAY), sticker = heart)
        val second = repo.createTask("Linge", Schedule.Fixed(DEMO_DAY), sticker = heart)
        assertEquals(StickerAllocator.order.first(), second.sticker)
    }

    @Test
    fun `modifier la gommette - libre acceptee, prise refusee`() = runBlocking {
        repo.createTask("Plantes", Schedule.Fixed(DEMO_DAY), sticker = heart)
        repo.createTask("Linge", Schedule.Fixed(DEMO_DAY))
        val linge = repo.observeTasks().first().first { it.name == "Linge" }
        val star = Sticker(StickerShape.STAR, StickerColor.MAUVE)
        repo.updateTask(linge.id, "Linge", linge.schedule, sticker = star)
        assertEquals(star, repo.task(linge.id)!!.sticker)
        repo.updateTask(linge.id, "Linge", linge.schedule, sticker = heart) // prise par « Plantes »
        assertEquals(star, repo.task(linge.id)!!.sticker)
        // Sa propre gommette reste valable (aucun changement).
        repo.updateTask(linge.id, "Linge 2", linge.schedule, sticker = star)
        assertEquals(star, repo.task(linge.id)!!.sticker)
        // La gommette apparaît partout (occurrences).
        assertTrue(all().filter { it.taskName == "Linge 2" }.all { it.sticker == star })
    }
}
