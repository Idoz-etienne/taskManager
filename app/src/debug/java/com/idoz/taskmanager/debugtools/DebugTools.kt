package com.idoz.taskmanager.debugtools

import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.TaskManagerApp
import com.idoz.taskmanager.core.AppDay
import com.idoz.taskmanager.core.HistorySample
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.SimulatedTime
import com.idoz.taskmanager.core.SimulatedAlarm
import com.idoz.taskmanager.core.ShiftNotice
import com.idoz.taskmanager.notify.DailyReminder
import com.idoz.taskmanager.notify.Notifier
import com.idoz.taskmanager.notify.ReminderStore
import com.idoz.taskmanager.data.TaskRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.random.Random

/**
 * Actions du menu « Outils de test » (variante debug). Chaque réglage du temps est suivi de
 * ce que fait l'app à un vrai changement de jour ou d'alarme : statuts du jour (décalages,
 * manquées, notifications de décalage) puis rappel quotidien recalculé.
 */
class DebugTools(
    private val settings: DebugSettings,
    private val repository: () -> TaskRepository,
    private val reminder: () -> DailyReminder,
    private val store: ReminderStore,
    private val notifier: Notifier,
    private val realNow: () -> LocalDateTime = LocalDateTime::now,
    private val realNextAlarm: () -> LocalDateTime? = { null },
    private val random: () -> Random = { Random(System.nanoTime()) },
    /** Réglages de l'app (éclat, incrément 12). */
    private val userSettings: UserSettings? = null,
) {
    data class State(
        val realDate: LocalDate,
        val realNow: LocalDateTime,
        val simulatedNow: LocalDateTime,
        /** Jour de l'app (commence à 4 h) : la veille de la date du calendrier entre 0 h et 4 h. */
        val appDay: LocalDate,
        val offsetMinutes: Long,
        val alarm: SimulatedAlarm,
        /** Prochaine alarme du réveil telle que l'app la voit. */
        val seenAlarm: LocalDateTime?,
        val lastHandledDay: LocalDate?,
        val planned: LocalDateTime?,
    )

    fun state(): State {
        val time = settings.time
        val now = realNow()
        return State(
            realDate = now.toLocalDate(),
            realNow = now,
            simulatedNow = time.now(now),
            appDay = AppDay.of(time.now(now)),
            offsetMinutes = time.offsetMinutes,
            alarm = time.alarm,
            seenAlarm = time.nextAlarm(now, realNextAlarm()),
            lastHandledDay = store.lastHandledDay,
            planned = store.planned,
        )
    }

    /** Avance (ou recule) la date simulée de [days] jours (l'heure ne change pas). */
    suspend fun moveDays(days: Long) = moveMinutes(days * SimulatedTime.MINUTES_PER_DAY)

    /** Avance (ou recule) l'heure simulée de [minutes] minutes. */
    suspend fun moveMinutes(minutes: Long) = setOffset(settings.time.offsetMinutes + minutes)

    /**
     * Amène l'heure de l'app à la prochaine [time] (jamais dans le passé) : « aller à 1 h »
     * à 22 h mène à 1 h cette nuit, donc encore le même jour de l'app.
     */
    suspend fun goToNext(time: LocalTime) = setOffset(settings.time.offsetToNext(realNow(), time))

    /** Retour au temps réel (les décalages déjà appliqués restent). */
    suspend fun backToRealDate() = setOffset(0)

    private suspend fun setOffset(minutes: Long) {
        val before = state().appDay
        settings.time = settings.time.withOffset(minutes)
        // Un jour déjà simulé peut être rejoué : sa fin de journée aussi.
        if (state().appDay != before) replayFinale()
        applyTimeChange()
    }

    /** Remplace l'alarme du réveil vue par l'app, puis recalcule le rappel (comme un changement de réveil). */
    suspend fun setAlarm(alarm: SimulatedAlarm) {
        settings.time = settings.time.copy(alarm = alarm)
        reminder().sync()
    }

    /**
     * Réveil simulé dans [minutes] minutes, rappel du jour réarmé : le vrai rappel part à
     * cette heure (si au moins une tâche est à faire), par une vraie alarme Android.
     */
    suspend fun alarmIn(minutes: Long) {
        // L'alarme simulée est une heure de l'app : « dans 2 min » se compte depuis l'heure de
        // l'app, pas l'heure réelle (sinon, avec un décalage, le réveil tombait au lendemain).
        settings.time = settings.time.copy(alarm = SimulatedAlarm.inMinutes(settings.time.now(realNow()), minutes))
        rearmToday()
    }

    /** Oublie que le rappel du jour a été traité, puis rejoue la règle du rappel. */
    suspend fun rearmToday() {
        store.lastHandledDay = null
        store.planned = null
        reminder().sync()
    }

    /** Envoie le rappel du jour maintenant, sans toucher à sa programmation. Renvoie le nombre de tâches. */
    suspend fun sendReminderNow(): Int {
        val repo = repository()
        repo.refreshDay()
        val items = repo.todayItems()
        notifier.showReminder(items, repo.postponableIds(items))
        return items.size
    }

    /**
     * Renvoie la notification de décalage (avec « Déjà faite ») de chaque date flexible
     * décalée encore à faire aujourd'hui. Renvoie leur nombre (0 : rien à notifier).
     */
    suspend fun resendShiftNotices(): Int {
        val repo = repository()
        repo.refreshDay()
        val notices = repo.todayItems()
            .filter { !it.isSlot && it.shifts > 0 && it.status == OccurrenceStatus.TODO }
            .let { items -> items to repo.postponableIds(items) }
            .let { (items, postponable) ->
                items.map {
                    ShiftNotice(it.occurrenceId, it.taskId, it.taskName, it.originalDate, it.date, it.shifts, it.occurrenceId in postponable)
                }
            }
        if (notices.isNotEmpty()) notifier.onShifted(notices)
        return notices.size
    }

    /**
     * Statistiques : ajoute un historique fictif de [HistorySample.COUNT] tâches sur
     * [HistorySample.WEEKS] semaines (≈ 70 faites dont certaines après décalage, ≈ 25 manquées,
     * quelques-unes en retard aujourd'hui), réparties sur 4 tâches « (test) ». Les tâches sont
     * rangées dans les catégories existantes, à tour de rôle (la dernière sans catégorie).
     * Renvoie les entrées ajoutées.
     */
    suspend fun generateHistory(): List<HistorySample.Entry> {
        val repo = repository()
        val entries = HistorySample.generate(repo.appNow(), random())
        val categories = repo.categories()
        entries.groupBy { it.task }.toSortedMap().forEach { (i, list) ->
            val category = if (i < HistorySample.TASKS - 1) categories.getOrNull(i % maxOf(categories.size, 1)) else null
            repo.addHistory("${HISTORY_NAMES[i]} (test)", category?.id, list)
        }
        return entries
    }

    /** Badges (BAD-08) : débloque toute la série de l'année et l'Héritage (popin à l'ouverture d'Hokori). */
    suspend fun unlockAllBadges() = repository().badges.unlockAll()

    /** Badges (BAD-08) : efface badges et tirages ; le prochain calcul les refait depuis l'historique. */
    suspend fun clearBadges() {
        repository().badges.clearAll()
        // Seule exception au « le palier ne redescend jamais » (décision du 17 déc., point 11).
        userSettings?.resetEclat()
    }

    /** Éclat (ECL-10) : force un palier de 0 au dernier codé pour voir chaque rendu, ou null pour le calcul normal. */
    fun forceEclat(palier: Int?) {
        userSettings?.setEclatForced(palier?.coerceIn(0, com.idoz.taskmanager.core.Eclat.MAX_PALIER))
    }

    /** Éclat, palier 8 : oublie que l'animation de fin de journée a été vue aujourd'hui. */
    fun replayFinale() {
        userSettings?.setFinalePlayedOn(null)
    }

    /** Palier forcé, ou null (calcul normal). */
    fun forcedEclat(): Int? = userSettings?.eclatForced?.value

    /** Badges (BAD-08) : refait le tirage des surprises de l'année (badges gagnés gardés). */
    suspend fun redrawBadges(): List<String> {
        val badges = repository().badges
        badges.redraw()
        return badges.state().surprisesOf(repository().today().year)
    }

    /** Remet le temps réel et l'alarme réelle. */
    suspend fun resetAll() {
        settings.clear()
        applyTimeChange()
    }

    private suspend fun applyTimeChange() {
        // Comme à l'ouverture de l'app un nouveau jour : décalages / manquées, puis rappel.
        repository().refreshDay()
        reminder().sync()
    }

    companion object {
        /** Noms des tâches de l'historique fictif, de la plus faite à la moins faite. */
        val HISTORY_NAMES = listOf("Vaisselle", "Balai", "Lessive", "Courses")

        fun from(app: TaskManagerApp, realNextAlarm: () -> LocalDateTime?) = DebugTools(
            settings = DebugSettings(app),
            repository = { app.repository },
            reminder = { app.reminder },
            store = ReminderStore(app),
            notifier = app.notifier,
            realNextAlarm = realNextAlarm,
            userSettings = app.settings,
        )
    }
}
