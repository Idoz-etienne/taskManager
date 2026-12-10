package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.DelayEngine
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.core.StickerOutline
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import com.idoz.taskmanager.ui.dayMonthLabel
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.stickerState
import java.time.LocalDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.idoz.taskmanager.ui.components.HatchSwatch
import com.idoz.taskmanager.ui.components.hatched
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.core.DayPlan
import com.idoz.taskmanager.core.OccurrenceView
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.dayInitial
import com.idoz.taskmanager.ui.theme.DoneGreen
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.weekTitle
import kotlinx.coroutines.launch

private const val MAX_STICKERS_PER_DAY = 4

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onCreateTask: () -> Unit,
    onOpenTasks: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onEditTask: (Long) -> Unit = {},
    notificationsOff: Boolean = false,
    onEnableNotifications: () -> Unit = {},
    onOpenAbsences: () -> Unit = {},
    onOpenConflicts: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshToday()
        onPauseOrDispose { }
    }
    // Passage de minuit pendant que l'app est ouverte (US-19).
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            viewModel.onTick()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateTask,
                containerColor = Ink,
                contentColor = Color.White,
                modifier = Modifier.semantics { contentDescription = "Nouvelle tâche" },
            ) { Text("+", fontSize = 28.sp) }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Bonjour,",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    MainMenu(
                        conflicts = state.pendingConflicts,
                        onOpenTasks = onOpenTasks,
                        onOpenBackup = onOpenBackup,
                        onOpenAbsences = onOpenAbsences,
                        onOpenConflicts = onOpenConflicts,
                    )
                }
            }
            if (notificationsOff) {
                item { NotificationsBanner(onEnableNotifications) }
            }
            if (state.pendingConflicts > 0) {
                item { ConflictsBanner(state.pendingConflicts, onOpenConflicts) }
            }
            item {
                WeekHeader(
                    title = weekTitle(state.weekStart),
                    showToday = state.days.none { it.isToday },
                    onPrevious = viewModel::previousWeek,
                    onNext = viewModel::nextWeek,
                    onToday = viewModel::backToToday,
                )
            }
            item { WeekStrip(state.days, state.today, onDayClick = { selectedDay = it }) }
            item {
                Spacer(Modifier.height(8.dp))
                Text("À faire aujourd'hui", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (state.absentToday.isNotEmpty()) {
                item {
                    Text(
                        "Absence « ${state.absentToday.first().name} » : seules les tâches faisables hors domicile restent.",
                        color = Muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (state.loaded && state.todayItems.isEmpty()) {
                item {
                    Text(
                        if (state.absentToday.isNotEmpty()) {
                            "Rien à faire aujourd'hui."
                        } else {
                            "Rien de prévu aujourd'hui. Touchez + pour ajouter une tâche."
                        },
                        color = Muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(state.todayItems, key = { it.occurrenceId }) { item ->
                SwipeToDoneRow(
                    item = item,
                    late = Planner.isLate(item, state.today),
                    daysLeft = Planner.daysLeft(item, state.today),
                    onDone = {
                        viewModel.markDone(item.occurrenceId)
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            val result = snackbar.showSnackbar(
                                message = "« ${item.taskName} » faite",
                                actionLabel = "Annuler",
                                duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed) viewModel.undoDone(item.occurrenceId)
                        }
                    },
                )
            }
        }
    }

    val day = selectedDay?.let { d -> state.days.firstOrNull { it.date == d } }
    if (day != null) {
        DayDialog(
            day = day,
            today = state.today,
            onDismiss = { selectedDay = null },
            onPin = { occ, date ->
                viewModel.pinDay(occ.occurrenceId, date)
                selectedDay = null
            },
            onEdit = { occ ->
                selectedDay = null
                onEditTask(occ.taskId)
            },
        )
    }
}

/** Notifications coupées : sans elles, ni rappel du jour ni avis de décalage (US-23, US-25). */
@Composable
private fun NotificationsBanner(onEnable: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Text(
                "Notifications coupées : pas de rappel du jour.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onEnable) { Text("Activer") }
        }
    }
}

/** Conflits d'absence en attente (US-31) : bandeau tant qu'il en reste. */
@Composable
private fun ConflictsBanner(count: Int, onOpen: () -> Unit) {
    Surface(color = ConflictBackground, shape = RoundedCornerShape(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Text(
                if (count == 1) "1 conflit à arbitrer" else "$count conflits à arbitrer",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = ConflictText,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpen) { Text("Arbitrer") }
        }
    }
}

private val ConflictBackground = Color(0xFFFDF0E8)
private val ConflictText = Color(0xFF8A3E1E)

@Composable
private fun MainMenu(
    conflicts: Int,
    onOpenTasks: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbsences: () -> Unit,
    onOpenConflicts: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = "Menu" }) {
            Text("☰", fontSize = 22.sp, color = Ink)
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
                DropdownMenuItem(text = { Text("Conflits à arbitrer ($conflicts)") }, onClick = {
                    open = false
                    onOpenConflicts()
                })
            }
            DropdownMenuItem(text = { Text("Absences") }, onClick = {
                open = false
                onOpenAbsences()
            })
            DropdownMenuItem(text = { Text("Mes tâches") }, onClick = {
                open = false
                onOpenTasks()
            })
            DropdownMenuItem(text = { Text("Sauvegarde") }, onClick = {
                open = false
                onOpenBackup()
            })
        }
    }
}

/** Détail d'un jour : fixer ou retirer le jour d'un créneau, ouvrir une tâche. */
@Composable
private fun DayDialog(
    day: DayPlan,
    today: LocalDate,
    onDismiss: () -> Unit,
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
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StickerView(
                                occ.sticker,
                                status = occ.status,
                                size = 20.dp,
                                outline = Planner.outlineOn(occ, day.date, today),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(occ.taskName, style = MaterialTheme.typography.bodyLarge)
                                occurrenceDetail(occ, today)?.let { Text(it, color = Muted, fontSize = 12.sp) }
                                if (occ.pendingConflict) Text("Conflit avec une absence, à arbitrer", color = ConflictText, fontSize = 12.sp)
                            }
                        }
                        Row {
                            when {
                                Planner.isPinnedOn(occ, day.date) && occ.status == OccurrenceStatus.TODO ->
                                    TextButton(onClick = { onPin(occ, null) }) { Text("Retirer le jour fixé") }
                                occ.pinnedDate == null && Planner.canPin(occ, day.date, today) &&
                                    (occ.awayOk || day.absences.isEmpty()) ->
                                    TextButton(onClick = { onPin(occ, day.date) }) { Text("Fixer ce jour") }
                            }
                            TextButton(onClick = { onEdit(occ) }) { Text("Modifier la tâche") }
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

@Composable
private fun WeekHeader(
    title: String,
    showToday: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = onPrevious, modifier = Modifier.semantics { contentDescription = "Semaine précédente" }) {
            Text("‹", fontSize = 22.sp)
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (showToday) {
            TextButton(onClick = onToday) { Text("Aujourd'hui") }
        }
        TextButton(onClick = onNext, modifier = Modifier.semantics { contentDescription = "Semaine suivante" }) {
            Text("›", fontSize = 22.sp)
        }
    }
}

@Composable
private fun WeekStrip(days: List<DayPlan>, today: LocalDate, onDayClick: (LocalDate) -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White, tonalElevation = 0.dp, shadowElevation = 1.dp) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp)) {
            days.forEach { day -> DayColumn(day, today, Modifier.weight(1f), onClick = { onDayClick(day.date) }) }
        }
    }
}

@Composable
private fun DayColumn(day: DayPlan, today: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val absence = day.absences.firstOrNull()
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .hatched(absence?.hatch)
            .clickable(onClickLabel = "Voir le jour", onClick = onClick)
            .semantics {
                contentDescription = day.date.dayMonthLabel()
                if (absence != null) stateDescription = "absence « ${absence.name} »"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(day.date.dayInitial(), color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (day.isToday) Ink else Color.Transparent),
        ) {
            Text(
                day.date.dayOfMonth.toString(),
                color = if (day.isToday) Color.White else Ink,
                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
            )
        }
        Spacer(Modifier.height(6.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.heightIn(min = 20.dp),
        ) {
            val stickers = day.entries.map { it to Planner.outlineOn(it, day.date, today) } +
                day.ghosts.map { it to StickerOutline.GHOST }
            stickers.take(MAX_STICKERS_PER_DAY).forEach { (entry, outline) ->
                StickerView(
                    entry.sticker,
                    status = entry.status,
                    size = 16.dp,
                    contentDescription = entry.taskName,
                    outline = outline,
                    stateDescription = stickerState(entry.status, outline),
                )
            }
            val extra = stickers.size - MAX_STICKERS_PER_DAY
            if (extra > 0) Text("+$extra", fontSize = 11.sp, color = Muted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDoneRow(item: OccurrenceView, late: Boolean, daysLeft: Long?, onDone: () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.StartToEnd) {
                onDone()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromEndToStart = false,
        backgroundContent = {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DoneGreen)
                    .padding(horizontal = 20.dp),
            ) { Text("✓ Fait", color = Color.White, fontWeight = FontWeight.Bold) }
        },
    ) {
        Surface(shape = RoundedCornerShape(14.dp), color = Color.White, shadowElevation = 1.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                StickerView(item.sticker, size = 22.dp, outline = if (late) StickerOutline.LATE else StickerOutline.PLAIN)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.taskName, style = MaterialTheme.typography.bodyLarge)
                    val detail = when {
                        late -> "En retard : créneau terminé le ${item.endDate.shortLabel()}"
                        item.shifts > 0 -> "Décalée du ${item.originalDate.shortLabel()}" +
                            if (item.shifts >= DelayEngine.MAX_SHIFTS) " · dernier jour" else ""
                        daysLeft != null -> if (daysLeft <= 1L) "Dernier jour du créneau" else "Il vous reste $daysLeft j"
                        else -> null
                    }
                    if (detail != null) Text(detail, color = Muted, fontSize = 12.sp)
                }
                Text("→ glisser", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

/** Précision sous le nom d'une tâche dans le détail d'un jour. */
private fun occurrenceDetail(occ: OccurrenceView, today: LocalDate): String? = when {
    Planner.isLate(occ, today) -> "En retard : créneau du ${occ.date.shortLabel()} au ${occ.endDate.shortLabel()}"
    occ.isSlot -> "Créneau du ${occ.date.shortLabel()} au ${occ.endDate.shortLabel()}"
    occ.shifts > 0 -> "Décalée du ${occ.originalDate.shortLabel()}"
    occ.isFirm -> "Date ferme"
    else -> null
}
