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
 * famille). Tâche faite : un des messages « tâche faite » tiré au hasard, à la suite.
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

    /**
     * Mise en place (1re ouverture avec la 0.10.0) : un retour d'absence terminé depuis au plus
     * [RETURN_DAYS] jours est encore salué ; les absences plus anciennes sont notées comme vues.
     */
    const val RETURN_DAYS = 3L

    /**
     * Famille du jour, par priorité (choix tranchés le 17 déc., inc.10) : retour d'absence (à la
     * 1re ouverture après l'absence, voir [returnCheck]), 1er du mois, lundi, retard, sinon jour
     * ordinaire.
     */
    fun situation(today: LocalDate, hasLate: Boolean, absenceReturn: Boolean): WelcomeContext = when {
        absenceReturn -> WelcomeContext.ABSENCE_RETURN
        today.dayOfMonth == 1 -> WelcomeContext.NEW_MONTH
        today.dayOfWeek == DayOfWeek.MONDAY -> WelcomeContext.MONDAY
        hasLate -> WelcomeContext.LATE
        else -> WelcomeContext.ORDINARY
    }

    /** Dernier jour de la dernière absence terminée avant [today], ou null (ou absent aujourd'hui). */
    fun lastReturn(today: LocalDate, absences: AbsenceCalendar): LocalDate? {
        if (absences.isBlocked(today)) return null
        return absences.blocks.map { it.end }.filter { it.isBefore(today) }.maxOrNull()
    }

    /**
     * Retour d'absence salué (choix tranché le 17 déc.) : à la 1re ouverture de l'app après la
     * fin d'une absence, puis toute cette journée-là. [previous] : ce qui a été noté la dernière
     * fois (null avant la toute première ouverture). Rend aussi la nouvelle note à garder.
     */
    fun returnCheck(today: LocalDate, absences: AbsenceCalendar, previous: ReturnGreeting?): ReturnCheck {
        val end = lastReturn(today, absences)
        return when {
            previous == null -> {
                val greet = end != null && !end.isBefore(today.minusDays(RETURN_DAYS))
                ReturnCheck(greet, ReturnGreeting(end ?: ReturnGreeting.NONE, today, greet))
            }
            end != null && end.isAfter(previous.absenceEnd) -> ReturnCheck(true, ReturnGreeting(end, today, true))
            end != null && end == previous.absenceEnd && previous.greeted && previous.on == today ->
                ReturnCheck(true, previous)
            else -> ReturnCheck(false, previous)
        }
    }

    /** Une tâche du jour est en retard : créneau dépassé, ou date flexible décalée. */
    fun hasLate(todayItems: List<OccurrenceView>, today: LocalDate): Boolean =
        todayItems.any { Planner.isLate(it, today) || (!it.isSlot && it.shifts > 0) }

    /** Message d'accueil du jour ; [ordinary] : liste des jours ordinaires. */
    fun welcome(
        today: LocalDate,
        hasLate: Boolean,
        absenceReturn: Boolean,
        ordinary: Greetings = Greetings.DEFAULT,
    ): String = when (situation(today, hasLate, absenceReturn)) {
        WelcomeContext.ABSENCE_RETURN -> ABSENCE_RETURN
        WelcomeContext.LATE -> LATE
        WelcomeContext.NEW_MONTH -> NEW_MONTH
        WelcomeContext.MONDAY -> MONDAY
        WelcomeContext.ORDINARY -> ordinary
    }.messageFor(today)

    /**
     * Message « tâche faite », tiré au hasard (choix tranché le 17 déc.), jamais le même que
     * [previous] ; toujours général, sans le nom de la tâche.
     */
    fun randomDone(random: kotlin.random.Random, previous: String? = null): String {
        val pool = DONE.filter { it != previous }
        return pool[random.nextInt(pool.size)]
    }
}

/** Fin d'absence déjà vue à l'accueil ([on] : jour de l'ouverture ; [greeted] : saluée ce jour-là). */
data class ReturnGreeting(val absenceEnd: LocalDate, val on: LocalDate, val greeted: Boolean) {
    companion object {
        /** Aucune absence terminée à la mise en place. */
        val NONE: LocalDate = LocalDate.of(1970, 1, 1)
    }
}

/** Résultat de [Encouragements.returnCheck] : saluer le retour, et la note à garder. */
data class ReturnCheck(val greet: Boolean, val record: ReturnGreeting)
