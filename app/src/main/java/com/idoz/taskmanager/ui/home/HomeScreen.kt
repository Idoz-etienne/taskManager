package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.background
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
fun HomeScreen(viewModel: HomeViewModel, onCreateTask: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshToday()
        onPauseOrDispose { }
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
                Text("Bonjour,", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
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
            item { WeekStrip(state.days) }
            item {
                Spacer(Modifier.height(8.dp))
                Text("À faire aujourd'hui", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (state.loaded && state.todayItems.isEmpty()) {
                item {
                    Text(
                        "Rien de prévu aujourd'hui. Touchez + pour ajouter une tâche.",
                        color = Muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(state.todayItems, key = { it.occurrenceId }) { item ->
                SwipeToDoneRow(
                    item = item,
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
private fun WeekStrip(days: List<DayPlan>) {
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White, tonalElevation = 0.dp, shadowElevation = 1.dp) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp)) {
            days.forEach { day -> DayColumn(day, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun DayColumn(day: DayPlan, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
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
            day.entries.take(MAX_STICKERS_PER_DAY).forEach { entry ->
                StickerView(entry.sticker, status = entry.status, size = 16.dp, contentDescription = entry.taskName)
            }
            val extra = day.entries.size - MAX_STICKERS_PER_DAY
            if (extra > 0) Text("+$extra", fontSize = 11.sp, color = Muted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDoneRow(item: OccurrenceView, onDone: () -> Unit) {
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
                StickerView(item.sticker, size = 22.dp)
                Spacer(Modifier.width(14.dp))
                Text(item.taskName, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text("→ glisser", color = Muted, fontSize = 12.sp)
            }
        }
    }
}
