package com.idoz.taskmanager.ui.create

import com.idoz.taskmanager.core.Absence
import com.idoz.taskmanager.core.DatePick
import com.idoz.taskmanager.core.DateSpan
import com.idoz.taskmanager.core.Repetition
import com.idoz.taskmanager.core.TaskForm
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.ui.French
import com.idoz.taskmanager.ui.label
import com.idoz.taskmanager.ui.shortLabel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Textes du formulaire de tâche (incrément 10), repris des maquettes validées le 17 déc. */
object FormTexts {
    const val HINT = "Touchez 1 jour pour une date fixe, ou 2 jours pour un créneau (premier et dernier jour)."
    const val NO_DATE_NOTE = "Choisissez d'abord une date : la répétition et « Faisable hors domicile » se débloqueront."
    const val SHOW_NEXT = "Afficher les 3 prochaines occurrences"
    const val HIDE_NEXT = "Masquer les prochaines occurrences"
    const val CLEAR = "Effacer"
    const val AWAY_FORCED = "Cochée d'office : cette date tombe pendant une absence."
    const val AWAY_LOCKED = "Impossible de décocher : la date choisie tombe pendant une absence. Changez d'abord la date."

    private val weekdayDay = DateTimeFormatter.ofPattern("EEEE d", French)
    private val weekdayDayMonth = DateTimeFormatter.ofPattern("EEEE d MMM", French)
    private val weekdayDayMonthLong = DateTimeFormatter.ofPattern("EEEE d MMMM", French)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", French)

    private fun year(day: LocalDate, today: LocalDate) = if (day.year != today.year) " ${day.year}" else ""

    /** « Date fixe : jeudi 24 décembre », « Créneau : du lundi 21 au mercredi 30 déc. ». */
    fun summaryTitle(pick: DatePick, today: LocalDate): String {
        val start = pick.start ?: return "Aucune date choisie"
        val end = pick.end ?: return "Date fixe : ${start.format(weekdayDayMonthLong)}${year(start, today)}"
        val from = if (start.month == end.month && start.year == end.year) {
            start.format(weekdayDay)
        } else {
            start.format(weekdayDayMonth) + (if (start.year != end.year) " ${start.year}" else "")
        }
        return "Créneau : du $from au ${end.format(weekdayDayMonth)}${year(end, today)}"
    }

    fun summarySub(pick: DatePick): String = when {
        pick.isEmpty -> "Touchez un jour dans le calendrier."
        pick.isFixed -> "Touchez un 2e jour pour en faire un créneau."
        else -> "${pick.length} jours · un nouveau toucher recommence la sélection."
    }

    fun weeksLabel(weeks: Int): String = if (weeks == 1) "Chaque semaine" else "Toutes les $weeks semaines"

    /** « Le 24 du mois », « Le 1er du mois », « Le 31 du mois (ou le dernier jour) » à partir du 29. */
    fun monthDateLabel(start: LocalDate): String =
        "Le ${if (start.dayOfMonth == 1) "1er" else start.dayOfMonth.toString()} du mois" +
            if (start.dayOfMonth >= 29) " (ou le dernier jour)" else ""

    /** « Le 4e jeudi », « Le 1er lundi », « Le dernier vendredi ». */
    fun monthWeekdayLabel(start: LocalDate): String {
        val ordinal = when (val n = TaskRules.weekdayOrdinal(start)) {
            -1 -> "dernier"
            1 -> "1er"
            else -> "${n}e"
        }
        return "Le $ordinal ${start.dayOfWeek.label()}"
    }

    /** Rythme impossible pour la longueur du créneau, ou null. */
    fun rhythmWarning(pick: DatePick, tab: Repetition, weeks: Int): String? {
        if (!pick.isSlot) return null
        val length = pick.length
        return when {
            tab == Repetition.WEEKS && weeks < TaskForm.minWeeks(length) ->
                "Créneau de $length jours : il faut au moins ${TaskForm.minWeeks(length)} semaines entre deux créneaux."
            tab == Repetition.MONTH && TaskForm.tooLongForMonth(length) ->
                "Créneau de $length jours : trop long pour une répétition chaque mois (28 jours au plus)."
            else -> null
        }
    }

    /** « jeu. 24 déc. · dim. 24 janv. · … » ou « du lun. 21 déc. au mer. 30 déc. · … ». */
    fun nextText(spans: List<DateSpan>): String = spans.joinToString(" · ") { span ->
        if (span.start == span.end) span.start.shortLabel() else "du ${span.start.shortLabel()} au ${span.end.shortLabel()}"
    }

    /** Période d'une absence : « 26–29 déc. », « 30 déc.–2 janv. ». */
    fun absenceRange(absence: Absence): String = when {
        absence.start == absence.end -> absence.start.format(dayMonth)
        absence.start.month == absence.end.month -> "${absence.start.dayOfMonth}–${absence.end.format(dayMonth)}"
        else -> "${absence.start.format(dayMonth)}–${absence.end.format(dayMonth)}"
    }

    /**
     * Zone sous le calendrier (FORM-02) : astuce sur les hachures quand le mois affiché contient
     * une absence, « Les jours hachurés sont vos absences prévues (26–29 déc.). »
     */
    fun absenceTip(absences: List<Absence>): String =
        "Les jours hachurés sont vos absences prévues (${absences.sortedBy { it.start }.joinToString(", ") { absenceRange(it) }})."

    /** Astuces de saisie (FORM-02), une par ouverture du formulaire, à tour de rôle. */
    val TIPS = listOf(
        "Astuce : re-touchez la date choisie pour la désélectionner.",
        "Astuce : un nouveau toucher recommence la sélection.",
        "Astuce : en changeant de mois, la 1re date touchée reste choisie.",
        "Astuce : un créneau peut commencer avant aujourd'hui s'il n'est pas encore fini.",
    )

    private var tipCounter = kotlin.random.Random.nextInt(TIPS.size)

    /** Astuce de la prochaine ouverture du formulaire (la suivante dans la liste). */
    fun nextTip(): Int = (tipCounter++).mod(TIPS.size)

    /** Erreur de date affichée en rouge dans la zone sous le calendrier (FORM-02). */
    fun dateError(error: TaskRules.ScheduleError, slot: Boolean): String? = when (error) {
        TaskRules.ScheduleError.IN_THE_PAST ->
            if (slot) {
                "Ce créneau est déjà terminé : choisissez une période qui n'est pas passée."
            } else {
                "Cette date est passée : choisissez aujourd'hui ou une date à venir, ou touchez un 2e jour pour un créneau en cours."
            }
        TaskRules.ScheduleError.END_BEFORE_START -> "La fin du créneau doit être après son début."
        else -> null
    }
}
