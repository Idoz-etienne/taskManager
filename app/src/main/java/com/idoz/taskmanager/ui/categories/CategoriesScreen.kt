package com.idoz.taskmanager.ui.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.ui.components.CategoryDialog
import com.idoz.taskmanager.ui.components.CategoryShapeView
import com.idoz.taskmanager.ui.components.HeaderLink
import com.idoz.taskmanager.ui.components.ScreenPage
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.palette

/** Valeur de [editingId] pour une création. */
private const val NEW = 0L

/** « Catégories » (US-46, US-51) : liste, création, modification (nom, forme), suppression. */
@Composable
fun CategoriesScreen(viewModel: CategoriesViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Catégorie ouverte dans la boîte de dialogue : NEW pour une création, null si fermée.
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }

    ScreenPage(
        stringResource(R.string.categories_title),
        onBack,
        spacing = 10.dp,
        action = { HeaderLink(stringResource(R.string.categories_new)) { editingId = NEW } },
    ) {
        Text(
            stringResource(R.string.categories_intro),
            color = palette.muted,
            style = MaterialTheme.typography.bodySmall,
        )
        if (state.loaded && state.categories.isEmpty()) {
            Text(stringResource(R.string.categories_none), color = palette.muted, modifier = Modifier.padding(vertical = 16.dp))
        }
        state.categories.forEach { c ->
            key(c.id) { CategoryRow(c, state.taskCounts[c.id] ?: 0) { editingId = c.id } }
        }
    }

    editingId?.let { id ->
        val editing = state.categories.firstOrNull { it.id == id }
        if (id == NEW || editing != null) {
            CategoryDialog(
                existing = state.categories,
                editing = editing,
                defaultShape = state.nextShape,
                onDismiss = { editingId = null },
                onConfirm = { name, shape ->
                    if (editing == null) viewModel.create(name, shape) else viewModel.update(id, name, shape)
                    editingId = null
                },
                onDelete = editing?.let { { deletingId = it.id; editingId = null } },
            )
        }
    }

    deletingId?.let { id ->
        val category = state.categories.firstOrNull { it.id == id }
        if (category != null) {
            val count = state.taskCounts[id] ?: 0
            AlertDialog(
                onDismissRequest = { deletingId = null },
                title = { Text(stringResource(R.string.categories_delete_title, category.name)) },
                text = {
                    Text(
                        when (count) {
                            0 -> stringResource(R.string.categories_delete_empty)
                            1 -> stringResource(R.string.categories_delete_one)
                            else -> stringResource(R.string.categories_delete_many, count)
                        },
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.delete(id)
                        deletingId = null
                    }) { Text(stringResource(R.string.common_delete)) }
                },
                dismissButton = { TextButton(onClick = { deletingId = null }) { Text(stringResource(R.string.common_cancel)) } },
            )
        }
    }
}

@Composable
private fun CategoryRow(category: Category, tasks: Int, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.card,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            CategoryShapeView(category.shape, size = 22.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(category.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    when (tasks) {
                        0 -> stringResource(R.string.categories_tasks_none)
                        1 -> stringResource(R.string.categories_tasks_one)
                        else -> stringResource(R.string.categories_tasks_many, tasks)
                    },
                    color = palette.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
