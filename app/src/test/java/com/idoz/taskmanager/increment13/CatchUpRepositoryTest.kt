package com.idoz.taskmanager.increment13

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.data.BackupFormat
import com.idoz.taskmanager.data.ImportParse
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Incrément 13, PR 3 (0.13.2) : rattraper une tâche manquée côté données (RAT-01 à RAT-04). */
@RunWith(AndroidJUnit4::class)
class CatchUpRepositoryTest {

    private val env = TestEnv()
    private val clock = FixedClock(DEMO_DAY) // mardi 15 déc. 2026
    private val repo = TaskRepository(env.db, clock)

    @After fun tearDown() = env.close()

    private suspend fun view() = repo.observeBetween(DEMO_DAY, DEMO_DAY).first().single()

    /** Date ferme du 15 : manquée le 16. */
    private suspend fun missedFirm() {
        repo.createTask("Vitres", Schedule.Fixed(DEMO_DAY), firm = true)
        clock.date = DEMO_DAY.plusDays(1)
        repo.refreshStatuses()
    }

    @Test
    fun `RAT-02 jour de manque enregistre, delai de 7 jours`() = runBlocking<Unit> {
        missedFirm()
        val v = view()
        assertEquals(OccurrenceStatus.MISSED, v.status)
        assertEquals(DEMO_DAY.plusDays(1), v.missedOn)
        assertEquals(DEMO_DAY.plusDays(8), v.catchUpUntil)
        clock.date = DEMO_DAY.plusDays(9) // 24 déc. : trop tard
        assertFalse(repo.catchUp(v.occurrenceId))
        assertEquals(OccurrenceStatus.MISSED, view().status)
    }

    @Test
    fun `RAT-02 app ouverte plus tard - le jour de manque reste le lendemain de la date`() = runBlocking<Unit> {
        repo.createTask("Vitres", Schedule.Fixed(DEMO_DAY), firm = true)
        clock.date = DEMO_DAY.plusDays(5)
        repo.refreshStatuses()
        assertEquals(DEMO_DAY.plusDays(1), view().missedOn)
    }

    @Test
    fun `RAT-01 rattraper puis annuler`() = runBlocking<Unit> {
        missedFirm()
        clock.date = DEMO_DAY.plusDays(8) // 23 déc. : dernier jour
        clock.time = LocalTime.of(21, 5)
        val id = view().occurrenceId
        assertTrue(repo.catchUp(id))
        val done = view()
        assertEquals(OccurrenceStatus.DONE, done.status)
        assertEquals(DEMO_DAY.plusDays(8).atTime(21, 5), done.caughtUpAt)
        assertNull(done.catchUpUntil)
        assertFalse(repo.catchUp(id), "déjà rattrapée")

        repo.undoCatchUp(id)
        val back = view()
        assertEquals(OccurrenceStatus.MISSED, back.status)
        assertNull(back.caughtUpAt)
        assertEquals(DEMO_DAY.plusDays(1), back.missedOn, "le délai n'est pas relancé")
    }

    @Test
    fun `RAT-01 une occurrence a faire ou faite ne se rattrape pas`() = runBlocking<Unit> {
        repo.createTask("Vitres", Schedule.Fixed(DEMO_DAY), firm = true)
        val id = view().occurrenceId
        assertFalse(repo.catchUp(id))
        repo.markDone(id)
        assertFalse(repo.catchUp(id))
        repo.undoCatchUp(id) // sans effet sur une coche normale
        assertEquals(OccurrenceStatus.DONE, view().status)
    }

    @Test
    fun `RAT-04 sauvegarde format 6 - marqueur et jour de manque exportes puis relus`() = runBlocking<Unit> {
        missedFirm()
        repo.catchUp(view().occurrenceId)
        val json = repo.exportJson("0.13.2")
        val root = JSONObject(json)
        assertEquals(com.idoz.taskmanager.data.BackupFormat.FORMAT_VERSION, root.getInt("formatVersion"))
        val occ = root.getJSONArray("occurrences").getJSONObject(0)
        assertTrue(occ.getBoolean("caughtUp"))
        val parsed = assertIs<ImportParse.Valid>(BackupFormat.parse(json)).data.occurrences.single()
        assertTrue(parsed.caughtUp)
        assertNotNull(parsed.doneAt)

        // Une manquée garde son jour de manque ; une sauvegarde v5 (sans clés) : rien de rattrapé.
        occ.put("status", "MISSED").put("caughtUp", false).put("missedOn", DEMO_DAY.plusDays(1).toString())
        assertEquals(DEMO_DAY.plusDays(1).toEpochDay(), assertIs<ImportParse.Valid>(BackupFormat.parse(root.toString())).data.occurrences.single().missedOn)
        occ.put("status", "DONE").put("caughtUp", true)
        occ.remove("missedOn")
        occ.remove("caughtUp")
        root.put("formatVersion", 5)
        val old = assertIs<ImportParse.Valid>(BackupFormat.parse(root.toString())).data.occurrences.single()
        assertFalse(old.caughtUp)
        assertNull(old.missedOn)
    }
}
