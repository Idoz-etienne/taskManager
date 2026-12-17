package com.idoz.taskmanager.ui.create

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.ChipRows
import com.idoz.taskmanager.core.MonthMode
import com.idoz.taskmanager.core.Repetition
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerChoice
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.ui.components.CategoryDialog
import com.idoz.taskmanager.ui.components.CategoryShapeView
import com.idoz.taskmanager.ui.components.StickerView
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.label

/**
 * FORM-01 : un toucher (sans glisser) en dehors de [keep] ferme le clavier et retire le focus.
 * Observé avant les enfants, sans consommer le toucher : le calendrier, les puces, etc. le reçoivent.
 */
private fun Modifier.clearFocusOnTapOutside(focusManager: FocusManager, keep: () -> Rect?): Modifier {
    val origin = TapOrigin()
    return onGloballyPositioned { origin.coordinates = it }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var moved = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                if (!change.pressed) break
            }
            val inWindow = origin.coordinates?.takeIf { it.isAttached }?.localToWindow(down.position)
            val bounds = keep()
            if (!moved && inWindow != null && (bounds == null || !bounds.contains(inWindow))) focusManager.clearFocus()
        }
    }
}

private class TapOrigin(var coordinates: LayoutCoordinates? = null)

private val Tint = Color(0xFFEEF1F6)
private val Border = Color(0xFFC9CDD6)
private val WarnText = Color(0xFF9A3B2E)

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

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .clearFocusOnTapOutside(focusManager) { nameBounds }
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Retour") }
        }
        Text(
            if (state.isEditing) "Modifier la tâche" else "Nouvelle tâche",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::onNameChange,
            label = { Text("Nom de la tâche") },
            placeholder = { Text("Ex. Payer le loyer") },
            singleLine = true,
            isError = state.nameError != null,
            supportingText = {
                when (state.nameError) {
                    TaskRules.NameError.EMPTY -> Text("Donnez un nom à la tâche.")
                    TaskRules.NameError.TOO_LONG -> Text("${TaskRules.MAX_NAME_LENGTH} caractères maximum.")
                    null -> Unit
                }
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier.fillMaxWidth().onGloballyPositioned { nameBounds = it.boundsInWindow() },
        )

        CategoryField(
            categories = categories,
            selected = state.categoryId,
            onSelect = viewModel::onCategoryChange,
            onNew = { newCategory = true },
        )

        // ---------------------------------------------------------------- Quand
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Quand")
            Text(
                buildAnnotatedString {
                    append("Touchez ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("1 jour") }
                    append(" pour une date fixe, ou ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("2 jours") }
                    append(" pour un créneau (premier et dernier jour).")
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
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(FormTexts.summaryTitle(state.pick, state.today), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(FormTexts.summarySub(state.pick), color = Muted, fontSize = 13.sp)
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

        // ---------------------------------------------------------------- Réglages liés à la date
        if (!state.hasDate) {
            Text(FormTexts.NO_DATE_NOTE, color = Muted, fontSize = 13.sp)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.alpha(if (state.hasDate) 1f else 0.45f),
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
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Ink)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }

        // Les erreurs de date sont dans la zone sous le calendrier (FORM-02) ; ici, le nombre de semaines.
        if (state.scheduleError == TaskRules.ScheduleError.INVALID_INTERVAL) {
            Text(
                "Choisissez entre 1 et ${TaskRules.MAX_WEEKS} semaines.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        if (state.isEditing) {
            Text(
                "Les changements de date s'appliquent aux occurrences à venir ; l'historique est conservé.",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        // Gommette (US-02, US-07) : jamais grisée, elle dépend de la catégorie et pas de la date.
        val shown = state.sticker ?: nextSticker?.sticker
        if (shown != null) {
            val category = categories.firstOrNull { it.id == state.categoryId }
            Row(verticalAlignment = Alignment.CenterVertically) {
                StickerView(shown, size = 28.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            category != null -> "Gommette (catégorie ${category.name})"
                            state.sticker == null -> "Gommette attribuée"
                            else -> "Gommette"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Muted,
                    )
                    Text(
                        if (state.sticker == null && nextSticker?.isDuplicate == true) {
                            "Toutes les gommettes sont prises : celle-ci sera partagée avec une autre tâche."
                        } else {
                            shown.label()
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                TextButton(onClick = { stickerPicker = true }) { Text("Changer") }
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = viewModel::save,
            enabled = state.canSave,
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Enregistrer") }

        if (state.isEditing) {
            TextButton(
                onClick = { confirmDelete = true },
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Supprimer la tâche", color = MaterialTheme.colorScheme.error) }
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
            title = { Text("Supprimer « ${state.name.trim()} » ?") },
            text = { Text("Les occurrences à venir disparaissent ; les occurrences passées restent dans l'historique.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text("Supprimer") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = Muted, fontWeight = FontWeight.Bold)
}

/**
 * Répétition (variante A) : onglets Aucune / Semaines / Mois, détail sous l'onglet choisi.
 * Un rythme impossible pour la longueur du créneau est expliqué (et l'enregistrement bloqué).
 */
@Composable
private fun RepetitionField(state: CreateTaskUiState, viewModel: CreateTaskViewModel, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Répétition")
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Tint)
                .padding(4.dp),
        ) {
            listOf(Repetition.NONE to "Aucune", Repetition.WEEKS to "Semaines", Repetition.MONTH to "Mois").forEach { (tab, label) ->
                val selected = state.repetition == tab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) Color.White else Color.Transparent)
                        .selectable(selected = selected, enabled = enabled, role = Role.Tab) {
                            viewModel.onRepetitionChange(tab)
                        },
                ) {
                    Text(
                        label,
                        fontSize = 15.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (selected) Ink else Color(0xFF4A5163),
                    )
                }
            }
        }
        val start = state.pick.start
        when (state.repetition) {
            Repetition.NONE -> Unit
            Repetition.WEEKS -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { viewModel.onWeeksChange(state.weeks - 1) },
                    enabled = enabled && state.weeks > maxOf(1, state.minWeeks),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(44.dp).semantics { contentDescription = "Moins de semaines" },
                ) { Text("−", fontSize = 20.sp, color = Ink) }
                Text(
                    FormTexts.weeksLabel(state.weeks),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { viewModel.onWeeksChange(state.weeks + 1) },
                    enabled = enabled && state.weeks < TaskRules.MAX_WEEKS,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(44.dp).semantics { contentDescription = "Plus de semaines" },
                ) { Text("+", fontSize = 20.sp, color = Ink) }
            }
            Repetition.MONTH -> if (start != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonthChip(FormTexts.monthDateLabel(start), state.monthMode == MonthMode.SAME_DATE, enabled, Modifier.weight(1f)) {
                        viewModel.onMonthModeChange(MonthMode.SAME_DATE)
                    }
                    MonthChip(FormTexts.monthWeekdayLabel(start), state.monthMode == MonthMode.SAME_WEEKDAY, enabled, Modifier.weight(1f)) {
                        viewModel.onMonthModeChange(MonthMode.SAME_WEEKDAY)
                    }
                }
            }
        }
        FormTexts.rhythmWarning(state.pick, state.repetition, state.weeks)?.let {
            Text(it, color = WarnText, fontSize = 13.sp)
        }
    }
}

@Composable
private fun MonthChip(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(Color.White)
            .border(if (selected) 2.dp else 1.dp, if (selected) Ink else Border, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, fontSize = 14.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, color = Ink)
    }
}

/** Date ferme / flexible (US-05), affichée seulement pour une date fixe. */
@Composable
private fun FirmDateRow(firm: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = firm, onValueChange = onChange, role = Role.Switch),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Date ferme", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(
                if (firm) {
                    "Non faite ce jour-là, elle sera manquée."
                } else {
                    "Date flexible : non faite, elle glisse au lendemain (2 fois au plus)."
                },
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(checked = firm, onCheckedChange = null)
    }
}

/**
 * Faisable hors domicile (US-06). Cochée d'office et verrouillée quand la date tombe pendant une
 * absence : un toucher affiche alors « Impossible de décocher » (décision du 17 déc.).
 */
@Composable
private fun AwayOkRow(awayOk: Boolean, forced: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = awayOk, enabled = enabled, onValueChange = onChange, role = Role.Switch),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Faisable hors domicile", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(
                when {
                    forced -> FormTexts.AWAY_FORCED
                    awayOk -> "Restera prévue pendant vos absences."
                    else -> "Domicile uniquement : mise en pause pendant vos absences."
                },
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(checked = awayOk, onCheckedChange = null, modifier = Modifier.alpha(if (forced) 0.6f else 1f))
    }
}

/**
 * Catégorie facultative (US-48) : bouton « + » au début pour en créer une sans quitter le
 * formulaire, puis « Aucune » et les catégories, sur 2 lignes au plus qui défilent vers la
 * droite (0.8.1).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryField(
    categories: List<Category>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
    onNew: () -> Unit,
) {
    // null = « Aucune ».
    val rows = ChipRows.split(listOf<Category?>(null) + categories)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Catégorie (facultative)", style = MaterialTheme.typography.labelLarge, color = Muted)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            OutlinedButton(
                onClick = onNew,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(40.dp).semantics { contentDescription = "Nouvelle catégorie" },
            ) { Text("+", color = Ink, style = MaterialTheme.typography.titleLarge) }
            Column {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { c ->
                            FilterChip(
                                selected = selected == c?.id,
                                onClick = { onSelect(c?.id) },
                                label = { Text(c?.name ?: "Aucune") },
                                leadingIcon = c?.let { { CategoryShapeView(it.shape, size = 16.dp) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Choix de gommette (US-07) : les 64 couples forme × couleur ; seuls les couples libres sont
 * proposés (les autres sont estompés et inactifs). Si les 64 sont pris, tous sont permis (doublon).
 */
@Composable
private fun StickerPickerDialog(
    choices: List<StickerChoice>,
    selected: Sticker?,
    onDismiss: () -> Unit,
    onPick: (Sticker) -> Unit,
) {
    val allTaken = choices.isNotEmpty() && choices.none { it.free }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choisir la gommette") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (allTaken) {
                        "Toutes les gommettes sont prises : la vôtre sera partagée avec une autre tâche."
                    } else {
                        "Les gommettes estompées sont déjà prises par une autre tâche."
                    },
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                choices.chunked(StickerColor.entries.size).forEach { row ->
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        row.forEach { choice ->
                            val enabled = choice.free || allTaken
                            val isSelected = choice.sticker == selected
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .then(if (isSelected) Modifier.border(2.dp, Ink, CircleShape) else Modifier)
                                    .clickable(enabled = enabled) { onPick(choice.sticker) }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "Gommette ${choice.sticker.label()}"
                                        stateDescription = when {
                                            isSelected -> "choisie"
                                            enabled -> "libre"
                                            else -> "prise"
                                        }
                                    },
                            ) {
                                StickerView(choice.sticker, size = 20.dp, modifier = Modifier.alpha(if (enabled) 1f else 0.2f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
    )
}
