package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.EclatAnnouncement
import com.idoz.taskmanager.core.EclatElement
import com.idoz.taskmanager.core.PeriodKind
import com.idoz.taskmanager.core.Planner
import com.idoz.taskmanager.ui.components.GreetingSticker
import com.idoz.taskmanager.ui.monthTitle
import com.idoz.taskmanager.ui.theme.LocalEclat
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.label
import com.idoz.taskmanager.ui.theme.tint
import com.idoz.taskmanager.ui.weekTitle
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Snackbar après un rattrapage (incrément 13, RAT-01). */

/** « 9 h 05 » */
internal fun java.time.LocalTime.hourLabel(): String = "$hour h %02d".format(minute)

private const val TOGGLE_KEY = "selecteur"

/** Milieu du sélecteur Semaine / Mois à l'écran, en px ; 0 une fois sorti par le haut. [top] : marge haute de la liste. */
private fun LazyListState.bandBottom(top: Float): Float =
    layoutInfo.visibleItemsInfo.firstOrNull { it.key == TOGGLE_KEY }?.let { (top + it.offset + it.size / 2f).coerceAtLeast(0f) } ?: 0f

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
    /** Dernier jour où l'animation de fin de journée (palier 8) a été jouée. */
    finalePlayedOn: LocalDate? = null,
    onFinalePlayed: (LocalDate) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val sparks = rememberSparks()
    /** Tâches tout juste cochées, à leur place le temps de leurs étincelles (palier 7). */
    val leaving = remember { mutableStateMapOf<Long, LeavingRow>() }
    /** Nombre d'« Annuler » par tâche : la ligne repart de zéro, même annulée pendant ses étincelles. */
    val undone = remember { mutableStateMapOf<Long, Int>() }
    val sparksOn = LocalEclat.current.look.sparks
    val sparkChoice = LocalEclat.current.sparks
    val cancelLabel = stringResource(R.string.common_cancel)
    val catchUpMessage = stringResource(R.string.home_catch_up_message)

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
        // Fin de journée (palier 8) : après une popin de badge et l'arrivée d'un nouvel éclat.
        // La carte « Tout est fait » attend aussi la fin des étincelles de la dernière coche.
        val allDone = state.allDone && leaving.isEmpty()
        val rows = withLeaving(state.todayItems, leaving.values)
        val finale = rememberFinale(
            finale = eclat.finale,
            due = state.loaded && allDone && finalePlayedOn != state.today && !eclatBlocked && eclatArrivals.isEmpty(),
            onPlayed = { onFinalePlayed(state.today) },
        )
        val top = padding.calculateTopPadding() + 16.dp
        Box(Modifier.fillMaxSize()) {
        // Fond du bas (palier 3 : vagues ; palier 5 : vagues ou gommettes, animé), fixe derrière le contenu.
        if (look.hills) {
            EclatBackdrop(
                background = eclat.background,
                color = eclat.headerTint,
                saturated = look.saturatedStickers,
                animated = look.animatedBackground,
                arrival = arrival,
                finale = finale,
                vivid = look.vividDecor,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        // Bande teintée : du haut de l'écran au milieu du sélecteur Semaine / Mois, bandeaux compris
        // (FIN-01). Elle défile avec la liste ; seul le fond du bas est fixe (retour du 22 déc.).
        val list = rememberLazyListState()
        val topPx = with(LocalDensity.current) { top.toPx() }
        /** Bas de la bande quand la liste est tout en haut. */
        var bandAtTop by rememberSaveable { mutableStateOf(0f) }
        if (look.tintedHeader) {
            val motifSeconds = rememberBackdropSeconds(look.headerMotif && look.animatedBackground)
            Box(
                Modifier.fillMaxSize().testTag(TAG_ECLAT_HEADER).headerBand(
                    palette.tint(eclat.headerTint, look.vividDecor),
                    alpha = { arrival.headerAlpha.value },
                    sheen = { arrival.sheen.value },
                    bottom = { list.bandBottom(topPx) },
                    scrolled = { (bandAtTop - list.bandBottom(topPx)).coerceAtLeast(0f) },
                    motif = if (look.headerMotif) palette.motif(eclat.headerTint, look.vividDecor) else null,
                    motifSeconds = { motifSeconds?.value ?: 0f },
                ),
            )
        }
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().testTag(TAG_HOME_LIST),
            // Marges intérieures (et non `padding`) : la bande d'en-tête peut monter jusqu'en haut de l'écran.
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = top, bottom = padding.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val stickerSheen = rememberStickerSheen(look.stickerSheen)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (look.greetingSticker) {
                                Box {
                                    GreetingSticker(
                                        eclat.greetingSticker,
                                        size = 34.dp,
                                        saturated = look.saturatedStickers,
                                        sheen = stickerSheen,
                                        contentDescription = stringResource(R.string.home_greeting_sticker, eclat.greetingSticker.label().lowercase()),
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
                        if (state.message.isNotEmpty()) Text(state.message, color = palette.onBand(look.vividDecor), style = MaterialTheme.typography.bodyMedium)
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
            item(key = TOGGLE_KEY) {
                ViewToggle(
                    state.view,
                    onSelect = viewModel::showView,
                    modifier = Modifier.onGloballyPositioned {
                        if (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0) bandAtTop = it.boundsInWindow().center.y
                    },
                )
            }
            item {
                // Palier 14 : titre et calendrier sur un dégradé, de la teinte de l'en-tête vers le fond.
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = if (look.calendarGradient) {
                        Modifier.testTag(TAG_CALENDAR_GRADIENT).background(
                            Brush.verticalGradient(listOf(palette.tint(eclat.headerTint), MaterialTheme.colorScheme.background)),
                            RoundedCornerShape(16.dp),
                        ).padding(10.dp)
                    } else {
                        Modifier
                    },
                ) {
                    val month = state.view == PeriodKind.MONTH
                    WeekHeader(
                        title = if (month) monthTitle(state.month) else weekTitle(state.weekStart),
                        showToday = !state.showsToday,
                        onPrevious = viewModel::previous,
                        onNext = viewModel::next,
                        onToday = viewModel::backToToday,
                        previousLabel = if (month) stringResource(R.string.home_previous_month) else stringResource(R.string.home_previous_week),
                        nextLabel = if (month) stringResource(R.string.home_next_month) else stringResource(R.string.home_next_week),
                    )
                    // Glisser horizontalement sur le calendrier : période précédente / suivante (incrément 7).
                    Box(Modifier.testTag(TAG_CALENDAR).swipePeriod(onPrevious = viewModel::previous, onNext = viewModel::next)) {
                        CompositionLocalProvider(LocalSparks provides sparks) {
                            if (state.view == PeriodKind.MONTH) {
                                MonthGridView(state.days, state.month, state.today, onDayClick = { selectedDay = it })
                            } else {
                                WeekStrip(state.days, state.today, onDayClick = { selectedDay = it })
                            }
                        }
                    }
                }
            }
            val legend = state.periodAbsences
            if (legend.isNotEmpty()) {
                item {
                    AbsenceLegend(
                        absences = legend,
                        title = if (state.view == PeriodKind.MONTH) stringResource(R.string.home_absences_month) else stringResource(R.string.home_absences_week),
                        periodStart = state.period.start,
                        hidden = absenceLegendHidden,
                        onHiddenChange = onAbsenceLegendHidden,
                    )
                }
            }
            // « Tout est fait » (1.9.0) : la carte remplace la liste du jour ; un créneau en cours, qui
            // peut attendre, reste proposé dessous sans être présenté comme « à faire aujourd'hui ».
            if (allDone) {
                item {
                    Spacer(Modifier.height(8.dp))
                    AllDoneCard()
                }
            }
            if (!allDone || rows.isNotEmpty()) item {
                Spacer(Modifier.height(8.dp))
                val title = if (allDone) R.string.home_open_slots_title else R.string.home_today_title
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (state.absentToday.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.home_absent_today, state.absentToday.first().name),
                        color = palette.muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (state.loaded && rows.isEmpty() && !allDone) {
                item {
                    Text(
                        if (state.absentToday.isNotEmpty()) {
                            stringResource(R.string.home_nothing_absent)
                        } else {
                            stringResource(R.string.home_nothing)
                        },
                        color = palette.muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            itemsIndexed(rows, key = { _, item -> item.occurrenceId }) { index, item ->
                key(undone[item.occurrenceId] ?: 0) { SwipeToDoneRow(
                    item = item,
                    late = Planner.isLate(item, state.today),
                    daysLeft = Planner.daysLeft(item, state.today),
                    sparks = if (look.sparks && sparks.enabled) SparkStyle.of(eclat.sparks, item.sticker) else null,
                    onLeaving = { leaving[item.occurrenceId] = LeavingRow(index, item) },
                    onLeft = { leaving.remove(item.occurrenceId) },
                    onOpen = { onEditTask(item.taskId) },
                    onDone = {
                        viewModel.markDone(item.occurrenceId)
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            val result = snackbar.showSnackbar(
                                message = viewModel.doneMessage(item.taskName),
                                actionLabel = cancelLabel,
                                duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                leaving.remove(item.occurrenceId)
                                undone[item.occurrenceId] = (undone[item.occurrenceId] ?: 0) + 1
                                viewModel.undoDone(item.occurrenceId)
                            }
                        }
                    },
                ) }
            }
            if (allDone && state.doneToday.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.home_done_today_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                items(state.doneToday, key = { "faite-${it.occurrenceId}" }) { DoneTodayRow(it) }
            }
        }
        FinaleRain(finale)
        FinaleSun(finale)
        SparkOverlay(sparks)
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
                viewModel.markDone(occ.occurrenceId, fromDay = day.date)
                if (sparksOn) scope.launch {
                    delay(150) // la gommette est passée au vert, à sa place définitive
                    sparks.burstAt(occ.occurrenceId, SparkStyle.of(sparkChoice, occ.sticker))
                }
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        message = viewModel.doneMessage(occ.taskName),
                        actionLabel = cancelLabel,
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
                        message = catchUpMessage,
                        actionLabel = cancelLabel,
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
