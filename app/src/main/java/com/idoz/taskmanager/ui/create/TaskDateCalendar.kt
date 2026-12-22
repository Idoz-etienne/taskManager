package com.idoz.taskmanager.ui.create

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.DatePick
import com.idoz.taskmanager.core.RangeSelection
import com.idoz.taskmanager.core.TaskForm
import com.idoz.taskmanager.ui.components.HatchSwatch
import com.idoz.taskmanager.ui.components.MonthCalendar
import java.time.LocalDate
import java.time.YearMonth
import com.idoz.taskmanager.ui.theme.palette
import androidx.compose.runtime.ReadOnlyComposable

private val Divider: Color
    @Composable @ReadOnlyComposable get() = palette.divider
private val NoteGrey: Color
    @Composable @ReadOnlyComposable get() = palette.note
private val ErrorRed: Color
    @Composable @ReadOnlyComposable get() = palette.error

/** Zone d'aide / d'erreur sous le calendrier (FORM-02). */
const val TAG_CALENDAR_NOTE = "calendar_note"

/**
 * Calendrier du formulaire de tâche (incrément 10, maquette validée le 17 déc.) : on touche
 * 1 jour pour une date fixe, 2 jours pour un créneau (bande entre les deux). Jours passés
 * grisés et inactifs, aujourd'hui cerclé, jours d'absence hachurés. Grille commune
 * [MonthCalendar] (inc.14 C2 : carrés arrondis, glisser pour changer de mois). Dessous, une zone fixe
 * (incrément 11, FORM-02) : erreur de date en rouge, sinon une astuce.
 */
@Composable
fun TaskDateCalendar(
    month: YearMonth,
    pick: DatePick,
    today: LocalDate,
    allowedPast: Set<LocalDate>,
    absences: List<Absence>,
    onMonthChange: (YearMonth) -> Unit,
    onTap: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    /** Erreur de date (en rouge à la place de l'astuce) et jour fautif, cerclé de rouge. */
    error: String? = null,
    errorDay: LocalDate? = null,
    /** Astuce à afficher (rang dans [FormTexts.TIPS]). */
    tip: Int = 0,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.card)
            .border(1.dp, if (palette.dark) palette.chip else Color(0xFFE1E4EA), shape)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        // Pas de retour avant le mois en cours (aucune date passée à choisir), sauf date d'origine.
        val earliest = YearMonth.from((allowedPast + today).min())
        val selection = RangeSelection(pick.start, pick.end ?: pick.start)
        MonthCalendar(
            month = month,
            today = today,
            roleOf = { day -> if (pick.isEmpty) RangeSelection.DayRole.NONE else selection.roleOf(day) },
            enabled = { day -> TaskForm.selectable(day, today, allowedPast) },
            absences = absences,
            canGoBack = month.isAfter(earliest),
            onMonthChange = onMonthChange,
            onTap = onTap,
            faultyDay = if (error != null) errorDay else null,
        )
        // Zone fixe sous le calendrier (FORM-02) : erreur de date, sinon astuce (absences en priorité).
        Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp).height(1.dp).background(Divider))
        val inMonth = absences.filter { it.end >= month.atDay(1) && it.start <= month.atEndOfMonth() }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                .testTag(TAG_CALENDAR_NOTE)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            when {
                error != null -> {
                    InfoIcon(ErrorRed)
                    Text(error, color = ErrorRed, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
                }
                inMonth.isNotEmpty() -> {
                    HatchSwatch(inMonth.minBy { it.start }.hatch, Modifier.padding(top = 2.dp))
                    Text(FormTexts.absenceTip(inMonth), color = NoteGrey, fontSize = 13.sp, lineHeight = 18.sp)
                }
                else -> {
                    InfoIcon(NoteGrey)
                    Text(FormTexts.TIPS[tip.mod(FormTexts.TIPS.size)], color = NoteGrey, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

/** Icône « i » cerclée (maquette FORM-02). */
@Composable
private fun InfoIcon(color: Color) {
    Canvas(Modifier.padding(top = 1.dp).size(18.dp)) {
        val u = size.width / 24f
        val stroke = Stroke(width = 2 * u, cap = StrokeCap.Round)
        drawCircle(color, radius = 9 * u, center = Offset(12 * u, 12 * u), style = stroke)
        drawLine(color, Offset(12 * u, 11 * u), Offset(12 * u, 16 * u), strokeWidth = 2 * u, cap = StrokeCap.Round)
        drawCircle(color, radius = 1.2f * u, center = Offset(12 * u, 8 * u))
    }
}
