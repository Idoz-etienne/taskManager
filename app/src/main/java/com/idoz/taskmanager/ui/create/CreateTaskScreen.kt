package com.idoz.taskmanager.ui.create

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.ui.home.rememberDecorScroll
import com.idoz.taskmanager.ui.components.mainButtonColors
import com.idoz.taskmanager.ui.components.opaqueFieldColors
import com.idoz.taskmanager.R
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.history.HistoryButton
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.ui.components.CategoryDialog
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.label

internal val Tint: Color
    @Composable @ReadOnlyComposable get() = palette.field
internal val Border: Color
    @Composable @ReadOnlyComposable get() = palette.border
internal val WarnText: Color
    @Composable @ReadOnlyComposable get() = palette.warn

/**
 * Formulaire de tâche (incrément 10, maquettes validées le 17 déc.) : nom, catégorie, puis
 * calendrier (1 jour = date fixe, 2 jours = créneau), répétition en 3 onglets, date ferme
 * (date fixe seulement), faisable hors domicile, gommette.
 */
@Composable
fun CreateTaskScreen(
    viewModel: CreateTaskViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onOpenHistory: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nextSticker by viewModel.nextSticker.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var stickerPicker by rememberSaveable { mutableStateOf(false) }
    var showNext by rememberSaveable { mutableStateOf(false) }
    val stickerChoices by viewModel.stickerChoices.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    var newCategory by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.finished) { if (state.finished) onSaved() }
    // Astuce sous le calendrier : une autre à chaque ouverture du formulaire (FORM-02).
    val tip = rememberSaveable { FormTexts.nextTip() }
    // FORM-01 : un toucher hors du champ « Nom » ferme le clavier et retire le focus.
    val focusManager = LocalFocusManager.current
    var nameBounds by remember { mutableStateOf<Rect?>(null) }

    // Modification (1.3.0) : chaque changement est enregistré ; en partant, le nom et la date en
    // attente le sont aussi.
    val leave = {
        if (state.isEditing) {
            viewModel.commitName()
            viewModel.flush()
        }
        onBack()
    }
    BackHandler(enabled = state.isEditing) { leave() }
    state.undo?.let { notice -> LaunchedEffect(notice.id) { delay(UNDO_MS); viewModel.dismissUndo(notice.id) } }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .clearFocusOnTapOutside(focusManager) { nameBounds }
                .verticalScroll(rememberDecorScroll())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = leave) { Text(stringResource(R.string.common_back)) }
                // F3 : « Historique » en haut à droite, en modification seulement.
                val editingId = state.editingId
                if (editingId != null) {
                    Spacer(Modifier.weight(1f))
                    HistoryButton {
                        viewModel.commitName()
                        viewModel.flush()
                        onOpenHistory(editingId)
                    }
                }
            }
            Text(
                stringResource(if (state.isEditing) R.string.form_edit_title else R.string.form_new_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            if (state.isEditing) {
                Text(stringResource(R.string.edit_autosave_note), color = palette.muted, style = MaterialTheme.typography.bodySmall)
            }

            val nameField: @Composable () -> Unit = {
                OutlinedTextField(
                    colors = opaqueFieldColors(),
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    label = { Text(stringResource(R.string.form_name)) },
                    placeholder = { Text(stringResource(R.string.form_name_hint)) },
                    singleLine = true,
                    isError = state.nameError != null,
                    supportingText = {
                        when (state.nameError) {
                            TaskRules.NameError.EMPTY -> Text(stringResource(R.string.form_name_empty))
                            TaskRules.NameError.TOO_LONG -> Text(stringResource(R.string.common_max_chars, TaskRules.MAX_NAME_LENGTH))
                            null -> Unit
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { nameBounds = it.boundsInWindow() }
                        // Modification : le nom est enregistré quand le champ perd le focus (clavier fermé).
                        .onFocusChanged { focus -> if (!focus.isFocused && state.isEditing) viewModel.commitName() },
                )
            }
            // Calendrier et résumé de la date : section « Quand » en création, bloc « Date » en modification.
            val dateSection: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!state.isEditing) SectionLabel(stringResource(R.string.form_when))
                    val touch = stringResource(R.string.form_hint_touch)
                    val oneDay = stringResource(R.string.form_hint_one_day)
                    val forFixed = stringResource(R.string.form_hint_fixed)
                    val twoDays = stringResource(R.string.form_hint_two_days)
                    val forSlot = stringResource(R.string.form_hint_slot)
                    Text(
                        buildAnnotatedString {
                            append(touch)
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(oneDay) }
                            append(forFixed)
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(twoDays) }
                            append(forSlot)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Tint)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                    val dateError = state.scheduleError?.let { FormTexts.dateError(it, state.isSlot) }
                    TaskDateCalendar(
                        month = state.month,
                        pick = state.pick,
                        today = state.today,
                        allowedPast = state.allowedPast,
                        absences = state.absences,
                        onMonthChange = viewModel::onMonthChange,
                        onTap = viewModel::onDayTap,
                        error = dateError,
                        errorDay = if (state.isSlot) state.pick.end else state.pick.start,
                        tip = tip,
                    )
                    Row(verticalAlignment = Alignment.Top, modifier = if (state.isEditing) Modifier else Modifier.overDecor()) {
                        Column(Modifier.weight(1f)) {
                            Text(FormTexts.summaryTitle(state.pick, state.today), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            Text(FormTexts.summarySub(state.pick), color = palette.muted, fontSize = 13.sp)
                            val next = state.nextSpans
                            if (next.isNotEmpty()) {
                                Text(
                                    if (showNext) FormTexts.HIDE_NEXT else FormTexts.SHOW_NEXT,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .clickable(role = Role.Button) { showNext = !showNext }
                                        .padding(vertical = 8.dp),
                                )
                                if (showNext) Text(FormTexts.nextText(next), fontSize = 13.sp)
                            }
                        }
                        if (state.hasDate) {
                            TextButton(onClick = viewModel::onClearDates) {
                                Text(FormTexts.CLEAR, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
                            }
                        }
                    }
                }
            }

            if (state.isEditing) {
                // Modification (22 déc.) : un bloc replié par réglage, un seul ouvert à la fois.
                EditTaskBlocks(
                    state = state,
                    viewModel = viewModel,
                    categories = categories,
                    shownSticker = state.sticker ?: nextSticker?.sticker,
                    nameField = nameField,
                    dateSection = dateSection,
                    onNewCategory = { newCategory = true },
                    onPickSticker = { stickerPicker = true },
                )
            } else {
                nameField()

                Box(Modifier.overDecor()) {
                    CategoryField(
                        categories = categories,
                        selected = state.categoryId,
                        onSelect = viewModel::onCategoryChange,
                        onNew = { newCategory = true },
                    )
                }

                dateSection()

                // ---------------------------------------------------------------- Réglages liés à la date
                if (!state.hasDate) {
                    Text(FormTexts.NO_DATE_NOTE, color = palette.muted, fontSize = 13.sp)
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.overDecor().alpha(if (state.hasDate) 1f else 0.45f),
                ) {
                    RepetitionField(state, viewModel, enabled = state.hasDate)
                    if (state.isFixed) FirmDateRow(firm = state.firm, onChange = viewModel::onFirmChange)
                    AwayOkRow(
                        awayOk = state.awayOkEffective,
                        forced = state.awayForced,
                        enabled = state.hasDate,
                        onChange = viewModel::onAwayOkChange,
                    )
                    if (state.awayForced && state.awayLockMessage) {
                        Text(
                            FormTexts.AWAY_LOCKED,
                            color = palette.onButton,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.button)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }

                // Les erreurs de date sont dans la zone sous le calendrier (FORM-02) ; ici, le nombre de semaines.
                if (state.scheduleError == TaskRules.ScheduleError.INVALID_INTERVAL) {
                    Text(
                        stringResource(R.string.form_weeks_range, TaskRules.MAX_WEEKS),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                // Gommette (US-02, US-07) : jamais grisée, elle dépend de la catégorie et pas de la date.
                val shown = state.sticker ?: nextSticker?.sticker
                if (shown != null) {
                    val category = categories.firstOrNull { it.id == state.categoryId }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.overDecor()) {
                        StickerView(shown, size = 28.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                when {
                                    category != null -> stringResource(R.string.form_sticker_category, category.name)
                                    state.sticker == null -> stringResource(R.string.form_sticker_assigned)
                                    else -> stringResource(R.string.form_sticker)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.muted,
                            )
                            Text(
                                if (state.sticker == null && nextSticker?.isDuplicate == true) {
                                    stringResource(R.string.form_sticker_shared)
                                } else {
                                    shown.label()
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        TextButton(onClick = { stickerPicker = true }) { Text(stringResource(R.string.form_change)) }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            // Création : « Enregistrer » ; modification : rien à valider, tout est déjà enregistré.
            if (!state.isEditing) {
                Button(
                    onClick = viewModel::save,
                    enabled = state.canSave,
                    colors = mainButtonColors(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(stringResource(R.string.common_save)) }
            } else {
                TextButton(
                    onClick = { confirmDelete = true },
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.form_delete), color = MaterialTheme.colorScheme.error) }
                // Place pour la barre « Annuler », qui ne doit pas cacher « Supprimer la tâche ».
                Spacer(Modifier.height(64.dp))
            }
        }

        state.undo?.let { notice ->
            UndoBar(
                text = savedLabel(notice.what, state.firm),
                onUndo = viewModel::undo,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .systemBarsPadding()
                    .imePadding()
                    .padding(16.dp),
            )
        }
    }

    if (stickerPicker) {
        StickerPickerDialog(
            choices = stickerChoices,
            selected = state.sticker ?: nextSticker?.sticker,
            onDismiss = { stickerPicker = false },
            onPick = {
                viewModel.onStickerChange(it)
                stickerPicker = false
            },
        )
    }

    if (newCategory) {
        CategoryDialog(
            existing = categories,
            editing = null,
            defaultShape = CategoryRules.defaultShape(categories.map { it.shape }),
            onDismiss = { newCategory = false },
            onConfirm = { name, shape ->
                viewModel.createCategory(name, shape)
                newCategory = false
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.form_delete_title, state.name.trim())) },
            text = { Text(stringResource(R.string.form_delete_text)) },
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

private const val UNDO_MS = 5_000L

/** « Répétition enregistrée », « Date ferme enregistrée »… */
@Composable
private fun savedLabel(what: SavedWhat, firm: Boolean): String = stringResource(
    when (what) {
        SavedWhat.NAME -> R.string.edit_saved_name
        SavedWhat.DATE -> R.string.edit_saved_date
        SavedWhat.REPETITION -> R.string.edit_saved_repetition
        SavedWhat.FIRM -> if (firm) R.string.edit_saved_firm else R.string.edit_saved_flexible
        SavedWhat.AWAY -> R.string.edit_saved_away
        SavedWhat.CATEGORY -> R.string.edit_saved_category
        SavedWhat.STICKER -> R.string.edit_saved_sticker
        SavedWhat.ACTIVITY -> R.string.edit_saved_activity
    },
)

/** Barre « … enregistrée · Annuler », 5 s après chaque enregistrement automatique (maquette du 22 déc.). */
@Composable
private fun UndoBar(text: String, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.button)
            .padding(start = 16.dp, end = 4.dp)
            .heightIn(min = 52.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(text, color = palette.onButton, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        TextButton(onClick = onUndo) {
            Text(stringResource(R.string.common_cancel), color = palette.onButton, fontWeight = FontWeight.Bold)
        }
    }
}
