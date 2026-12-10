package com.idoz.taskmanager.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.ConflictKind
import com.idoz.taskmanager.core.ConflictOption
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Incrément 5 côté données : US-06, US-26, US-28 à US-33 (base Room, horloge avancée à la main).
 * Absence de référence : « Vacances », du lundi 21 au dimanche 27 décembre 2026 ; aujourd'hui mardi 15.
 */
@RunWith(AndroidJUnit4::class)
class AbsenceRepositoryTest {

    private val conflictEvents = mutableListOf<Pair<Int, Int>>()
    private val env = TestEnv(
        events = object : OccurrenceEvents {
            override fun onConflicts(created: Int, pending: Int) {
                conflictEvents += created to pending
            }
        },
    )
    private val repo = env.repository

    @After fun tearDown() = env.close()

    private fun day(n: Int) = LocalDate.of(2026, 12, n)
    private fun jan(n: Int) = LocalDate.of(2027, 1, n)

    private suspend fun all(): List<OccurrenceView> =
        repo.observeBetween(DEMO_DAY.minusYears(1), DEMO_DAY.plusYears(1)).first()

    /** Occurrence de [name] qui se trouve (actuellement) le jour [date]. */
    private suspend fun at(name: String, date: LocalDate) = all().single { it.taskName == name && it.date == date }

    private suspend fun holidays() = repo.addAbsence("Vacances", day(21), day(27))

    private suspend fun openOn(date: LocalDate) {
        env.clock.date = date
        repo.refreshDay()
    }

    private suspend fun conflicts() = repo.observeConflicts().first()

    @Test
    fun `hors domicile - jamais touchee, memorise sur la tache (non par defaut)`() = runBlocking {
        repo.createTask("Courses", Schedule.Fixed(day(22)), awayOk = true)
        repo.createTask("Loyer", Schedule.Fixed(day(22)), firm = true)
        holidays()
        assertEquals(OccurrenceStatus.TODO, at("Courses", day(22)).status)
        assertFalse(at("Courses", day(22)).pendingConflict)
        assertTrue(at("Loyer", day(22)).pendingConflict)
        val tasks = repo.observeTasks().first().associateBy { it.name }
        assertTrue(tasks.getValue("Courses").awayOk)
        assertFalse(tasks.getValue("Loyer").awayOk)
    }

    @Test
    fun `regle generale - hebdomadaire annulee, toutes les 2 semaines en conflit apres par defaut`() = runBlocking {
        repo.createTask("Balai", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)))
        repo.createTask("Draps", Schedule.Fixed(day(8), Recurrence.EveryWeeks(2)))
        holidays()
        assertEquals(OccurrenceStatus.CANCELLED, at("Balai", day(21)).status)
        assertEquals(OccurrenceStatus.TODO, at("Balai", day(28)).status)
        val c = conflicts().single()
        assertEquals("Draps", c.occurrence.taskName)
        assertEquals(ConflictKind.FLEXIBLE_DATE, c.conflict.kind)
        assertEquals(ConflictOption.AFTER, c.conflict.default)
        assertEquals(listOf("Vacances"), c.absences.map { it.name })
        assertEquals(listOf(1 to 1), conflictEvents)
    }

    @Test
    fun `creneau - entierement couvert annule, en partie couvert reduit aux jours libres`() = runBlocking {
        repo.createTask("Ménage", Schedule.Slot(day(14), day(16), Recurrence.EveryWeeks(1)))
        repo.createTask("Salle de bain", Schedule.Slot(day(17), day(22)))
        holidays()
        val menage = all().single { it.taskName == "Ménage" && it.date == day(21) }
        assertEquals(OccurrenceStatus.CANCELLED, menage.status)
        val sdb = all().single { it.taskName == "Salle de bain" }
        assertEquals(day(17), sdb.date)
        assertEquals(day(20), sdb.endDate)
        assertEquals(OccurrenceStatus.TODO, sdb.status)
    }

    @Test
    fun `arbitrage - apres deplace, annulee, choix par defaut si rien n est coche`() = runBlocking {
        repo.createTask("Relevé", Schedule.Fixed(day(22)), firm = true)
        repo.createTask("Poubelles", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)), firm = true)
        repo.createTask("Facture", Schedule.Fixed(day(23)))
        holidays()
        val byName = conflicts().associateBy { it.occurrence.taskName }
        assertEquals(setOf("Relevé", "Poubelles", "Facture"), byName.keys)
        assertEquals(ConflictOption.BEFORE, byName.getValue("Relevé").conflict.default)
        assertEquals(ConflictOption.CANCEL, byName.getValue("Poubelles").conflict.default)
        assertFalse(byName.getValue("Poubelles").conflict.choice(ConflictOption.AFTER)!!.available)

        repo.resolveConflicts(
            mapOf(
                byName.getValue("Relevé").occurrence.occurrenceId to ConflictOption.AFTER,
                // « Après » grisé : le choix par défaut s'applique.
                byName.getValue("Poubelles").occurrence.occurrenceId to ConflictOption.AFTER,
            ),
        )
        assertEquals(OccurrenceStatus.TODO, at("Relevé", day(28)).status)
        assertEquals(OccurrenceStatus.CANCELLED, at("Poubelles", day(21)).status)
        assertEquals(OccurrenceStatus.TODO, at("Facture", day(28)).status) // défaut « Après »
        assertTrue(conflicts().isEmpty())
        assertEquals(0 to 0, conflictEvents.last())
    }

    @Test
    fun `choix par defaut applique seul a l echeance - et rattrape si l app n a pas ete ouverte`() = runBlocking {
        repo.createTask("Facture", Schedule.Fixed(day(23)))
        repo.createTask("Relevé", Schedule.Fixed(day(22)), firm = true)
        holidays()
        openOn(day(19))
        assertEquals(2, conflicts().size)
        // App rouverte le 24 seulement : « Relevé » (avant, échéance le 20) déplacé au 20 puis
        // manqué (date ferme passée) ; « Facture » (après, échéance le 23) déplacée au 28.
        openOn(day(24))
        assertTrue(conflicts().isEmpty())
        assertEquals(OccurrenceStatus.MISSED, at("Relevé", day(20)).status)
        assertEquals(OccurrenceStatus.TODO, at("Facture", day(28)).status)
    }

    @Test
    fun `supprimer l absence - les occurrences reviennent a leur date d origine`() = runBlocking {
        repo.createTask("Balai", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)))
        repo.createTask("Facture", Schedule.Fixed(day(23)))
        val id = holidays()
        repo.resolveConflicts(emptyMap()) // Facture → 28
        assertEquals(OccurrenceStatus.CANCELLED, at("Balai", day(21)).status)
        repo.deleteAbsence(id)
        assertEquals(OccurrenceStatus.TODO, at("Balai", day(21)).status)
        assertEquals(OccurrenceStatus.TODO, at("Facture", day(23)).status)
        assertTrue(repo.observeAbsences().first().isEmpty())
    }

    @Test
    fun `raccourcir l absence - les conflits encore pertinents sont reproposes`() = runBlocking {
        repo.createTask("Facture", Schedule.Fixed(day(23)))
        repo.createTask("Relevé", Schedule.Fixed(day(26)), firm = true)
        val id = holidays()
        repo.resolveConflicts(emptyMap())
        repo.updateAbsence(id, "Vacances", day(21), day(24))
        // Facture (23) toujours dans l'absence : de nouveau à arbitrer ; Relevé (26) libéré.
        assertEquals(listOf("Facture"), conflicts().map { it.occurrence.taskName })
        assertEquals(OccurrenceStatus.TODO, at("Relevé", day(26)).status)
        assertFalse(at("Relevé", day(26)).pendingConflict)
    }

    @Test
    fun `une absence ne touche pas aux autres decisions`() = runBlocking {
        repo.createTask("Facture", Schedule.Fixed(day(23)))
        holidays()
        repo.resolveConflicts(mapOf(conflicts().single().occurrence.occurrenceId to ConflictOption.BEFORE))
        repo.addAbsence("Lyon", day(17), day(18))
        assertEquals(OccurrenceStatus.TODO, at("Facture", day(20)).status)
        assertTrue(conflicts().isEmpty())
    }

    @Test
    fun `tache creee apres l absence - conflit detecte a la creation`() = runBlocking {
        holidays()
        conflictEvents.clear()
        repo.createTask("Relevé", Schedule.Fixed(day(22)), firm = true)
        assertEquals(1, conflicts().size)
        assertEquals(listOf(1 to 1), conflictEvents)
    }

    @Test
    fun `passer une tache en hors domicile defait ses adaptations`() = runBlocking {
        repo.createTask("Balai", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)))
        holidays()
        val id = repo.observeTasks().first().single().id
        repo.updateTask(id, "Balai", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)), awayOk = true)
        assertEquals(OccurrenceStatus.TODO, at("Balai", day(21)).status)
        repo.updateTask(id, "Balai", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)), awayOk = false)
        assertEquals(OccurrenceStatus.CANCELLED, at("Balai", day(21)).status)
    }

    @Test
    fun `modifier la planification d une tache touchee ne laisse pas d occurrence annulee orpheline`() = runBlocking {
        repo.createTask("Balai", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)))
        holidays()
        val id = repo.observeTasks().first().single().id
        repo.updateTask(id, "Balai", Schedule.Fixed(day(15), Recurrence.EveryWeeks(1)))
        val balai = all().filter { it.taskName == "Balai" && !it.date.isBefore(DEMO_DAY) }
        assertEquals(listOf(day(15), day(22), day(29)), balai.map { it.date }.take(3))
        assertEquals(OccurrenceStatus.CANCELLED, at("Balai", day(22)).status)
        assertTrue(balai.none { it.date == day(21) })
    }

    @Test
    fun `supprimer une tache efface aussi ses occurrences annulees a venir`() = runBlocking {
        repo.createTask("Balai", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)))
        holidays()
        repo.deleteTask(repo.observeTasks().first().single().id)
        assertTrue(all().none { it.taskName == "Balai" && !it.date.isBefore(DEMO_DAY) })
    }

    @Test
    fun `une date flexible n est pas decalee dans l absence - manquee`() = runBlocking {
        repo.createTask("Arroser", Schedule.Fixed(day(20)))
        holidays()
        openOn(day(21))
        assertEquals(OccurrenceStatus.MISSED, at("Arroser", day(20)).status)
    }

    @Test
    fun `pendant l absence - liste du jour limitee aux taches hors domicile, rien a fixer`() = runBlocking {
        repo.createTask("Courses", Schedule.Fixed(day(21), Recurrence.EveryWeeks(1)), awayOk = true)
        repo.createTask("Plantes", Schedule.Slot(day(21), day(27)), awayOk = true)
        repo.createTask("Ménage", Schedule.Slot(day(14), day(29)))
        holidays()
        openOn(day(21))
        assertEquals(setOf("Courses", "Plantes"), repo.todayItems().map { it.taskName }.toSet())
        // Jour fixé : refusé dans l'absence pour une tâche domicile uniquement.
        val menage = all().single { it.taskName == "Ménage" }
        repo.pinDay(menage.occurrenceId, day(22))
        assertEquals(null, all().single { it.taskName == "Ménage" }.pinnedDate)
        assertEquals("Vacances", repo.absenceStartingToday()?.first?.name)
        assertEquals(day(27), repo.absenceStartingToday()?.second)
    }

    @Test
    fun `l horizon prolonge applique les absences deja saisies`() = runBlocking {
        repo.addAbsence("Été", LocalDate.of(2027, 12, 20), LocalDate.of(2027, 12, 31))
        repo.createTask("Balai", Schedule.Fixed(day(14), Recurrence.EveryWeeks(1)))
        // Le 1er janvier, l'horizon d'un an atteint fin décembre 2027.
        openOn(jan(1))
        val inSummer = repo.observeBetween(LocalDate.of(2027, 12, 20), LocalDate.of(2027, 12, 31)).first()
            .filter { it.taskName == "Balai" }
        assertTrue(inSummer.isNotEmpty())
        assertTrue(inSummer.all { it.status == OccurrenceStatus.CANCELLED })
    }

    @Test
    fun `export - absences, hors domicile et decisions de conflit`() = runBlocking {
        repo.createTask("Facture", Schedule.Fixed(day(23)), awayOk = false)
        holidays()
        repo.resolveConflicts(emptyMap())
        val root = JSONObject(repo.exportJson("0.5.0"))
        val absence = root.getJSONArray("absences").getJSONObject(0)
        assertEquals("Vacances", absence.getString("name"))
        assertEquals("2026-12-21", absence.getString("start"))
        assertEquals("2026-12-27", absence.getString("end"))
        assertFalse(root.getJSONArray("tasks").getJSONObject(0).getBoolean("awayOk"))
        val occ = root.getJSONArray("occurrences").getJSONObject(0)
        assertEquals("AFTER", occ.getString("awayAction"))
        assertEquals("2026-12-28", occ.getString("start"))
        assertEquals("2026-12-23", occ.getJSONObject("origin").getString("start"))
    }

    @Test
    fun `absence invalide refusee`() = runBlocking {
        val r = runCatching { repo.addAbsence("x", day(10), day(12)) }
        assertTrue(r.isFailure)
        repo.addAbsence("  ", day(16), day(16))
        assertEquals("Absence", repo.observeAbsences().first().single().name)
    }
}
