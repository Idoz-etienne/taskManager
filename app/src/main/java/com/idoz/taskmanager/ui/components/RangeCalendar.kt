package com.idoz.taskmanager.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.RangeSelection
import com.idoz.taskmanager.ui.dayMonthLabel
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.Muted
import java.time.LocalDate
import java.time.YearMonth
import com.idoz.taskmanager.ui.theme.palette

/** « Du ven. 18 déc. au dim. 20 déc. », ou « Le ven. 18 déc. » pour un seul jour. */
fun rangeLabel(start: LocalDate, end: LocalDate): String =
    if (start == end) "Le ${start.shortLabel()}" else "Du ${start.shortLabel()} au ${end.shortLabel()}"

/** Libellé accessible d'un jour du calendrier (unique : année comprise). */
fun calendarDayLabel(day: LocalDate): String = "${day.dayMonthLabel()} ${day.year}"

/**
 * Sélecteur de plage sur un calendrier mensuel : on touche le premier jour, puis le dernier ;
 * la plage est surlignée (absence). Les jours avant [minDate] sont grisés. Même grille que le
 * formulaire de tâche ([MonthCalendar], inc.14 C2) ; les [absences] déjà prévues sont hachurées.
 */
@Composable
fun DateRangeDialog(
    title: String,
    initialStart: LocalDate,
    initialEnd: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate) -> Unit,
    today: LocalDate,
    minDate: LocalDate? = null,
    absences: List<Absence> = emptyList(),
) {
    var startText by rememberSaveable { mutableStateOf(initialStart.toString()) }
    var endText by rememberSaveable { mutableStateOf<String?>(initialEnd.toString()) }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(initialStart).toString()) }
    val selection = RangeSelection(LocalDate.parse(startText), endText?.let(LocalDate::parse))
    val month = YearMonth.parse(monthText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (selection.isComplete) {
                        rangeLabel(selection.start!!, selection.end!!)
                    } else {
                        "Touchez le dernier jour"
                    },
                    color = palette.muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                MonthCalendar(
                    month = month,
                    today = today,
                    roleOf = selection::roleOf,
                    enabled = { day -> minDate == null || !day.isBefore(minDate) },
                    absences = absences,
                    canGoBack = minDate == null || month.isAfter(YearMonth.from(minDate)),
                    onMonthChange = { monthText = it.toString() },
                    onTap = { day ->
                        val next = selection.tap(day)
                        startText = next.start.toString()
                        endText = next.end?.toString()
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val start = selection.start ?: return@TextButton
                onConfirm(start, selection.end ?: start)
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
