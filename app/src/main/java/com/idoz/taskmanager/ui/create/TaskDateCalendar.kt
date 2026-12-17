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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.DatePick
import com.idoz.taskmanager.core.RangeSelection
import com.idoz.taskmanager.core.TaskForm
import com.idoz.taskmanager.ui.components.HatchSwatch
import com.idoz.taskmanager.ui.components.calendarDayLabel
import com.idoz.taskmanager.ui.components.hatched
import com.idoz.taskmanager.ui.monthTitle
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import java.time.LocalDate
import java.time.YearMonth

private val Band = Color(0xFFE3E7F0)
private val PastText = Color(0xFF959BA8)
private val Divider = Color(0xFFEEF0F4)
private val NoteGrey = Color(0xFF5B6273)
private val ErrorRed = Color(0xFFB3261E)
private val FaultyFill = Color(0xFFF4D5D5)
private val FaultyText = Color(0xFF8A1F1F)

/** Zone d'aide / d'erreur sous le calendrier (FORM-02). */
const val TAG_CALENDAR_NOTE = "calendar_note"

private val WeekInitials = listOf("L", "M", "M", "J", "V", "S", "D")

/**
 * Calendrier du formulaire de tâche (incrément 10, maquette validée le 17 déc.) : on touche
 * 1 jour pour une date fixe, 2 jours pour un créneau (bande entre les deux). Jours passés
 * grisés et inactifs, aujourd'hui cerclé, jours d'absence hachurés. Dessous, une zone fixe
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
            .background(Color.White)
            .border(1.dp, Color(0xFFE1E4EA), shape)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            // Pas de retour avant le mois en cours (aucune date passée à choisir), sauf date d'origine.
            val earliest = YearMonth.from((allowedPast + today).min())
            TextButton(
                onClick = { onMonthChange(month.minusMonths(1)) },
                enabled = month.isAfter(earliest),
                modifier = Modifier.semantics { contentDescription = "Mois précédent" },
            ) { Text("‹", fontSize = 22.sp) }
            Text(
                monthTitle(month),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { onMonthChange(month.plusMonths(1)) },
                modifier = Modifier.semantics { contentDescription = "Mois suivant" },
            ) { Text("›", fontSize = 22.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            WeekInitials.forEach {
                Text(
                    it,
                    color = Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val selection = RangeSelection(pick.start, pick.end ?: pick.start)
        RangeSelection.monthGrid(month).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                week.forEach { day ->
                    Box(Modifier.weight(1f).height(44.dp)) {
                        if (day != null) {
                            DayCell(
                                day = day,
                                role = if (pick.isEmpty) RangeSelection.DayRole.NONE else selection.roleOf(day),
                                isToday = day == today,
                                isPast = day.isBefore(today),
                                enabled = TaskForm.selectable(day, today, allowedPast),
                                absence = absences.filter { day in it }.maxByOrNull { it.id },
                                faulty = error != null && day == errorDay,
                                onTap = onTap,
                            )
                        }
                    }
                }
            }
        }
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

@Composable
private fun DayCell(
    day: LocalDate,
    role: RangeSelection.DayRole,
    isToday: Boolean,
    isPast: Boolean,
    enabled: Boolean,
    absence: Absence?,
    faulty: Boolean,
    onTap: (LocalDate) -> Unit,
) {
    val endpoint = role == RangeSelection.DayRole.START || role == RangeSelection.DayRole.END ||
        role == RangeSelection.DayRole.SINGLE
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .drawBehind {
                // Bande du créneau, de centre à centre entre le premier et le dernier jour.
                when (role) {
                    RangeSelection.DayRole.INSIDE -> drawRect(Band, Offset.Zero, Size(size.width, size.height))
                    RangeSelection.DayRole.START ->
                        drawRect(Band, Offset(size.width / 2, 0f), Size(size.width / 2, size.height))
                    RangeSelection.DayRole.END -> drawRect(Band, Offset.Zero, Size(size.width / 2, size.height))
                    else -> Unit
                }
            }
            .semantics {
                contentDescription = calendarDayLabel(day)
                val roleText = when (role) {
                    RangeSelection.DayRole.START -> "premier jour"
                    RangeSelection.DayRole.END -> "dernier jour"
                    RangeSelection.DayRole.SINGLE -> "jour choisi"
                    RangeSelection.DayRole.INSIDE -> "dans la période"
                    RangeSelection.DayRole.NONE -> when {
                        !enabled -> "indisponible"
                        isPast -> "passé"
                        else -> ""
                    }
                }
                stateDescription = listOf(roleText, if (absence != null) "absence" else "", if (faulty) "erreur" else "")
                    .filter { it.isNotEmpty() }
                    .joinToString(", ")
            }
            .clickable(enabled = enabled) { onTap(day) },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    when {
                        faulty -> FaultyFill
                        endpoint -> Ink
                        else -> Color.Transparent
                    },
                )
                .then(if (faulty) Modifier.border(2.dp, ErrorRed, CircleShape) else Modifier)
                .then(if (!endpoint && !faulty && absence != null) Modifier.hatched(absence.hatch) else Modifier)
                .then(if (isToday && !endpoint && !faulty) Modifier.border(1.5.dp, Ink, CircleShape) else Modifier),
        ) {
            Text(
                day.dayOfMonth.toString(),
                fontSize = 15.sp,
                color = when {
                    faulty -> FaultyText
                    endpoint -> Color.White
                    !enabled -> PastText
                    isPast && role == RangeSelection.DayRole.NONE -> PastText // touchable : début d'un créneau en cours
                    else -> Ink
                },
                fontWeight = if (endpoint || isToday || faulty) FontWeight.ExtraBold else FontWeight.Normal,
            )
        }
    }
}
