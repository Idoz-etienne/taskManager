package com.idoz.taskmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.idoz.taskmanager.core.RangeSelection
import com.idoz.taskmanager.core.RangeSelection.DayRole
import com.idoz.taskmanager.ui.French
import com.idoz.taskmanager.ui.dayMonthLabel
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

private val Band = Color(0xFFDCE6F5)
private val WeekInitials = listOf("L", "M", "M", "J", "V", "S", "D")

/** « Du ven. 18 déc. au dim. 20 déc. », ou « Le ven. 18 déc. » pour un seul jour. */
fun rangeLabel(start: LocalDate, end: LocalDate): String =
    if (start == end) "Le ${start.shortLabel()}" else "Du ${start.shortLabel()} au ${end.shortLabel()}"

/** Libellé accessible d'un jour du calendrier (unique : année comprise). */
fun calendarDayLabel(day: LocalDate): String = "${day.dayMonthLabel()} ${day.year}"

/**
 * Sélecteur de plage sur un calendrier mensuel : on touche le premier jour, puis le dernier ;
 * la plage est surlignée (créneau d'une tâche, absence). Les jours avant [minDate] sont grisés.
 */
@Composable
fun DateRangeDialog(
    title: String,
    initialStart: LocalDate,
    initialEnd: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate) -> Unit,
    minDate: LocalDate? = null,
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (selection.isComplete) {
                        rangeLabel(selection.start!!, selection.end!!)
                    } else {
                        "Touchez le dernier jour"
                    },
                    color = Muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                RangeCalendar(
                    month = month,
                    selection = selection,
                    minDate = minDate,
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

@Composable
fun RangeCalendar(
    month: YearMonth,
    selection: RangeSelection,
    minDate: LocalDate?,
    onMonthChange: (YearMonth) -> Unit,
    onTap: (LocalDate) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = { onMonthChange(month.minusMonths(1)) },
                modifier = Modifier.semantics { contentDescription = "Mois précédent" },
            ) { Text("‹", fontSize = 22.sp) }
            val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, French).replaceFirstChar { it.titlecase(French) }
            Text(
                "$name ${month.year}",
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { onMonthChange(month.plusMonths(1)) },
                modifier = Modifier.semantics { contentDescription = "Mois suivant" },
            ) { Text("›", fontSize = 22.sp) }
        }
        Row(Modifier.fillMaxWidth()) {
            WeekInitials.forEach {
                Text(it, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        RangeSelection.monthGrid(month).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        if (day != null) {
                            DayCell(day, selection.roleOf(day), enabled = minDate == null || !day.isBefore(minDate), onTap)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, role: DayRole, enabled: Boolean, onTap: (LocalDate) -> Unit) {
    val endpoint = role == DayRole.START || role == DayRole.END || role == DayRole.SINGLE
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                // Bande de la plage, de centre à centre entre les extrémités.
                val h = size.height * 0.8f
                val top = (size.height - h) / 2
                when (role) {
                    DayRole.INSIDE -> drawRect(Band, Offset(0f, top), Size(size.width, h))
                    DayRole.START -> drawRect(Band, Offset(size.width / 2, top), Size(size.width / 2, h))
                    DayRole.END -> drawRect(Band, Offset(0f, top), Size(size.width / 2, h))
                    else -> Unit
                }
            }
            .semantics {
                contentDescription = calendarDayLabel(day)
                stateDescription = when (role) {
                    DayRole.START -> "premier jour"
                    DayRole.END -> "dernier jour"
                    DayRole.SINGLE -> "jour choisi"
                    DayRole.INSIDE -> "dans la période"
                    DayRole.NONE -> if (enabled) "" else "indisponible"
                }
            }
            .clickable(enabled = enabled) { onTap(day) },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize(0.8f)
                .clip(CircleShape)
                .background(if (endpoint) Ink else Color.Transparent)
                .padding(2.dp),
        ) {
            Text(
                day.dayOfMonth.toString(),
                color = when {
                    endpoint -> Color.White
                    !enabled -> Color(0xFFB8BBC2)
                    else -> Ink
                },
                fontWeight = if (endpoint) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}
