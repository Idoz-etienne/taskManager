package com.idoz.taskmanager.notify

import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.ShiftNotice
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals

/** Textes des notifications (US-23, US-25). */
class NotificationTextsTest {

    private val d15 = LocalDate.of(2026, 12, 15)
    private fun item(name: String) = OccurrenceView(
        1, 1, name, Sticker(StickerShape.values().first(), StickerColor.values().first()), d15, OccurrenceStatus.TODO,
    )

    @Test
    fun `rappel - une tache`() {
        assertEquals(NotificationTexts.Text("1 tâche aujourd'hui", "Balai"), NotificationTexts.reminder(listOf(item("Balai"))))
    }

    @Test
    fun `rappel - plusieurs taches`() {
        val text = NotificationTexts.reminder(listOf(item("Balai"), item("Lessive"), item("Loyer")))
        assertEquals("3 tâches aujourd'hui", text.title)
        assertEquals("Balai, Lessive, Loyer", text.body)
    }

    @Test
    fun `decalage a aujourd'hui`() {
        val text = NotificationTexts.shift(ShiftNotice(1, 7, "Arroser", d15, d15.plusDays(1), 1), today = d15.plusDays(1))
        assertEquals("« Arroser » décalée", text.title)
        assertEquals("Pas faite le mardi 15 décembre : reportée à aujourd'hui (mercredi 16 décembre).", text.body)
    }

    @Test
    fun `dernier decalage annonce`() {
        val text = NotificationTexts.shift(ShiftNotice(1, 7, "Arroser", d15, d15.plusDays(2), 2), today = d15.plusDays(2))
        assertEquals(
            "Pas faite le mardi 15 décembre : reportée à aujourd'hui (jeudi 17 décembre). Dernier report possible.",
            text.body,
        )
    }

    @Test
    fun `decalage a demain ou plus tard`() {
        val notice = ShiftNotice(1, 7, "Arroser", d15, d15.plusDays(1), 1)
        assertEquals(
            "Pas faite le mardi 15 décembre : reportée à demain (mercredi 16 décembre).",
            NotificationTexts.shift(notice, today = d15).body,
        )
    }
}
