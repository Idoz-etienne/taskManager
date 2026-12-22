package com.idoz.taskmanager.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.idoz.taskmanager.ui.components.opaqueChipColors
import com.idoz.taskmanager.ui.components.opaqueFieldColors
import com.idoz.taskmanager.ui.ActivityFormat
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Task
import com.idoz.taskmanager.ui.components.CategoryShapeView
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.summary
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.palette

/** « Mes tâches » (US-08) : recherche, filtres, accès à la modification. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    viewModel: TaskListViewModel,
    onBack: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onCreateTask: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.common_back)) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.tasks_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            // Second point d'entrée vers la création, là où on parcourt ses tâches.
            TextButton(onClick = onCreateTask) { Text(stringResource(R.string.tasks_new), color = palette.ink, fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(
            colors = opaqueFieldColors(),
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            label = { Text(stringResource(R.string.tasks_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
        ) {
            TaskFilter.entries.forEach { f ->
                FilterChip(
                    colors = opaqueChipColors(),
                    selected = state.filter == f,
                    onClick = { viewModel.onFilterChange(f) },
                    label = { Text(f.label) },
                )
            }
        }
        // Filtre par catégorie (US-50), seulement s'il existe des catégories.
        if (state.categories.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
            ) {
                FilterChip(
                    colors = opaqueChipColors(),
                    selected = state.categoryFilter == CategoryFilter.All,
                    onClick = { viewModel.onCategoryFilterChange(CategoryFilter.All) },
                    label = { Text(stringResource(R.string.tasks_all_categories)) },
                )
                state.categories.forEach { c ->
                    FilterChip(
                        colors = opaqueChipColors(),
                        selected = state.categoryFilter == CategoryFilter.Of(c.id),
                        onClick = { viewModel.onCategoryFilterChange(CategoryFilter.Of(c.id)) },
                        label = { Text(c.name) },
                        leadingIcon = { CategoryShapeView(c.shape, size = 16.dp) },
                    )
                }
                FilterChip(
                    colors = opaqueChipColors(),
                    selected = state.categoryFilter == CategoryFilter.Uncategorized,
                    onClick = { viewModel.onCategoryFilterChange(CategoryFilter.Uncategorized) },
                    label = { Text(stringResource(R.string.tasks_uncategorized)) },
                )
            }
        }
        if (state.loaded && state.tasks.isEmpty()) {
            Text(
                stringResource(if (state.total == 0) R.string.tasks_none else R.string.tasks_no_match),
                color = palette.muted,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Sections par catégorie puis « Sans catégorie » (US-50), dès qu'une catégorie existe.
            val sections = state.categories.isNotEmpty()
            state.groups.forEach { group ->
                if (sections) {
                    item(key = "section-${group.category?.id ?: 0}") {
                        SectionHeader(group.category?.name ?: stringResource(R.string.tasks_uncategorized), group.tasks.size)
                    }
                }
                items(group.tasks, key = { it.id }) { task -> TaskRow(task, state.today) { onOpenTask(task.id) } }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Text(
        stringResource(R.string.tasks_section, title, count),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = palette.muted,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

@Composable
private fun TaskRow(task: Task, today: java.time.LocalDate?, onClick: () -> Unit) {
    // F5 : en pause ou hors saison, la tâche reste à sa place mais estompée.
    val dormant = today != null && ActivityFormat.dormant(task.activity, today)
    val activity = today?.let { ActivityFormat.list(task.activity, it) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.card,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background, RoundedCornerShape(14.dp)).alpha(if (dormant) 0.55f else 1f).clickable(onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            StickerView(task.sticker, size = 22.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(task.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    task.schedule.summary() + if (task.firm) stringResource(R.string.tasks_firm_suffix) else "",
                    color = palette.muted,
                    fontSize = 12.sp,
                )
                if (activity != null) Text(activity, color = palette.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
