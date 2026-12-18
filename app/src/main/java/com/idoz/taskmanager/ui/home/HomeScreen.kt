package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import com.idoz.taskmanager.core.EclatAnnouncement
import com.idoz.taskmanager.core.EclatElement
import com.idoz.taskmanager.ui.components.GreetingSticker
import com.idoz.taskmanager.ui.theme.LocalEclat
import com.idoz.taskmanager.ui.theme.label
import com.idoz.taskmanager.ui.theme.tint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import java.time.YearMonth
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
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.PeriodKind
import com.idoz.taskmanager.ui.monthTitle
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import com.idoz.taskmanager.ui.dayMonthLabel
import com.idoz.taskmanager.ui.dayMonthShort
import com.idoz.taskmanager.ui.shortLabel
import com.idoz.taskmanager.ui.stickerState
import java.time.LocalDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.ui.components.hatched
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.core.CatchUp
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

/** Snackbar après un rattrapage (incrément 13, RAT-01). */
const val CATCH_UP_MESSAGE = "Rattrapée : ça compte aussi."

/** « 9 h 05 » */
internal fun java.time.LocalTime.hourLabel(): String = "$hour h %02d".format(minute)

/** Badge « Xj » d'un créneau en vue semaine (incrément 13). */
const val TAG_SLOT_BADGE = "slot_badge"

/** Jours restants d'un créneau, collés à sa gommette (« 4j »), comme sur la maquette validée. */
@Composable
private fun SlotBadge(days: Long) {
    Text(
        "${days}j",
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = Ink,
        maxLines = 1,
        modifier = Modifier
            .padding(start = 1.dp)
            .background(Color.White, RoundedCornerShape(6.dp))
            .border(1.dp, Color(0xFFDCDCE2), RoundedCornerShape(6.dp))
            .padding(horizontal = 3.dp)
            .clearAndSetSemantics {
                testTag = TAG_SLOT_BADGE
                contentDescription = if (days == 1L) "dernier jour" else "$days jours restants"
            },
    )
}

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    /** Bouton + › Nouvelle tâche, date pré-remplie selon la période affichée (US-18). */
    onCreateTask: (LocalDate) -> Unit,
    onOpenTasks: () -> Unit = {},
    onOpenCategories: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenBadges: () -> Unit = {},
    onEditTask: (Long) -> Unit = {},
    /** Bandeau « Notifications coupées » (texte de [notificationsBannerText]), ou null. */
    notificationsBanner: String? = null,
    onEnableNotifications: () -> Unit = {},
    onOpenAbsences: () -> Unit = {},
    onOpenConflicts: () -> Unit = {},
    /** Bouton + › Nouvelle absence, dates pré-remplies (US-18). */
    onCreateAbsence: (DateSpan) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    /** Légende des absences masquée (incrément 7), mémorisée dans les réglages. */
    absenceLegendHidden: Boolean = false,
    onAbsenceLegendHidden: (Boolean) -> Unit = {},
    /** Annonce d'un palier d'éclat en bandeau (ECL-08), quand aucune popin de badge ne s'ouvre. */
    eclatBanner: EclatAnnouncement? = null,
    onEclatBannerClosed: () -> Unit = {},
    onEclatChoose: () -> Unit = {},
    /** Éléments d'éclat nouveaux à animer, une fois (« l'éclat qui arrive »). */
    eclatArrivals: Set<EclatElement> = emptySet(),
    /** Une popin de badge va s'ouvrir ou est ouverte : l'animation attend sa fermeture. */
    eclatBlocked: Boolean = false,
    onEclatArrivalsPlayed: () -> Unit = {},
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
            AddButton(
                onNewTask = { onCreateTask(state.newTaskDate) },
                onNewAbsence = { onCreateAbsence(state.newAbsence) },
            )
        },
    ) { padding ->
        val eclat = LocalEclat.current
        val look = eclat.look
        val arrival = rememberEclatArrival(eclatArrivals, eclatBlocked, onEclatArrivalsPlayed)
        val top = padding.calculateTopPadding() + 16.dp
        Box(Modifier.fillMaxSize()) {
        // Fond du bas (palier 3 : collines ; palier 5 : collines ou gommettes, animé), fixe derrière le contenu.
        if (look.hills) {
            EclatBackdrop(
                background = eclat.background,
                saturated = look.saturatedStickers,
                animated = look.animatedBackground,
                arrival = arrival,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        // Bas de l'en-tête et milieu du sélecteur Semaine / Mois, dans la fenêtre : la bande teintée
        // descend de l'un à l'autre, bandeaux compris (FIN-01).
        var headerBottom by remember { mutableStateOf(Float.NaN) }
        var toggleMiddle by remember { mutableStateOf(Float.NaN) }
        val density = androidx.compose.ui.platform.LocalDensity.current
        val fallback = with(density) { 12.dp.toPx() }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // Marges intérieures (et non `padding`) : la bande d'en-tête peut monter jusqu'en haut de l'écran.
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = top, bottom = padding.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val tint = eclat.headerTint.tint()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.onGloballyPositioned { headerBottom = it.boundsInWindow().bottom }.then(
                        if (look.tintedHeader) {
                            Modifier.testTag(TAG_ECLAT_HEADER).headerBand(
                                tint,
                                alpha = { arrival.headerAlpha.value },
                                sheen = { arrival.sheen.value },
                                sides = 20.dp,
                                top = top,
                                bottom = {
                                    val gap = toggleMiddle - headerBottom
                                    if (gap.isNaN() || gap <= 0f) fallback else gap
                                },
                            )
                        } else {
                            Modifier
                        },
                    ),
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (look.greetingSticker) {
                                Box {
                                    GreetingSticker(
                                        eclat.greetingSticker,
                                        size = 34.dp,
                                        saturated = look.saturatedStickers,
                                        contentDescription = "Gommette de l'accueil : ${eclat.greetingSticker.label().lowercase()}",
                                        modifier = Modifier.testTag(TAG_GREETING_STICKER).graphicsLayer {
                                            scaleX = arrival.stickerScale.value
                                            scaleY = arrival.stickerScale.value
                                        },
                                    )
                                    ArrivalSparkle(arrival, Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-6).dp))
                                }
                            }
                            Text(
                                state.greeting,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        // Message du jour (US-17).
                        if (state.message.isNotEmpty()) Text(state.message, color = Muted, style = MaterialTheme.typography.bodyMedium)
                    }
                    MainMenu(
                        conflicts = state.pendingConflicts,
                        onOpenTasks = onOpenTasks,
                        onOpenCategories = onOpenCategories,
                        onOpenStats = onOpenStats,
                        onOpenBadges = onOpenBadges,
                        onOpenAbsences = onOpenAbsences,
                        onOpenConflicts = onOpenConflicts,
                        onOpenSettings = onOpenSettings,
                    )
                }
            }
            if (eclatBanner != null) {
                item { EclatBanner(eclatBanner, onClose = onEclatBannerClosed, onChoose = onEclatChoose) }
            }
            if (notificationsBanner != null) {
                item { NotificationsBanner(notificationsBanner, onEnableNotifications) }
            }
            if (state.pendingConflicts > 0) {
                item { ConflictsBanner(state.pendingConflicts, onOpenConflicts) }
            }
            item {
                ViewToggle(
                    state.view,
                    onSelect = viewModel::showView,
                    modifier = Modifier.onGloballyPositioned { toggleMiddle = it.boundsInWindow().center.y },
                )
            }
            item {
                val month = state.view == PeriodKind.MONTH
                WeekHeader(
                    title = if (month) monthTitle(state.month) else weekTitle(state.weekStart),
                    showToday = !state.showsToday,
                    onPrevious = viewModel::previous,
                    onNext = viewModel::next,
                    onToday = viewModel::backToToday,
                    previousLabel = if (month) "Mois précédent" else "Semaine précédente",
                    nextLabel = if (month) "Mois suivant" else "Semaine suivante",
                )
            }
            item {
                // Glisser horizontalement sur le calendrier : période précédente / suivante (incrément 7).
                Box(Modifier.testTag(TAG_CALENDAR).swipePeriod(onPrevious = viewModel::previous, onNext = viewModel::next)) {
                    if (state.view == PeriodKind.MONTH) {
                        MonthGridView(state.days, state.month, state.today, onDayClick = { selectedDay = it })
                    } else {
                        WeekStrip(state.days, state.today, onDayClick = { selectedDay = it })
                    }
                }
            }
            val legend = state.periodAbsences
            if (legend.isNotEmpty()) {
                item {
                    AbsenceLegend(
                        absences = legend,
                        title = if (state.view == PeriodKind.MONTH) "Absences ce mois-ci" else "Absences cette semaine",
                        periodStart = state.period.start,
                        hidden = absenceLegendHidden,
                        onHiddenChange = onAbsenceLegendHidden,
                    )
                }
            }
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
                                message = viewModel.doneMessage(item.taskName),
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

    val day = selectedDay?.let { d -> state.days.firstOrNull { it.date == d } }
    if (day != null) {
        DayDialog(
            day = day,
            today = state.today,
            canMarkDone = state::canMarkDone,
            onDismiss = { selectedDay = null },
            onMarkDone = { occ ->
                selectedDay = null
                viewModel.markDone(occ.occurrenceId)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        message = viewModel.doneMessage(occ.taskName),
                        actionLabel = "Annuler",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDone(occ.occurrenceId)
                }
            },
            onCatchUp = { occ ->
                selectedDay = null
                viewModel.catchUp(occ.occurrenceId)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        message = CATCH_UP_MESSAGE,
                        actionLabel = "Annuler",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoCatchUp(occ.occurrenceId)
                }
            },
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

/**
 * Texte du bandeau « Notifications coupées » (US-23, US-25 ; règle décidée le 18 déc., inc.14 C4) :
 * seulement si Android bloque les notifications ([systemAllowed] faux) alors qu'un réglage de
 * Hokori en attend. Rappel éteint par l'utilisateur lui-même : pas de bandeau pour le rappel.
 */
fun notificationsBannerText(systemAllowed: Boolean, reminderOn: Boolean, shiftNoticesOn: Boolean): String? = when {
    systemAllowed -> null
    reminderOn -> "Notifications coupées : pas de rappel du jour."
    shiftNoticesOn -> "Notifications coupées : pas d'avis de décalage."
    else -> null
}

/** Notifications coupées par Android alors que Hokori en attend : bouton « Activer ». */
@Composable
private fun NotificationsBanner(text: String, onEnable: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Text(
                text,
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
    onOpenCategories: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenBadges: () -> Unit,
    onOpenAbsences: () -> Unit,
    onOpenConflicts: () -> Unit,
    onOpenSettings: () -> Unit,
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
            // Libellés sans « Mes » (décision du 16 déc.) ; les titres d'écran gardent « Mes tâches ».
            DropdownMenuItem(text = { Text("Tâches") }, onClick = {
                open = false
                onOpenTasks()
            })
            DropdownMenuItem(text = { Text("Catégories") }, onClick = {
                open = false
                onOpenCategories()
            })
            DropdownMenuItem(text = { Text("Absences") }, onClick = {
                open = false
                onOpenAbsences()
            })
            DropdownMenuItem(text = { Text("Statistiques") }, onClick = {
                open = false
                onOpenStats()
            })
            // Incrément 11 : entrée « Badges » juste après Statistiques (lot 3).
            DropdownMenuItem(text = { Text("Badges") }, onClick = {
                open = false
                onOpenBadges()
            })
            // Incrément 12 : « Sauvegarde » déplacée dans les Réglages (menu allégé).
            DropdownMenuItem(text = { Text("Réglages") }, onClick = {
                open = false
                onOpenSettings()
            })
        }
    }
}

/**
 * Détail d'un jour : fixer ou retirer le jour d'un créneau, ouvrir une tâche, marquer faite
 * (y compris en avance, US-36). Une erreur se corrige seulement avec « Annuler », juste après.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayDialog(
    day: DayPlan,
    today: LocalDate,
    canMarkDone: (OccurrenceView) -> Boolean,
    onDismiss: () -> Unit,
    onMarkDone: (OccurrenceView) -> Unit,
    onCatchUp: (OccurrenceView) -> Unit,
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
                    // Nom et détail sur toute la largeur, actions dessous en colonnes fixes alignées à droite
                    // (inc.14 C3 ; 0.14.4 : les noms longs se coupaient lettre par lettre, variante A du 18 déc.).
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            StickerView(
                                occ.sticker,
                                status = occ.status,
                                size = 20.dp,
                                outline = Planner.outlineOn(occ, day.date, today),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(occ.taskName, style = MaterialTheme.typography.bodyLarge)
                                occurrenceDetail(occ, today)?.let { Text(it, color = Muted, fontSize = 12.sp) }
                                if (occ.pendingConflict) Text("Conflit avec une absence, à arbitrer", color = ConflictText, fontSize = 12.sp)
                            }
                        }
                        val pin = when {
                            Planner.isPinnedOn(occ, day.date) && occ.status == OccurrenceStatus.TODO ->
                                DayAction("Retirer", "Retirer le jour fixé", DayActionIcon.UNPIN) { onPin(occ, null) }
                            occ.pinnedDate == null && Planner.canPin(occ, day.date, today) &&
                                (occ.awayOk || day.absences.isEmpty()) ->
                                DayAction("Fixer", "Fixer ce jour", DayActionIcon.PIN) { onPin(occ, day.date) }
                            else -> null
                        }
                        val done = when {
                            canMarkDone(occ) -> DayAction("Faite", "Marquer faite", DayActionIcon.DONE, primary = true) { onMarkDone(occ) }
                            CatchUp.canCatchUp(occ, today) ->
                                DayAction("Faite", "Je l'ai faite", DayActionIcon.DONE, primary = true) { onCatchUp(occ) }
                            else -> null
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                            DayActionSlots(
                                pin = pin,
                                edit = DayAction("Modifier", "Modifier la tâche", DayActionIcon.EDIT) { onEdit(occ) },
                                done = done,
                            )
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
    previousLabel: String = "Semaine précédente",
    nextLabel: String = "Semaine suivante",
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = onPrevious, modifier = Modifier.semantics { contentDescription = previousLabel }) {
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
        TextButton(onClick = onNext, modifier = Modifier.semantics { contentDescription = nextLabel }) {
            Text("›", fontSize = 22.sp)
        }
    }
}

@Composable
private fun WeekStrip(days: List<DayPlan>, today: LocalDate, onDayClick: (LocalDate) -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White, tonalElevation = 0.dp, shadowElevation = 1.dp) {
        // Hauteur commune : les hachures d'un jour d'absence descendent jusqu'en bas du bloc (incrément 7).
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 12.dp, horizontal = 4.dp)) {
            days.forEach { day -> DayColumn(day, today, Modifier.weight(1f).fillMaxHeight(), onClick = { onDayClick(day.date) }) }
        }
    }
}

/**
 * Un jour de la semaine. Un jour d'absence est hachuré sous la lettre du jour, jusqu'en bas du
 * bloc semaine (incrément 7).
 */
@Composable
private fun DayColumn(day: DayPlan, today: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val absence = day.absences.firstOrNull()
    Column(
        modifier
            // 2 dp de chaque côté : 4 dp entre deux jours hachurés voisins, comme en vue Mois (inc.14 C1).
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = "Voir le jour", onClick = onClick)
            .semantics {
                contentDescription = day.date.dayMonthLabel()
                if (absence != null) stateDescription = "absence « ${absence.name} »"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(day.date.dayInitial(), color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .hatched(absence?.hatch)
                .then(if (absence != null) Modifier.testTag(TAG_HATCHED) else Modifier),
        ) {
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
                modifier = Modifier.heightIn(min = 20.dp).padding(bottom = 4.dp),
            ) {
                val stickers = day.stickers.map { it to Planner.outlineOn(it, day.date, today) } +
                    day.ghosts.map { it to StickerOutline.GHOST }
                stickers.take(MAX_STICKERS_PER_DAY).forEach { (entry, outline) ->
                    // Créneau à faire sans jour fixé : une seule gommette, avec le badge « Xj » (CRE-01, CRE-04).
                    val left = if (outline == StickerOutline.PLAIN) Planner.slotBadgeDays(entry, today) else null
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StickerView(
                            entry.sticker,
                            status = entry.status,
                            size = 16.dp,
                            contentDescription = entry.taskName,
                            outline = outline,
                            stateDescription = stickerState(entry.status, outline),
                        )
                        if (left != null) SlotBadge(left)
                    }
                }
                val extra = stickers.size - MAX_STICKERS_PER_DAY
                if (extra > 0) Text("+$extra", fontSize = 11.sp, color = Muted)
            }
        }
    }
}

/**
 * Glisser horizontalement : vers la gauche = période suivante, vers la droite = précédente
 * (incrément 7). Un geste trop court ne fait rien ; un simple toucher reste un toucher de jour.
 */
private fun Modifier.swipePeriod(onPrevious: () -> Unit, onNext: () -> Unit): Modifier = pointerInput(Unit) {
    val threshold = SWIPE_THRESHOLD.toPx()
    var total = 0f
    detectHorizontalDragGestures(
        onDragStart = { total = 0f },
        onDragEnd = {
            when {
                total > threshold -> onPrevious()
                total < -threshold -> onNext()
            }
        },
        onHorizontalDrag = { change, dx ->
            change.consume()
            total += dx
        },
    )
}

private val SWIPE_THRESHOLD = 48.dp

/** Légende des absences de la période (incrément 7) : masquable, l'app s'en souvient. */
@Composable
private fun AbsenceLegend(
    absences: List<Absence>,
    title: String,
    periodStart: LocalDate,
    hidden: Boolean,
    onHiddenChange: (Boolean) -> Unit,
) {
    if (hidden) {
        TextButton(onClick = { onHiddenChange(false) }, modifier = Modifier.testTag(TAG_LEGEND_SHOW)) {
            val n = absences.size
            Text("Afficher la légende des absences ($n)", color = Muted, fontSize = 13.sp)
        }
        return
    }
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 1.dp, modifier = Modifier.testTag(TAG_LEGEND)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { onHiddenChange(true) }) { Text("Masquer", color = Muted) }
            }
            absences.forEach { a ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    HatchSwatch(a.hatch)
                    Spacer(Modifier.width(10.dp))
                    Text("${a.name} : ${legendDates(a, periodStart)}", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text("Touchez un jour pour voir ses tâches.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** « ven. 11 déc. – dim. 13 déc. », « jusqu'au mer. 2 déc. » si l'absence a commencé avant la période. */
private fun legendDates(a: Absence, periodStart: LocalDate): String = when {
    a.start.isBefore(periodStart) -> "jusqu'au ${a.end.shortLabel()}"
    a.start == a.end -> a.start.shortLabel()
    else -> "${a.start.shortLabel()} – ${a.end.shortLabel()}"
}

const val TAG_CALENDAR = "home_calendar"
const val TAG_HATCHED = "home_hatched_day"
const val TAG_LEGEND = "home_absence_legend"
const val TAG_LEGEND_SHOW = "home_absence_legend_show"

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
private fun occurrenceDetail(occ: OccurrenceView, today: LocalDate): String? = catchUpDetail(occ, today) ?: when {
    Planner.isLate(occ, today) -> "En retard : créneau du ${occ.date.shortLabel()} au ${occ.endDate.shortLabel()}"
    occ.isSlot -> "Créneau du ${occ.date.shortLabel()} au ${occ.endDate.shortLabel()}"
    occ.shifts > 0 -> "Décalée du ${occ.originalDate.shortLabel()}"
    occ.isFirm -> "Date ferme"
    else -> null
}

/** Rattrapage (incrément 13, RAT-01) : passe avant les autres détails. */
internal fun catchUpDetail(occ: OccurrenceView, today: LocalDate): String? {
    occ.caughtUpAt?.let { return "Rattrapée le ${it.toLocalDate().dayMonthShort()} à ${it.toLocalTime().hourLabel()}" }
    val until = occ.catchUpUntil
    return if (until != null && CatchUp.canCatchUp(occ, today)) "Rattrapable jusqu'au ${until.dayMonthShort()}" else null
}

/** Bouton + (US-18) : « Nouvelle tâche » ou « Nouvelle absence », pré-remplies sur la période affichée. */
@Composable
private fun AddButton(onNewTask: () -> Unit, onNewAbsence: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FloatingActionButton(
            onClick = { open = true },
            containerColor = Ink,
            contentColor = Color.White,
            modifier = Modifier.semantics { contentDescription = "Ajouter" },
        ) { Text("+", fontSize = 28.sp) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Nouvelle tâche") }, onClick = {
                open = false
                onNewTask()
            })
            DropdownMenuItem(text = { Text("Nouvelle absence") }, onClick = {
                open = false
                onNewAbsence()
            })
        }
    }
}

/** Bascule Semaine / Mois (US-16). */
@Composable
private fun ViewToggle(view: PeriodKind, onSelect: (PeriodKind) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF0F0EA)).padding(3.dp),
    ) {
        listOf(PeriodKind.WEEK to "Semaine", PeriodKind.MONTH to "Mois").forEach { (kind, label) ->
            val selected = kind == view
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) Color.White else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(kind) })
                    .padding(vertical = 8.dp),
            ) {
                Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) Ink else Muted)
            }
        }
    }
}

private const val MAX_STICKERS_PER_CELL = 3

/**
 * Vue mois (US-16) : grille du lundi au dimanche ; les jours des mois voisins sont estompés
 * (date gris clair, gommettes en transparence). Absences hachurées comme dans la semaine.
 */
@Composable
private fun MonthGridView(days: List<DayPlan>, month: YearMonth, today: LocalDate, onDayClick: (LocalDate) -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp)) {
            Row(Modifier.fillMaxWidth()) {
                listOf("L", "M", "M", "J", "V", "S", "D").forEach {
                    Text(it, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(4.dp))
            days.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        MonthCell(day, inMonth = YearMonth.from(day.date) == month, today, Modifier.weight(1f)) { onDayClick(day.date) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCell(day: DayPlan, inMonth: Boolean, today: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val absence = day.absences.firstOrNull()
    val faded = if (inMonth) 1f else 0.35f
    Column(
        modifier
            .heightIn(min = 54.dp)
            .padding(1.dp)
            .clip(RoundedCornerShape(6.dp))
            .hatched(absence?.hatch)
            .clickable(onClickLabel = "Voir le jour", onClick = onClick)
            .semantics {
                contentDescription = day.date.dayMonthLabel()
                val states = listOfNotNull(
                    if (!inMonth) "autre mois" else null,
                    absence?.let { "absence « ${it.name} »" },
                )
                if (states.isNotEmpty()) stateDescription = states.joinToString(", ")
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (day.isToday) Ink else Color.Transparent),
        ) {
            Text(
                day.date.dayOfMonth.toString(),
                fontSize = 12.sp,
                color = when {
                    day.isToday -> Color.White
                    inMonth -> Ink
                    else -> Muted.copy(alpha = 0.5f)
                },
                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
            )
        }
        // Vue mois : un créneau n'a qu'une gommette, sans badge (CRE-02).
        val stickers = day.stickers.map { it to Planner.outlineOn(it, day.date, today) } +
            day.ghosts.map { it to StickerOutline.GHOST }
        Row(
            horizontalArrangement = Arrangement.spacedBy(1.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 2.dp).alpha(faded),
        ) {
            stickers.take(MAX_STICKERS_PER_CELL).forEach { (entry, outline) ->
                StickerView(
                    entry.sticker,
                    status = entry.status,
                    size = 10.dp,
                    contentDescription = entry.taskName,
                    outline = outline,
                    stateDescription = stickerState(entry.status, outline),
                )
            }
        }
        val extra = stickers.size - MAX_STICKERS_PER_CELL
        if (extra > 0) Text("+$extra", fontSize = 9.sp, color = Muted, modifier = Modifier.alpha(faded))
    }
}
