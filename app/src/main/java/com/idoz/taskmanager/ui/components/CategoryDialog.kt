package com.idoz.taskmanager.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.label

/** Couleur neutre qui montre la forme d'une catégorie (une catégorie n'a pas de couleur). */
private val CATEGORY_COLOR = StickerColor.SAND

/** Forme d'une catégorie, dessinée dans une couleur neutre. */
@Composable
fun CategoryShapeView(shape: StickerShape, size: Dp = 20.dp, modifier: Modifier = Modifier) =
    StickerView(Sticker(shape, CATEGORY_COLOR), size = size, modifier = modifier)

/**
 * Création ou modification d'une catégorie (incrément 8) : nom et forme. [existing] : catégories
 * existantes, pour refuser un nom en double ; [editing] : catégorie modifiée, ou null pour une
 * création (la forme proposée est alors [defaultShape]). [onDelete] : bouton « Supprimer »
 * (modification seulement).
 */
@Composable
fun CategoryDialog(
    existing: List<Category>,
    editing: Category?,
    defaultShape: StickerShape,
    onDismiss: () -> Unit,
    onConfirm: (name: String, shape: StickerShape) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(editing?.name ?: "") }
    var shape by rememberSaveable { mutableStateOf(editing?.shape ?: defaultShape) }
    // Erreur « vide » affichée seulement après une tentative d'enregistrement.
    var tried by rememberSaveable { mutableStateOf(false) }
    val error = CategoryRules.validateName(name, existing, editing?.id)
        .takeIf { tried || it != CategoryRules.NameError.EMPTY }
    // Création : le curseur est tout de suite dans le nom, clavier ouvert (0.8.1).
    // La fenêtre de dialogue n'accepte pas toujours le focus à sa première image : on réessaie
    // brièvement jusqu'à ce que le champ l'ait.
    val nameFocus = remember { FocusRequester() }
    var nameFocused by remember { mutableStateOf(false) }
    if (editing == null) {
        LaunchedEffect(Unit) {
            repeat(20) {
                if (nameFocused) return@LaunchedEffect
                runCatching { nameFocus.requestFocus() }
                delay(50)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "Nouvelle catégorie" else "Modifier la catégorie") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom de la catégorie") },
                    placeholder = { Text("Ex. Cuisine") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = {
                        when (error) {
                            CategoryRules.NameError.EMPTY -> Text("Donnez un nom à la catégorie.")
                            CategoryRules.NameError.TOO_LONG -> Text("${CategoryRules.MAX_NAME_LENGTH} caractères maximum.")
                            CategoryRules.NameError.DUPLICATE -> Text("Une catégorie porte déjà ce nom.")
                            null -> Unit
                        }
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().focusRequester(nameFocus).onFocusChanged { nameFocused = it.isFocused },
                )
                Text("Forme des gommettes", style = MaterialTheme.typography.labelLarge, color = Muted)
                StickerShape.entries.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        row.forEach { s ->
                            val selected = s == shape
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .then(if (selected) Modifier.border(2.dp, Ink, CircleShape) else Modifier)
                                    .clickable { shape = s }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "Forme ${s.label()}"
                                        stateDescription = if (selected) "choisie" else "libre"
                                    },
                            ) { CategoryShapeView(s, size = 26.dp) }
                        }
                    }
                }
                if (editing != null) {
                    Text(
                        "Une nouvelle forme s'applique aux tâches de la catégorie, sauf à celles dont vous avez changé la forme.",
                        color = Muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Supprimer la catégorie", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                tried = true
                if (CategoryRules.validateName(name, existing, editing?.id) == null) onConfirm(name, shape)
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
