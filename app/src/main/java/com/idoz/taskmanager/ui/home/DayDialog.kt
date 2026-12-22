package com.idoz.taskmanager.ui.home

import androidx.compose.material3.AlertDialog
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.core.StickerOutline
import com.idoz.taskmanager.ui.dayMonthLabel
import com.idoz.taskmanager.ui.dayMonthShort
import com.idoz.taskmanager.ui.shortLabel
import java.time.LocalDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.idoz.taskmanager.ui.components.HatchSwatch
import com.idoz.taskmanager.core.Absence
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.core.CatchUp
import com.idoz.taskmanager.core.DayPlan
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.theme.Muted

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
                        Text("Absence « ${a.name} »", color = Muted)
                    }
                }
                if (day.entries.isEmpty() && day.ghosts.isEmpty()) Text("Aucune tâche ce jour-là.", color = Muted)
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
                                occurrenceDetail(occ, today)?.let { Text(it, color = Muted, fontSize = 12.sp) }
                                if (occ.pendingConflict) Text("Conflit avec une absence, à arbitrer", color = ConflictText, fontSize = 12.sp)
                            }
                        }
                        val pin = when {
                            Planner.isPinnedOn(occ, day.date) && occ.status == OccurrenceStatus.TODO ->
                                DayAction("Retirer", "Retirer le jour fixé", DayActionIcon.UNPIN) { onPin(occ, null) }
                            occ.pinnedDate == null && Planner.canPin(occ, day.date, today) &&
                                (occ.awayOk || day.absences.isEmpty()) ->
                                DayAction("Fixer", "Fixer ce jour", DayActionIcon.PIN) { onPin(occ, day.date) }
                            else -> null
                        }
                        val done = when {
                            canMarkDone(occ) -> DayAction("Faite", "Marquer faite", DayActionIcon.DONE, primary = true) { onMarkDone(occ) }
                            CatchUp.canCatchUp(occ, today) ->
                                DayAction("Faite", "Je l'ai faite", DayActionIcon.DONE, primary = true) { onCatchUp(occ) }
                            else -> null
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                            DayActionSlots(
                                pin = pin,
                                edit = DayAction("Modifier", "Modifier la tâche", DayActionIcon.EDIT) { onEdit(occ) },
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
                            Text(occ.taskName, style = MaterialTheme.typography.bodyLarge, color = Muted)
                            Text("Décalée au ${occ.date.shortLabel()}", color = Muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
    )
}

/** Précision sous le nom d'une tâche dans le détail d'un jour. */
private fun occurrenceDetail(occ: OccurrenceView, today: LocalDate): String? = catchUpDetail(occ, today) ?: when {
    Planner.isLate(occ, today) -> "En retard : créneau du ${occ.date.shortLabel()} au ${occ.endDate.shortLabel()}"
    occ.isSlot -> "Créneau du ${occ.date.shortLabel()} au ${occ.endDate.shortLabel()}"
    occ.shifts > 0 -> "Décalée du ${occ.originalDate.shortLabel()}"
    occ.isFirm -> "Date ferme"
    else -> null
}

/** Rattrapage (incrément 13, RAT-01) : passe avant les autres détails. */
internal fun catchUpDetail(occ: OccurrenceView, today: LocalDate): String? {
    occ.caughtUpAt?.let { return "Rattrapée le ${it.toLocalDate().dayMonthShort()} à ${it.toLocalTime().hourLabel()}" }
    val until = occ.catchUpUntil
    return if (until != null && CatchUp.canCatchUp(occ, today)) "Rattrapable jusqu'au ${until.dayMonthShort()}" else null
}
