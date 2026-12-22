package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.PeriodKind
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.label

@Composable
internal fun MainMenu(
    conflicts: Int,
    onOpenTasks: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenBadges: () -> Unit,
    onOpenAbsences: () -> Unit,
    onOpenConflicts: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val menuLabel = stringResource(R.string.home_menu)
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = menuLabel }) {
            Text("☰", fontSize = 22.sp, color = palette.ink)
            if (conflicts > 0) {
                // Badge : conflits à arbitrer.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(start = 2.dp).size(18.dp).clip(CircleShape).background(ConflictText),
                ) { Text(conflicts.toString(), color = Color.White, fontSize = 11.sp) }
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (conflicts > 0) {
                DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_conflicts, conflicts)) }, onClick = {
                    open = false
                    onOpenConflicts()
                })
            }
            // Libellés sans « Mes » (décision du 16 déc.) ; les titres d'écran gardent « Mes tâches ».
            DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_tasks)) }, onClick = {
                open = false
                onOpenTasks()
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_categories)) }, onClick = {
                open = false
                onOpenCategories()
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_absences)) }, onClick = {
                open = false
                onOpenAbsences()
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_stats)) }, onClick = {
                open = false
                onOpenStats()
            })
            // Incrément 11 : entrée « Badges » juste après Statistiques (lot 3).
            DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_badges)) }, onClick = {
                open = false
                onOpenBadges()
            })
            // Incrément 12 : « Sauvegarde » déplacée dans les Réglages (menu allégé).
            DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_settings)) }, onClick = {
                open = false
                onOpenSettings()
            })
        }
    }
}

/** Bouton + (US-18) : « Nouvelle tâche » ou « Nouvelle absence », pré-remplies sur la période affichée. */
@Composable
internal fun AddButton(onNewTask: () -> Unit, onNewAbsence: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val addLabel = stringResource(R.string.home_add)
    Box {
        FloatingActionButton(
            onClick = { open = true },
            containerColor = palette.button,
            contentColor = palette.onButton,
            modifier = Modifier.semantics { contentDescription = addLabel },
        ) { Text("+", fontSize = 28.sp) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.home_new_task)) }, onClick = {
                open = false
                onNewTask()
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.absences_new)) }, onClick = {
                open = false
                onNewAbsence()
            })
        }
    }
}

/** Bascule Semaine / Mois (US-16). */
@Composable
internal fun ViewToggle(view: PeriodKind, onSelect: (PeriodKind) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palette.chip).padding(3.dp),
    ) {
        listOf(PeriodKind.WEEK to stringResource(R.string.home_week), PeriodKind.MONTH to stringResource(R.string.home_month)).forEach { (kind, label) ->
            val selected = kind == view
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) palette.card else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(kind) })
                    .padding(vertical = 8.dp),
            ) {
                Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) palette.ink else palette.muted)
            }
        }
    }
}
