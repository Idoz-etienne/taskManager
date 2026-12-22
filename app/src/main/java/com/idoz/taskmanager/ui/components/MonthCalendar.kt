package com.idoz.taskmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.RangeSelection
import com.idoz.taskmanager.core.RangeSelection.DayRole
import com.idoz.taskmanager.ui.monthTitle
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import java.time.LocalDate
import java.time.YearMonth
import com.idoz.taskmanager.ui.theme.palette
import androidx.compose.runtime.ReadOnlyComposable

/** Calendrier mensuel commun (formulaire tâche et absence) : glisser dessus change de mois. */
const val TAG_MONTH_CALENDAR = "month_calendar"

private val Band: Color
    @Composable @ReadOnlyComposable get() = palette.band
private val PastText: Color
    @Composable @ReadOnlyComposable get() = palette.pastText
private val ErrorRed: Color
    @Composable @ReadOnlyComposable get() = palette.error
private val FaultyFill: Color
    @Composable @ReadOnlyComposable get() = palette.faultyFill
private val FaultyText: Color
    @Composable @ReadOnlyComposable get() = palette.faultyText
private val WeekInitials = listOf("L", "M", "M", "J", "V", "S", "D")

/** Sélection, aujourd'hui et masque des hachures : carré à coins arrondis (inc.14 C2). */
private val CellShape = RoundedCornerShape(12.dp)
private val SWIPE_THRESHOLD = 48.dp

/**
 * Calendrier mensuel commun (inc.14 C2, maquette validée le 18 déc.), sur le modèle du
 * formulaire de tâche : en-tête « ‹ Décembre 2026 › », cases de 44 dp, premier et dernier jour
 * d'une plage en carré arrondi foncé avec une bande entre les deux, aujourd'hui cerclé, jours
 * d'absence hachurés, jours inactifs en gris. Glisser à gauche ou à droite change de mois.
 *
 * [roleOf] : place du jour dans la sélection ; [enabled] : jour touchable ; [canGoBack] : le
 * mois précédent est permis (bouton et glisser) ; [faultyDay] : jour fautif cerclé de rouge.
 */
@Composable
fun MonthCalendar(
    month: YearMonth,
    today: LocalDate,
    roleOf: (LocalDate) -> DayRole,
    enabled: (LocalDate) -> Boolean,
    absences: List<Absence>,
    canGoBack: Boolean,
    onMonthChange: (YearMonth) -> Unit,
    onTap: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    faultyDay: LocalDate? = null,
) {
    val currentMonth = rememberUpdatedState(month)
    val back = rememberUpdatedState(canGoBack)
    val change = rememberUpdatedState(onMonthChange)
    Column(
        modifier
            .fillMaxWidth()
            .testTag(TAG_MONTH_CALENDAR)
            .pointerInput(Unit) {
                val threshold = SWIPE_THRESHOLD.toPx()
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        when {
                            total > threshold && back.value -> change.value(currentMonth.value.minusMonths(1))
                            total < -threshold -> change.value(currentMonth.value.plusMonths(1))
                        }
                    },
                    onHorizontalDrag = { pointer, dx ->
                        pointer.consume()
                        total += dx
                    },
                )
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = { onMonthChange(month.minusMonths(1)) },
                enabled = canGoBack,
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
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        RangeSelection.monthGrid(month).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                week.forEachIndexed { column, day ->
                    Box(Modifier.weight(1f).height(44.dp)) {
                        if (day != null) {
                            DayCell(
                                day = day,
                                role = roleOf(day),
                                column = column,
                                isToday = day == today,
                                isPast = day.isBefore(today),
                                enabled = enabled(day),
                                absence = absences.filter { day in it }.maxByOrNull { it.id },
                                faulty = day == faultyDay,
                                onTap = onTap,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    role: DayRole,
    column: Int,
    isToday: Boolean,
    isPast: Boolean,
    enabled: Boolean,
    absence: Absence?,
    faulty: Boolean,
    onTap: (LocalDate) -> Unit,
) {
    val band = Band
    val endpoint = role == DayRole.START || role == DayRole.END || role == DayRole.SINGLE
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .drawBehind {
                // Bande de la plage, de centre à centre ; arrondie au bord de la semaine (lundi, dimanche).
                val (left, right) = when (role) {
                    DayRole.INSIDE -> 0f to size.width
                    DayRole.START -> size.width / 2 to size.width
                    DayRole.END -> 0f to size.width / 2
                    else -> return@drawBehind
                }
                val r = 12.dp.toPx()
                val roundLeft = column == 0 && role != DayRole.START
                val roundRight = column == 6 && role != DayRole.END
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left, 0f, right, size.height,
                            topLeftCornerRadius = if (roundLeft) CornerRadius(r) else CornerRadius.Zero,
                            topRightCornerRadius = if (roundRight) CornerRadius(r) else CornerRadius.Zero,
                            bottomRightCornerRadius = if (roundRight) CornerRadius(r) else CornerRadius.Zero,
                            bottomLeftCornerRadius = if (roundLeft) CornerRadius(r) else CornerRadius.Zero,
                        ),
                    )
                }
                drawPath(path, band)
            }
            .semantics {
                contentDescription = calendarDayLabel(day)
                val roleText = when (role) {
                    DayRole.START -> "premier jour"
                    DayRole.END -> "dernier jour"
                    DayRole.SINGLE -> "jour choisi"
                    DayRole.INSIDE -> "dans la période"
                    DayRole.NONE -> when {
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
                .clip(CellShape)
                .background(
                    when {
                        faulty -> FaultyFill
                        endpoint -> palette.button
                        else -> Color.Transparent
                    },
                )
                .then(if (faulty) Modifier.border(2.dp, ErrorRed, CellShape) else Modifier)
                .then(if (!endpoint && !faulty && absence != null) Modifier.hatched(absence.hatch) else Modifier)
                .then(if (isToday && !endpoint && !faulty) Modifier.border(1.5.dp, palette.ink, CellShape) else Modifier),
        ) {
            Text(
                day.dayOfMonth.toString(),
                fontSize = 15.sp,
                color = when {
                    faulty -> FaultyText
                    endpoint -> palette.onButton
                    !enabled -> PastText
                    isPast && role == DayRole.NONE -> PastText // touchable : début d'un créneau en cours
                    else -> palette.ink
                },
                fontWeight = if (endpoint || isToday || faulty) FontWeight.ExtraBold else FontWeight.Normal,
            )
        }
    }
}
