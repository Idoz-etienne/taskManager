package com.idoz.taskmanager

import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.ui.home.LeavingRow
import com.idoz.taskmanager.ui.home.withLeaving
import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals

/** Une tâche tout juste cochée garde sa place le temps de ses étincelles (22 déc.). */
class LeavingRowTest {

    private fun row(id: Long) = OccurrenceView(
        id, id, "T$id", Sticker(StickerShape.CIRCLE, StickerColor.BLUE), LocalDate.of(2026, 12, 22), OccurrenceStatus.TODO,
    )

    private fun ids(items: List<OccurrenceView>) = items.map { it.occurrenceId }

    @Test
    fun `la tache cochee reste a sa place`() {
        assertEquals(listOf(1L, 2L, 3L), ids(withLeaving(listOf(row(1), row(3)), listOf(LeavingRow(1, row(2))))))
        assertEquals(listOf(1L, 2L), ids(withLeaving(emptyList(), listOf(LeavingRow(1, row(2)), LeavingRow(0, row(1))))))
    }

    @Test
    fun `jamais deux fois la meme tache`() {
        assertEquals(listOf(1L, 2L), ids(withLeaving(listOf(row(1), row(2)), listOf(LeavingRow(0, row(1))))))
        assertEquals(listOf(1L), ids(withLeaving(listOf(row(1)), emptyList())))
    }

    @Test
    fun `place hors de la liste - a la fin`() {
        assertEquals(listOf(1L, 9L), ids(withLeaving(listOf(row(1)), listOf(LeavingRow(5, row(9))))))
    }
}
