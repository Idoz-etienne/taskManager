package com.idoz.taskmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.RangeSelection
import com.idoz.taskmanager.ui.dayMonthLabel
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.palette
import java.time.LocalDate
import java.time.YearMonth

/** « Du ven. 18 déc. au dim. 20 déc. », ou « Le ven. 18 déc. » pour un seul jour. */
fun rangeLabel(start: LocalDate, end: LocalDate): String =
    if (start == end) "Le ${start.shortLabel()}" else "Du ${start.shortLabel()} au ${end.shortLabel()}"

/** Libellé accessible d'un jour du calendrier (unique : année comprise). */
fun calendarDayLabel(day: LocalDate): String = "${day.dayMonthLabel()} ${day.year}"

/**
 * Calendrier d'une plage, dans la page (absence, 1.16.0) : on touche le premier jour, puis le
 * dernier. Les jours avant [minDate] sont grisés. Même grille que le formulaire de tâche
 * ([MonthCalendar]) ; les [absences] déjà prévues sont hachurées.
 */
@Composable
fun RangeCalendar(
    selection: RangeSelection,
    onTap: (LocalDate) -> Unit,
    today: LocalDate,
    minDate: LocalDate,
    absences: List<Absence>,
    modifier: Modifier = Modifier,
) {
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(selection.start ?: today).toString()) }
    val month = YearMonth.parse(monthText)
    val shape = RoundedCornerShape(16.dp)
    MonthCalendar(
        month = month,
        today = today,
        roleOf = selection::roleOf,
        enabled = { day -> !day.isBefore(minDate) },
        absences = absences,
        canGoBack = month.isAfter(YearMonth.from(minDate)),
        onMonthChange = { monthText = it.toString() },
        onTap = onTap,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.card)
            .border(1.dp, if (palette.dark) palette.chip else Color(0xFFE1E4EA), shape)
            .padding(8.dp),
    )
}
