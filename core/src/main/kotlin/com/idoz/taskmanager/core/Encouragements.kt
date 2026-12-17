package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate

/** Situation du jour qui choisit la famille du message d'accueil (incrément 9). */
enum class WelcomeContext { ABSENCE_RETURN, LATE, NEW_MONTH, MONDAY, ORDINARY }

/**
 * Messages bienveillants (incrément 9, MOT-01 / MOT-04) : 26 messages validés le 16 déc.,
 * au vouvoiement et non genrés. Jamais de reproche ni de mention des tâches manquées.
 *
 * Accueil : une famille selon la situation du jour ([situation]), puis un message de la famille
 * tiré comme [Greetings] (stable dans la journée, jamais le même deux jours de suite dans une
 * famille). Tâche faite : un des messages « tâche faite », à la suite.
 */
object Encouragements {

    /** Après un retard (une tâche en retard ou décalée est à faire aujourd'hui). */
    val LATE = Greetings(
        listOf(
            "Pas de souci, on reprend où on en était.",
            "Un petit retard, rien de grave. Une tâche à la fois.",
            "La vie a ses imprévus. On s'y remet tranquillement ?",
            "Ce qui compte, c'est de reprendre.",
            "On ne regarde pas en arrière : la suite vous attend.",
            "Doucement mais sûrement.",
            "Reprendre, c'est déjà avancer.",
            "Une tâche après l'autre, ça finit toujours par se faire.",
        ),
    )

    /** Le lundi. */
    val MONDAY = Greetings(
        listOf(
            "Nouvelle semaine, page blanche.",
            "Une semaine toute neuve vous attend.",
            "Lundi, le bon moment pour (re)commencer.",
            "C'est lundi : on fait le point, et c'est parti.",
        ),
    )

    /** Le 1er du mois. */
    val NEW_MONTH = Greetings(
        listOf(
            "Nouveau mois, nouveau départ.",
            "Un mois tout frais commence.",
            "Un mois de plus, et vos habitudes avec.",
            "Nouveau mois : vos tâches sont prêtes.",
        ),
    )

    /** Au retour d'une absence. */
    val ABSENCE_RETURN = Greetings(
        listOf(
            "Bon retour ! On reprend en douceur.",
            "Ça fait plaisir de vous revoir. Voici ce qui vous attend.",
            "Vous revoilà ! Rien ne presse, on s'y remet.",
            "La maison vous attendait.",
        ),
    )

    /** Après une tâche faite (centré sur la tâche). */
    val DONE: List<String> = listOf(
        "C'est fait, et bien fait.",
        "Une de moins !",
        "Votre intérieur vous dit merci.",
        "Et une case de cochée !",
        "Ça, c'est fait.",
        "Voilà une bonne chose de faite.",
    )

    /** Jours après la fin d'une absence pendant lesquels on souhaite « bon retour ». */
    const val RETURN_DAYS = 3L

    /**
     * Famille du jour, par priorité : retour d'absence (dans les [RETURN_DAYS] jours qui suivent
     * sa fin, hors absence aujourd'hui), retard, 1er du mois, lundi, sinon jour ordinaire.
     */
    fun situation(today: LocalDate, hasLate: Boolean, absences: AbsenceCalendar): WelcomeContext = when {
        isReturn(today, absences) -> WelcomeContext.ABSENCE_RETURN
        hasLate -> WelcomeContext.LATE
        today.dayOfMonth == 1 -> WelcomeContext.NEW_MONTH
        today.dayOfWeek == DayOfWeek.MONDAY -> WelcomeContext.MONDAY
        else -> WelcomeContext.ORDINARY
    }

    private fun isReturn(today: LocalDate, absences: AbsenceCalendar): Boolean =
        !absences.isBlocked(today) &&
            absences.blocks.any { it.end.isBefore(today) && !it.end.isBefore(today.minusDays(RETURN_DAYS)) }

    /** Une tâche du jour est en retard : créneau dépassé, ou date flexible décalée. */
    fun hasLate(todayItems: List<OccurrenceView>, today: LocalDate): Boolean =
        todayItems.any { Planner.isLate(it, today) || (!it.isSlot && it.shifts > 0) }

    /** Message d'accueil du jour ; [ordinary] : liste des jours ordinaires. */
    fun welcome(
        today: LocalDate,
        hasLate: Boolean,
        absences: AbsenceCalendar,
        ordinary: Greetings = Greetings.DEFAULT,
    ): String = when (situation(today, hasLate, absences)) {
        WelcomeContext.ABSENCE_RETURN -> ABSENCE_RETURN
        WelcomeContext.LATE -> LATE
        WelcomeContext.NEW_MONTH -> NEW_MONTH
        WelcomeContext.MONDAY -> MONDAY
        WelcomeContext.ORDINARY -> ordinary
    }.messageFor(today)

    /** [n]-ième message « tâche faite » (les messages se suivent, puis recommencent). */
    fun done(n: Int): String = DONE[Math.floorMod(n, DONE.size)]
}
