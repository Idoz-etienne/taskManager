package com.idoz.taskmanager.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.idoz.taskmanager.DEMO_DAY
import com.idoz.taskmanager.TestEnv
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.StickerAllocator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class TaskRepositoryTest {

    private val env = TestEnv()
    private val repo = env.repository

    @After fun tearDown() = env.close()

    private suspend fun day(date: java.time.LocalDate = DEMO_DAY) = repo.observeBetween(date, date).first()

    @Test
    fun `creer une tache ponctuelle materialise une occurrence a faire a sa date`() = runBlocking {
        val allocation = repo.createOneOffTask("Payer le loyer", DEMO_DAY)

        val occurrences = day()
        assertEquals(1, occurrences.size)
        with(occurrences.single()) {
            assertEquals("Payer le loyer", taskName)
            assertEquals(DEMO_DAY, date)
            assertEquals(OccurrenceStatus.TODO, status)
            assertEquals(allocation.sticker, sticker)
        }
        assertEquals(StickerAllocator.order.first(), allocation.sticker)
        assertFalse(allocation.isDuplicate)
    }

    @Test
    fun `le nom est normalise`() = runBlocking {
        repo.createOneOffTask("  Payer   le loyer ", DEMO_DAY)
        assertEquals("Payer le loyer", day().single().taskName)
    }

    @Test
    fun `un nom vide est refuse et rien n'est enregistre`() = runBlocking {
        assertFailsWith<IllegalArgumentException> { repo.createOneOffTask("   ", DEMO_DAY) }
        assertTrue(day().isEmpty())
    }

    @Test
    fun `deux taches recoivent des gommettes differentes`() = runBlocking {
        val a = repo.createOneOffTask("A", DEMO_DAY)
        val b = repo.createOneOffTask("B", DEMO_DAY)
        assertNotEquals(a.sticker, b.sticker)
        assertEquals(StickerAllocator.order[1], b.sticker)
    }

    @Test
    fun `la gommette annoncee avant creation est celle attribuee`() = runBlocking {
        repo.createOneOffTask("A", DEMO_DAY)
        val announced = repo.observeNextSticker().first()
        val allocated = repo.createOneOffTask("B", DEMO_DAY)
        assertEquals(announced, allocated)
    }

    @Test
    fun `la lecture par periode ne renvoie que les occurrences de la periode`() = runBlocking {
        repo.createOneOffTask("Avant", DEMO_DAY.minusDays(1))
        repo.createOneOffTask("Dedans", DEMO_DAY)
        repo.createOneOffTask("Apres", DEMO_DAY.plusDays(7))
        val week = repo.observeBetween(DEMO_DAY, DEMO_DAY.plusDays(6)).first()
        assertEquals(listOf("Dedans"), week.map { it.taskName })
    }

    @Test
    fun `marquer faite puis annuler`() = runBlocking {
        repo.createOneOffTask("Payer le loyer", DEMO_DAY)
        val id = day().single().occurrenceId

        repo.markDone(id)
        assertEquals(OccurrenceStatus.DONE, day().single().status)

        repo.undoDone(id)
        assertEquals(OccurrenceStatus.TODO, day().single().status)
    }

    @Test
    fun `marquer faite deux fois ne change rien et un id inconnu est ignore`() = runBlocking {
        repo.createOneOffTask("Payer le loyer", DEMO_DAY)
        val id = day().single().occurrenceId
        repo.markDone(id)
        repo.markDone(id)
        repo.markDone(9_999)
        repo.undoDone(9_999)
        assertEquals(OccurrenceStatus.DONE, day().single().status)
    }

    @Test
    fun `annuler sur une occurrence a faire ne change rien`() = runBlocking {
        repo.createOneOffTask("Payer le loyer", DEMO_DAY)
        val id = day().single().occurrenceId
        repo.undoDone(id)
        assertEquals(OccurrenceStatus.TODO, day().single().status)
    }
}
