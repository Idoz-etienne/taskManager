package com.idoz.taskmanager.f5

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.Activity
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Recurrence
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.BackupFormat
import com.idoz.taskmanager.data.ImportParse
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.Month
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** F5 côté données : saison et pause (base v8, sauvegarde format 7). Aujourd'hui : mardi 15 déc. 2026. */
@RunWith(AndroidJUnit4::class)
class ActivityRepositoryTest {

    private val env = TestEnv()
    private val other = TestEnv()
    private val repo = env.repository
    private val monday = LocalDate.of(2026, 12, 14)
    private val weeklySlot = Schedule.Slot(monday, monday.plusDays(6), Recurrence.EveryWeeks(1))
    private val aprSep = (4..9).map { Month.of(it) }.toSet()

    @After fun tearDown() {
        env.close()
        other.close()
    }

    private suspend fun all() = repo.observeBetween(DEMO_DAY.minusYears(1), DEMO_DAY.plusYears(2)).first()

    @Test
    fun `saison - creee d avril a septembre, lue avec la tache`() = runBlocking<Unit> {
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(1)), activity = Activity(seasonMonths = aprSep))
        val occ = all()
        assertTrue(occ.isNotEmpty())
        assertTrue(occ.all { it.date.month in aprSep })
        assertEquals(Activity(seasonMonths = aprSep), repo.observeTasks().first().single().activity)
    }

    @Test
    fun `pause - creneau en cours retire sans manquee, faites gardees, reprise selon la repetition`() = runBlocking<Unit> {
        repo.createTask("Balai", weeklySlot)
        val task = repo.observeTasks().first().single()
        val resume = LocalDate.of(2027, 1, 11)
        repo.updateTask(task.id, task.name, task.schedule, activity = Activity(resumeOn = resume))
        val occ = all()
        assertTrue(occ.none { it.date.isBefore(resume) && it.status == OccurrenceStatus.TODO })
        assertTrue(occ.none { it.status == OccurrenceStatus.MISSED })
        assertEquals(resume, occ.minOf { it.date })
        // Fin de la pause avant la date : la tâche revit dès la semaine en cours.
        repo.updateTask(task.id, task.name, task.schedule, activity = Activity.ALWAYS)
        assertEquals(monday, all().minOf { it.date })
    }

    @Test
    fun `tache ponctuelle - jamais de saison ni de pause`() = runBlocking<Unit> {
        repo.createTask("Vitres", Schedule.Fixed(DEMO_DAY), activity = Activity(resumeOn = DEMO_DAY.plusDays(30)))
        assertEquals(Activity.ALWAYS, repo.observeTasks().first().single().activity)
        assertEquals(1, all().size)
    }

    @Test
    fun `sauvegarde format 7 - saison et pause exportees puis importees`() = runBlocking<Unit> {
        val resume = LocalDate.of(2027, 2, 1)
        repo.createTask("Arroser", Schedule.Fixed(DEMO_DAY, Recurrence.EveryWeeks(1)), activity = Activity(seasonMonths = aprSep, resumeOn = resume))
        val json = repo.exportJson("1.4.0")
        with(JSONObject(json).getJSONArray("tasks").getJSONObject(0)) {
            assertEquals(Activity.seasonMask(aprSep), getInt("seasonMonths"))
            assertEquals("2027-02-01", getString("resumeOn"))
        }
        val data = assertIs<ImportParse.Valid>(BackupFormat.parse(json)).data
        other.repository.importBackup(data)
        assertEquals(Activity(seasonMonths = aprSep, resumeOn = resume), other.repository.observeTasks().first().single().activity)
        // Format 6 (sans les clés) : toute l'année, sans pause.
        val old = JSONObject(json).apply {
            put("formatVersion", 6)
            getJSONArray("tasks").getJSONObject(0).apply { remove("seasonMonths"); remove("resumeOn") }
        }
        val oldData = assertIs<ImportParse.Valid>(BackupFormat.parse(old.toString())).data
        other.repository.importBackup(oldData)
        assertEquals(Activity.ALWAYS, other.repository.observeTasks().first().single().activity)
    }
}
