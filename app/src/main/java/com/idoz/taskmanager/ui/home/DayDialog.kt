package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.CatchUp
import com.idoz.taskmanager.core.DayPlan
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.core.StickerOutline
import com.idoz.taskmanager.ui.components.HatchSwatch
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.dayMonthLabel
import com.idoz.taskmanager.ui.dayMonthShort
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.palette
import java.time.LocalDate

/**
 * Détail d'un jour : fixer ou retirer le jour d'un créneau, ouvrir une tâche, marquer faite
 * (y compris en avance, US-36). Une erreur se corrige seulement avec « Annuler », juste après.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayDialog(
    day: DayPlan,
    today: LocalDate,
    canMarkDone: (OccurrenceView) -> Boolean,
    onDismiss: () -> Unit,
    onMarkDone: (OccurrenceView) -> Unit,
    onCatchUp: (OccurrenceView) -> Unit,
    onPin: (OccurrenceView, LocalDate?) -> Unit,
    onEdit: (OccurrenceView) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(day.date.dayMonthLabel()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                day.absences.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HatchSwatch(a.hatch)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.home_absence_named, a.name), color = palette.muted)
                    }
                }
                if (day.entries.isEmpty() && day.ghosts.isEmpty()) Text(stringResource(R.string.home_day_empty), color = palette.muted)
                day.entries.forEach { occ ->
                    // Nom et détail sur toute la largeur, actions dessous en colonnes fixes alignées à droite
                    // (inc.14 C3 ; 0.14.4 : les noms longs se coupaient lettre par lettre, variante A du 18 déc.).
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            StickerView(
                                occ.sticker,
                                status = occ.status,
                                size = 20.dp,
                                outline = Planner.outlineOn(occ, day.date, today),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(occ.taskName, style = MaterialTheme.typography.bodyLarge)
                                occurrenceDetail(occ, today)?.let { Text(it, color = palette.muted, fontSize = 12.sp) }
                                if (occ.pendingConflict) Text(stringResource(R.string.home_conflict_pending), color = ConflictText, fontSize = 12.sp)
                            }
                        }
                        val pin = when {
                            Planner.isPinnedOn(occ, day.date) && occ.status == OccurrenceStatus.TODO ->
                                DayAction(stringResource(R.string.home_unpin), stringResource(R.string.home_unpin_desc), DayActionIcon.UNPIN) { onPin(occ, null) }
                            occ.pinnedDate == null && Planner.canPin(occ, day.date, today) &&
                                (occ.awayOk || day.absences.isEmpty()) ->
                                DayAction(stringResource(R.string.home_pin), stringResource(R.string.home_pin_desc), DayActionIcon.PIN) { onPin(occ, day.date) }
                            else -> null
                        }
                        val done = when {
                            canMarkDone(occ) -> DayAction(stringResource(R.string.home_done), stringResource(R.string.home_done_desc), DayActionIcon.DONE, primary = true) { onMarkDone(occ) }
                            CatchUp.canCatchUp(occ, today) ->
                                DayAction(stringResource(R.string.home_done), stringResource(R.string.home_catch_up_desc), DayActionIcon.DONE, primary = true) { onCatchUp(occ) }
                            else -> null
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                            DayActionSlots(
                                pin = pin,
                                edit = DayAction(stringResource(R.string.home_edit), stringResource(R.string.home_edit_desc), DayActionIcon.EDIT) { onEdit(occ) },
                                done = done,
                            )
                        }
                    }
                }
                day.ghosts.forEach { occ ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StickerView(occ.sticker, size = 20.dp, outline = StickerOutline.GHOST)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(occ.taskName, style = MaterialTheme.typography.bodyLarge, color = palette.muted)
                            Text(stringResource(R.string.home_shifted_to, occ.date.shortLabel()), color = palette.muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
    )
}

/** Précision sous le nom d'une tâche dans le détail d'un jour. */
@Composable
private fun occurrenceDetail(occ: OccurrenceView, today: LocalDate): String? = catchUpDetail(occ, today) ?: when {
    Planner.isLate(occ, today) -> stringResource(R.string.home_detail_late_slot, occ.date.shortLabel(), occ.endDate.shortLabel())
    occ.isSlot -> stringResource(R.string.home_detail_slot, occ.date.shortLabel(), occ.endDate.shortLabel())
    occ.shifts > 0 -> stringResource(R.string.home_shifted_from, occ.originalDate.shortLabel())
    occ.isFirm -> stringResource(R.string.home_firm)
    else -> null
}

/** Rattrapage (incrément 13, RAT-01) : passe avant les autres détails. */
@Composable
internal fun catchUpDetail(occ: OccurrenceView, today: LocalDate): String? {
    val caughtUp = occ.caughtUpAt
    val until = occ.catchUpUntil
    return when {
        caughtUp != null -> stringResource(R.string.home_caught_up, caughtUp.toLocalDate().dayMonthShort(), caughtUp.toLocalTime().hourLabel())
        until != null && CatchUp.canCatchUp(occ, today) -> stringResource(R.string.home_catch_up_until, until.dayMonthShort())
        else -> null
    }
}
