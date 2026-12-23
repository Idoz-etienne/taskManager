package com.idoz.taskmanager

import com.idoz.taskmanager.ui.eclat.EclatViewModel
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.idoz.taskmanager.ui.absences.AbsenceFormScreen
import com.idoz.taskmanager.ui.absences.AbsencesScreen
import com.idoz.taskmanager.ui.absences.AbsencesViewModel
import com.idoz.taskmanager.ui.absences.shortcutAbsenceSpan
import com.idoz.taskmanager.ui.backup.BackupScreen
import com.idoz.taskmanager.ui.badges.BadgePopin
import com.idoz.taskmanager.ui.badges.BadgeSheet
import com.idoz.taskmanager.ui.badges.BadgesScreen
import com.idoz.taskmanager.ui.badges.BadgesViewModel
import com.idoz.taskmanager.ui.categories.CategoriesScreen
import com.idoz.taskmanager.ui.categories.CategoriesViewModel
import com.idoz.taskmanager.ui.categories.CategoryFormScreen
import com.idoz.taskmanager.ui.conflicts.ConflictsScreen
import com.idoz.taskmanager.ui.conflicts.ConflictsViewModel
import com.idoz.taskmanager.ui.backup.BackupViewModel
import com.idoz.taskmanager.ui.create.CreateTaskScreen
import com.idoz.taskmanager.ui.history.HistoryScreen
import com.idoz.taskmanager.ui.create.CreateTaskViewModel
import com.idoz.taskmanager.ui.home.EclatDecor
import com.idoz.taskmanager.ui.home.HomeScreen
import com.idoz.taskmanager.ui.home.HomeViewModel
import com.idoz.taskmanager.ui.home.notificationsBannerText
import com.idoz.taskmanager.ui.tasks.TaskListScreen
import com.idoz.taskmanager.ui.tasks.TaskListViewModel
import com.idoz.taskmanager.ui.theme.TaskManagerTheme
import com.idoz.taskmanager.ui.settings.SettingsScreen
import com.idoz.taskmanager.ui.stats.DetailScreen
import com.idoz.taskmanager.ui.stats.DetailViewModel
import com.idoz.taskmanager.ui.stats.StatsScreen
import com.idoz.taskmanager.ui.stats.StatsViewModel
import com.idoz.taskmanager.core.PeriodKind
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import com.idoz.taskmanager.data.Appearance

/**
 * Navigation par état : une pile d'écrans encodée en texte (sauvegardable telle quelle),
 * ex. "HOME/TASKS/EDIT:3".
 */
private object Nav {
    const val HOME = "HOME"
    const val CREATE = "CREATE"
    const val TASKS = "TASKS"
    const val BACKUP = "BACKUP"
    const val ABSENCES = "ABSENCES"
    const val ABSENCE_NEW = "ABSENCE_NEW"
    const val CONFLICTS = "CONFLICTS"
    const val SETTINGS = "SETTINGS"
    const val CATEGORIES = "CATEGORIES"
    const val CATEGORY_NEW = "CATEGORY_NEW"

    /** Nouvelle catégorie ouverte depuis le formulaire de tâche : elle y est choisie au retour. */
    const val CATEGORY_NEW_FOR_TASK = "CATEGORY_NEW_FOR_TASK"
    const val STATS = "STATS"
    const val DETAIL = "DETAIL"
    const val BADGES = "BADGES"
    fun badgesYear(year: Int) = "BADGES_YEAR:$year"
    fun edit(id: Long) = "EDIT:$id"
    fun absenceEdit(id: Long) = "ABSENCE_EDIT:$id"
    fun categoryEdit(id: Long) = "CATEGORY_EDIT:$id"
    fun history(id: Long) = "HISTORY:$id"
}

class MainActivity : ComponentActivity() {

    /** Incrémenté à chaque appui sur une notification : retour à l'accueil, semaine du jour. */
    private val openTodayRequests = mutableIntStateOf(0)

    /** Raccourci du lanceur demandé (action, compteur pour relancer la même action). */
    private val shortcutRequest = mutableStateOf<Pair<String, Int>?>(null)

    /** Notifications autorisées ; relu à chaque retour dans l'app (l'utilisateur a pu changer le réglage). */
    private val notificationsEnabled = mutableStateOf(true)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshNotificationsEnabled() }

    private fun refreshNotificationsEnabled() {
        notificationsEnabled.value = (application as TaskManagerApp).notifier.enabled()
    }

    /**
     * Bandeau « Activer les notifications » : demande système sur Android 13+ (tant qu'elle
     * est possible), sinon réglages des notifications de l'app.
     */
    private fun enableNotifications() {
        val canAsk = Build.VERSION.SDK_INT >= 33 &&
            (!askedBefore() || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
        if (canAsk) {
            getPreferences(MODE_PRIVATE).edit().putBoolean(KEY_ASKED, true).apply()
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val settings = if (Build.VERSION.SDK_INT >= 26) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            }
            startActivity(settings)
        }
    }

    private fun askedBefore() = getPreferences(MODE_PRIVATE).getBoolean(KEY_ASKED, false)

    private fun handle(intent: Intent?) {
        when (val action = intent?.action) {
            ACTION_OPEN_TODAY -> openTodayRequests.intValue++
            ACTION_OPEN_TASKS, ACTION_NEW_TASK, ACTION_NEW_ABSENCE -> shortcutRequest.value = action to (shortcutRequest.value?.second ?: 0) + 1
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshNotificationsEnabled()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        // Filet de sécurité : le rappel quotidien est (re)programmé à chaque ouverture de l'app.
        lifecycleScope.launch { (application as TaskManagerApp).reminder.sync() }
        enableEdgeToEdge()
        val app = application as TaskManagerApp
        val repository = app.repository
        val version = packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        val factory = viewModelFactory {
            initializer { HomeViewModel(repository, app.settings.firstName, returnGreetings = app.settings) }
            initializer { CreateTaskViewModel(repository) }
            initializer { TaskListViewModel(repository) }
            // Après un import, le rappel du jour est recalculé sur les nouvelles données.
            // Sauvegarde v4 (incrément 12) : prénom et éclat exportés, repris à l'import.
            initializer {
                BackupViewModel(
                    repository,
                    version,
                    onImported = { app.reminder.sync() },
                    preferences = app.settings::preferences,
                    restorePreferences = app.settings::restore,
                )
            }
            initializer { AbsencesViewModel(repository) }
            initializer { ConflictsViewModel(repository) }
            initializer { CategoriesViewModel(repository) }
            initializer { StatsViewModel(repository) }
            initializer { DetailViewModel(repository) }
            initializer { BadgesViewModel(repository.badges) }
            initializer { EclatViewModel(app.settings, repository.badges.observeCount()) }
        }
        setContent {
            val eclat: EclatViewModel = viewModel(factory = factory)
            val eclatState by eclat.state.collectAsState()
            // Réglages des notifications (inc.14 C4) : bandeau d'accueil et recalcul du rappel.
            val reminderOn by app.settings.reminderEnabled.collectAsState()
            val shiftNoticesOn by app.settings.shiftNotices.collectAsState()
            // Thème sombre (F8) : Réglages › Mode sombre, qui suit le téléphone par défaut.
            val appearance by app.settings.appearance.collectAsState()
            val dark = when (appearance) {
                Appearance.SYSTEM -> isSystemInDarkTheme()
                Appearance.LIGHT -> false
                Appearance.DARK -> true
            }
            LaunchedEffect(dark) {
                val bars = if (dark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            TaskManagerTheme(eclat = eclatState.theme, dark = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var stack by rememberSaveable { mutableStateOf(Nav.HOME) }
                    val screen = stack.substringAfterLast('/')
                    val home: HomeViewModel = viewModel(factory = factory)
                    val form: CreateTaskViewModel = viewModel(factory = factory)
                    val tasks: TaskListViewModel = viewModel(factory = factory)
                    val backup: BackupViewModel = viewModel(factory = factory)
                    val absences: AbsencesViewModel = viewModel(factory = factory)
                    val conflicts: ConflictsViewModel = viewModel(factory = factory)
                    val categories: CategoriesViewModel = viewModel(factory = factory)
                    val stats: StatsViewModel = viewModel(factory = factory)
                    val detail: DetailViewModel = viewModel(factory = factory)
                    val badges: BadgesViewModel = viewModel(factory = factory)

                    fun push(s: String) {
                        stack = "$stack/$s"
                    }
                    fun pop() {
                        stack = stack.substringBeforeLast('/', Nav.HOME)
                    }
                    fun openEdit(id: Long) {
                        form.startEdit(id) // formulaire pré-rempli
                        push(Nav.edit(id))
                    }

                    fun openConflicts() {
                        conflicts.reset()
                        if (screen != Nav.CONFLICTS) push(Nav.CONFLICTS)
                    }

                    if (screen != Nav.HOME) BackHandler { pop() }
                    // Appui sur une notification : accueil et liste du jour (US-23).
                    val openToday = openTodayRequests.intValue
                    LaunchedEffect(openToday) {
                        if (openToday > 0) {
                            stack = Nav.HOME
                            home.showView(PeriodKind.WEEK)
                            home.backToToday()
                        }
                    }
                    // Raccourcis du lanceur (B12) : l'écran s'ouvre par-dessus l'accueil (Retour y ramène).
                    val shortcut = shortcutRequest.value
                    LaunchedEffect(shortcut) {
                        when (shortcut?.first) {
                            ACTION_OPEN_TASKS -> {
                                stack = Nav.HOME
                                tasks.reset()
                                push(Nav.TASKS)
                            }
                            ACTION_NEW_TASK -> {
                                stack = Nav.HOME
                                form.reset()
                                push(Nav.CREATE)
                            }
                            ACTION_NEW_ABSENCE -> {
                                stack = Nav.HOME
                                val span = shortcutAbsenceSpan(repository.today())
                                absences.startNew(span.start, span.end)
                                push(Nav.ABSENCE_NEW)
                            }
                        }
                    }
                    // Après une recréation de l'activité, le formulaire de modification est rechargé.
                    LaunchedEffect(screen) {
                        val id = screen.removePrefix("EDIT:").toLongOrNull()
                        if (screen.startsWith("EDIT:") && id != null && form.state.value.editingId != id) form.startEdit(id)
                        val absenceId = screen.removePrefix("ABSENCE_EDIT:").toLongOrNull()
                        if (absenceId != null && absences.form.value.editingId != absenceId) absences.startEdit(absenceId)
                        val categoryId = screen.removePrefix("CATEGORY_EDIT:").toLongOrNull()
                        if (categoryId != null && categories.form.value.editingId != categoryId) categories.startEdit(categoryId)
                        // Création : le formulaire est vide après une recréation de l'activité, sa forme proposée est relue.
                        val creating = screen == Nav.CATEGORY_NEW || screen == Nav.CATEGORY_NEW_FOR_TASK
                        if (creating && categories.form.value.let { it.shape == null || it.finished }) categories.startNew()
                    }
                    // Badges gagnés pas encore vus : popin juste après la coche, ou à l'ouverture (BAD-05).
                    val unseen by badges.unseen.collectAsState()
                    LaunchedEffect(unseen) { if (app.badgePopins) badges.showPopin(unseen) }
                    val popin by badges.popin.collectAsState()
                    // Éclat (incrément 12) : un palier franchi s'annonce dans la popin de badge s'il y en a
                    // une (ou va en avoir une), sinon en bandeau sur l'accueil ; l'animation attend la popin.
                    val popinPending = unseen.isNotEmpty() || popin.isNotEmpty()
                    fun closePopin() {
                        if (eclatState.announcement != null) eclat.announcementShown()
                        badges.closePopin()
                    }
                    val sheet by badges.sheet.collectAsState()
                    fun openGallery() {
                        if (screen != Nav.BADGES) push(Nav.BADGES)
                    }
                    val legendHidden by app.settings.absenceLegendHidden.collectAsState()
                    val finalePlayedOn by app.settings.finalePlayedOn.collectAsState()
                    Box(Modifier.fillMaxSize()) {
                    // Palier 15 : bande et fond du bas partout, sauf sur l'accueil (qui a les siens).
                    EclatDecor(on = screen != Nav.HOME) {
                    when {
                        screen == Nav.HOME -> HomeScreen(
                            home,
                            absenceLegendHidden = legendHidden,
                            onAbsenceLegendHidden = app.settings::setAbsenceLegendHidden,
                            onCreateTask = { date ->
                                form.reset(date) // formulaire neuf, pré-rempli sur la période affichée (US-18)
                                push(Nav.CREATE)
                            },
                            onCreateAbsence = { span ->
                                absences.startNew(span.start, span.end)
                                push(Nav.ABSENCE_NEW)
                            },
                            onOpenSettings = { push(Nav.SETTINGS) },
                            onOpenTasks = {
                                tasks.reset()
                                push(Nav.TASKS)
                            },
                            onOpenCategories = { push(Nav.CATEGORIES) },
                            onOpenStats = { push(Nav.STATS) },
                            onOpenBadges = ::openGallery,
                            onEditTask = ::openEdit,
                            notificationsBanner = notificationsBannerText(
                                applicationContext,
                                systemAllowed = notificationsEnabled.value,
                                reminderOn = reminderOn,
                                shiftNoticesOn = shiftNoticesOn,
                            ),
                            onEnableNotifications = ::enableNotifications,
                            onOpenAbsences = {
                                push(Nav.ABSENCES)
                            },
                            onOpenConflicts = ::openConflicts,
                            eclatBanner = eclatState.announcement.takeIf { !popinPending },
                            onEclatBannerClosed = eclat::announcementShown,
                            onEclatChoose = {
                                eclat.announcementShown()
                                push(Nav.SETTINGS)
                            },
                            eclatArrivals = eclatState.arrivals,
                            eclatBlocked = popinPending,
                            onEclatArrivalsPlayed = eclat::arrivalsPlayed,
                            finalePlayedOn = finalePlayedOn,
                            onFinalePlayed = app.settings::setFinalePlayedOn,
                        )
                        screen == Nav.CREATE || screen.startsWith("EDIT:") -> CreateTaskScreen(
                            viewModel = form,
                            onBack = ::pop,
                            onSaved = ::pop,
                            onOpenHistory = { id -> push(Nav.history(id)) },
                            onNewCategory = {
                                categories.startNew()
                                push(Nav.CATEGORY_NEW_FOR_TASK)
                            },
                        )
                        screen.startsWith("HISTORY:") -> {
                            val id = screen.removePrefix("HISTORY:").toLongOrNull() ?: -1L
                            val view by remember(id) { repository.observeTaskHistory(id) }.collectAsState(initial = null)
                            HistoryScreen(view, onBack = ::pop)
                        }
                        screen == Nav.TASKS -> TaskListScreen(
                            tasks,
                            onBack = ::pop,
                            onOpenTask = ::openEdit,
                            onCreateTask = {
                                form.reset()
                                push(Nav.CREATE) // après l'enregistrement, retour à « Mes tâches »
                            },
                        )
                        screen == Nav.BACKUP -> BackupScreen(backup, onBack = ::pop)
                        screen == Nav.ABSENCES -> AbsencesScreen(
                            absences,
                            onBack = ::pop,
                            onCreate = {
                                absences.startNew()
                                push(Nav.ABSENCE_NEW)
                            },
                            onEdit = {
                                absences.startEdit(it)
                                push(Nav.absenceEdit(it.id))
                            },
                            onOpenConflicts = ::openConflicts,
                        )
                        screen == Nav.ABSENCE_NEW || screen.startsWith("ABSENCE_EDIT:") -> AbsenceFormScreen(
                            absences,
                            onBack = ::pop,
                            onDone = { withConflicts ->
                                pop()
                                if (withConflicts) openConflicts()
                            },
                        )
                        screen == Nav.CONFLICTS -> ConflictsScreen(conflicts, onBack = ::pop)
                        screen == Nav.SETTINGS -> SettingsScreen(
                            app.settings,
                            eclat,
                            loadMoment = repository::recentMoment,
                            onReminderChanged = { lifecycleScope.launch { app.reminder.sync() } },
                            onBack = ::pop,
                            onOpenBackup = {
                                backup.reset()
                                push(Nav.BACKUP)
                            },
                        )
                        screen == Nav.CATEGORIES -> CategoriesScreen(
                            categories,
                            onBack = ::pop,
                            onCreate = {
                                categories.startNew()
                                push(Nav.CATEGORY_NEW)
                            },
                            onEdit = {
                                categories.startEdit(it)
                                push(Nav.categoryEdit(it))
                            },
                        )
                        screen == Nav.CATEGORY_NEW || screen == Nav.CATEGORY_NEW_FOR_TASK || screen.startsWith("CATEGORY_EDIT:") ->
                            CategoryFormScreen(
                                categories,
                                onBack = ::pop,
                                onDone = { created ->
                                    val forTask = screen == Nav.CATEGORY_NEW_FOR_TASK
                                    pop()
                                    if (forTask && created != null) form.onCategoryCreated(created)
                                },
                            )
                        screen == Nav.STATS -> StatsScreen(
                            stats,
                            onBack = ::pop,
                            onOpenDetail = {
                                detail.reset()
                                push(Nav.DETAIL)
                            }.takeIf { eclatState.detail },
                        )
                        screen == Nav.DETAIL -> DetailScreen(detail, onBack = ::pop)
                        screen == Nav.BADGES || screen.startsWith("BADGES_YEAR:") -> BadgesScreen(
                            badges,
                            year = screen.removePrefix("BADGES_YEAR:").toIntOrNull(),
                            onBack = ::pop,
                            onOpenYear = { push(Nav.badgesYear(it)) },
                        )
                    }
                    }
                    if (popin.isNotEmpty()) {
                        BadgePopin(
                            popin,
                            onOpen = badges::openSheet,
                            onGallery = {
                                closePopin()
                                openGallery()
                            },
                            onClose = ::closePopin,
                            eclat = eclatState.announcement,
                        )
                    }
                    sheet?.let { BadgeSheet(it, onClose = badges::closeSheet) }
                    }
                }
            }
        }
    }

    companion object {
        /** Action des notifications : ouvrir l'accueil sur la liste du jour. */
        const val ACTION_OPEN_TODAY = "com.idoz.taskmanager.action.OPEN_TODAY"

        /** Raccourcis du lanceur (res/xml/shortcuts.xml, B12). */
        const val ACTION_OPEN_TASKS = "com.idoz.taskmanager.action.OPEN_TASKS"
        const val ACTION_NEW_TASK = "com.idoz.taskmanager.action.NEW_TASK"
        const val ACTION_NEW_ABSENCE = "com.idoz.taskmanager.action.NEW_ABSENCE"

        private const val KEY_ASKED = "notification_permission_asked"
    }
}
