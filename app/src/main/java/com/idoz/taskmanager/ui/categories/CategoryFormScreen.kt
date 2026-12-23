package com.idoz.taskmanager.ui.categories

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.ui.components.CategoryShapeView
import com.idoz.taskmanager.ui.components.QuitDialog
import com.idoz.taskmanager.ui.components.ScreenPage
import com.idoz.taskmanager.ui.components.UNDO_MS
import com.idoz.taskmanager.ui.components.UndoBar
import com.idoz.taskmanager.ui.components.mainButtonColors
import com.idoz.taskmanager.ui.components.opaqueFieldColors
import com.idoz.taskmanager.ui.create.clearFocusOnTapOutside
import com.idoz.taskmanager.ui.theme.label
import com.idoz.taskmanager.ui.theme.palette
import kotlinx.coroutines.delay

/**
 * « Nouvelle catégorie » et « Modifier la catégorie » (1.17.0, maquette validée le 23 déc.) : une
 * page, comme la tâche et l'absence. En modification, chaque changement est enregistré tout de
 * suite. [onDone] : la page se ferme, avec la catégorie si elle vient d'être créée.
 */
@Composable
fun CategoryFormScreen(viewModel: CategoriesViewModel, onBack: () -> Unit, onDone: (created: Category?) -> Unit) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val editing = form.editingId != null
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmQuit by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(form.finished) { if (form.finished) onDone(form.created) }
    form.undo?.let { notice -> LaunchedEffect(notice.id) { delay(UNDO_MS); viewModel.dismissUndo(notice.id) } }

    val leave = {
        when {
            editing -> viewModel.leave()
            form.dirty -> confirmQuit = true
            else -> onBack()
        }
    }
    BackHandler(onBack = leave)

    val focusManager = LocalFocusManager.current
    var nameBounds by remember { mutableStateOf<Rect?>(null) }
    Box(Modifier.fillMaxSize()) {
        ScreenPage(
            stringResource(if (editing) R.string.category_edit else R.string.category_new),
            onBack = leave,
            spacing = 14.dp,
            modifier = Modifier.clearFocusOnTapOutside(focusManager) { nameBounds },
        ) {
            if (editing) {
                Text(stringResource(R.string.edit_autosave_note), color = palette.muted, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedTextField(
                colors = opaqueFieldColors(),
                value = form.name,
                onValueChange = viewModel::onNameChange,
                label = { Text(stringResource(R.string.category_name)) },
                placeholder = { Text(stringResource(R.string.category_name_hint)) },
                singleLine = true,
                isError = form.error != null,
                supportingText = {
                    when (form.error) {
                        CategoryRules.NameError.EMPTY -> Text(stringResource(R.string.category_name_empty))
                        CategoryRules.NameError.TOO_LONG -> Text(stringResource(R.string.common_max_chars, CategoryRules.MAX_NAME_LENGTH))
                        CategoryRules.NameError.DUPLICATE -> Text(stringResource(R.string.category_name_duplicate))
                        null -> Unit
                    }
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { nameBounds = it.boundsInWindow() }
                    .onFocusChanged { if (!it.isFocused) viewModel.commitName() },
            )
            Text(stringResource(R.string.category_shapes), style = MaterialTheme.typography.labelLarge, color = palette.muted)
            ShapeGrid(form.shape, viewModel::onShapeChange)
            if (!editing) {
                Button(
                    onClick = viewModel::save,
                    enabled = !saving && form.shape != null,
                    colors = mainButtonColors(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(stringResource(R.string.common_save)) }
            } else {
                Text(
                    stringResource(R.string.category_shape_propagation),
                    color = palette.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { confirmDelete = true }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.category_delete), color = MaterialTheme.colorScheme.error)
                }
                // Place pour la barre « Annuler », qui ne doit pas cacher « Supprimer la catégorie ».
                Spacer(Modifier.height(64.dp))
            }
        }

        form.undo?.let { notice ->
            UndoBar(
                text = stringResource(if (notice.what == CategorySaved.NAME) R.string.edit_saved_name else R.string.category_saved_shape),
                onUndo = viewModel::undo,
                modifier = Modifier.align(Alignment.BottomCenter).systemBarsPadding().imePadding().padding(16.dp),
            )
        }
    }

    if (confirmQuit) {
        QuitDialog(onStay = { confirmQuit = false }) {
            confirmQuit = false
            onBack()
        }
    }

    if (confirmDelete) {
        val count = state.taskCounts[form.editingId] ?: 0
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.categories_delete_title, CategoryRules.normalizeName(form.name))) },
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
                    confirmDelete = false
                    viewModel.delete()
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

/** Les 8 formes, 4 par ligne, sur un bloc plein (lisible par-dessus le décor). */
@Composable
private fun ShapeGrid(selected: StickerShape?, onPick: (StickerShape) -> Unit) {
    val frame = RoundedCornerShape(16.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(frame)
            .background(palette.card)
            .border(1.dp, if (palette.dark) palette.chip else Color(0xFFE1E4EA), frame)
            .padding(vertical = 14.dp),
    ) {
        StickerShape.entries.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                row.forEach { s ->
                    val on = s == selected
                    val shapeLabel = stringResource(R.string.category_shape, s.label())
                    val shapeState = stringResource(if (on) R.string.category_shape_chosen else R.string.category_shape_free)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .then(if (on) Modifier.border(2.dp, palette.ink, CircleShape) else Modifier)
                            .clickable { onPick(s) }
                            .semantics(mergeDescendants = true) {
                                contentDescription = shapeLabel
                                stateDescription = shapeState
                            },
                    ) { CategoryShapeView(s, size = 28.dp) }
                }
            }
        }
    }
}
