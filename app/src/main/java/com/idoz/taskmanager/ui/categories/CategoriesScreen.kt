package com.idoz.taskmanager.ui.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.ui.components.CategoryShapeView
import com.idoz.taskmanager.ui.components.ScreenPage
import com.idoz.taskmanager.ui.theme.palette

/** « Mes catégories » (US-46, US-51) : liste ; ajout et modification dans leur page ([CategoryFormScreen]). */
@Composable
fun CategoriesScreen(viewModel: CategoriesViewModel, onBack: () -> Unit, onCreate: () -> Unit, onEdit: (Long) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ScreenPage(
        stringResource(R.string.categories_title),
        onBack,
        spacing = 10.dp,
        link = stringResource(R.string.categories_new),
        onLink = onCreate,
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
            key(c.id) { CategoryRow(c, state.taskCounts[c.id] ?: 0) { onEdit(c.id) } }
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
