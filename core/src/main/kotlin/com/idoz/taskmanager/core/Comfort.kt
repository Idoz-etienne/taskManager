package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.random.Random

/** Vue mois (US-16) : grille de semaines complètes, du lundi au dimanche. */
object MonthGrid {

    /** Jours affichés pour [month] : du lundi de sa 1ʳᵉ semaine au dimanche de sa dernière (35 ou 42 jours). */
    fun days(month: YearMonth): List<LocalDate> {
        val first = Planner.weekStart(month.atDay(1))
        val last = month.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.toList()
    }

    /** Jours de la grille avec leurs gommettes ; les jours des mois voisins sont à estomper à l'affichage. */
    fun plan(
        month: YearMonth,
        today: LocalDate,
        occurrences: List<OccurrenceView>,
        absences: AbsenceCalendar = AbsenceCalendar.EMPTY,
    ): List<DayPlan> = Planner.days(days(month), today, occurrences, absences)
}

/**
 * Message d'accueil (US-17), tiré d'une liste fixe. Les messages sont distribués par cycles :
 * chaque cycle de [messages].size jours est un tirage sans remise (ordre pseudo-aléatoire fixé
 * par le numéro du cycle), et le premier jour d'un cycle ne répète jamais le dernier du
 * précédent. Le message du jour ne dépend donc que de la date : stable dans la journée,
 * jamais le même deux jours de suite.
 */
class Greetings(val messages: List<String>) {

    init {
        // Au moins 3 : l'échange des deux premiers ne touche alors jamais le dernier du cycle.
        require(messages.size >= 3) { "au moins trois messages" }
        require(messages.toSet().size == messages.size) { "messages en double" }
    }

    /** Message du jour [date]. */
    fun messageFor(date: LocalDate): String = messages[indexFor(date)]

    fun indexFor(date: LocalDate): Int {
        val n = messages.size
        val day = date.toEpochDay()
        val cycle = Math.floorDiv(day, n.toLong())
        val pos = Math.floorMod(day, n.toLong()).toInt()
        return cycleOrder(cycle)[pos]
    }

    /** Ordre d'un cycle ; échange les deux premiers s'il commencerait par le dernier du cycle précédent. */
    private fun cycleOrder(cycle: Long): List<Int> {
        val order = shuffled(cycle).toMutableList()
        val previousLast = shuffled(cycle - 1).last()
        if (order.first() == previousLast) {
            order[0] = order[1].also { order[1] = order[0] }
        }
        return order
    }

    private fun shuffled(cycle: Long): List<Int> = messages.indices.shuffled(Random(cycle * 7_919 + 17))

    companion object {
        /** Liste fixe du MVP : des messages positifs, sans culpabiliser. */
        val DEFAULT = Greetings(
            listOf(
                "Chaque petite tâche compte.",
                "Un pas après l'autre, c'est comme ça qu'on avance.",
                "Aujourd'hui est une bonne journée pour cocher une gommette.",
                "Vous en faites déjà beaucoup, ça compte.",
                "Un peu chaque jour, et la maison suit.",
                "Commencez par la plus facile, la suite viendra.",
                "Cinq minutes suffisent parfois.",
                "Moins de poussière, plus de fierté ?",
                "Votre futur vous dit merci.",
                "Pas besoin de perfection, juste de régularité.",
                "Une tâche faite, c'est une pensée en moins.",
                "Belle journée à vous !",
                "On s'y met ensemble ?",
                "Le plus dur, c'est de commencer.",
            ),
        )
    }
}

/** Gommette proposée dans le sélecteur (US-07) : [free] = pas utilisée par une autre tâche active. */
data class StickerChoice(val sticker: Sticker, val free: Boolean)

/** Choix de gommette (US-07). */
object StickerPicker {

    /**
     * Les 64 couples, dans l'ordre forme × couleur. [used] : gommettes des tâches actives ;
     * [own] : gommette actuelle de la tâche modifiée, toujours libre pour elle.
     */
    fun choices(used: Collection<Sticker>, own: Sticker? = null): List<StickerChoice> {
        val taken = used.toMutableList().apply { own?.let { remove(it) } }.toSet()
        return StickerShape.entries.flatMap { shape ->
            StickerColor.entries.map { color -> Sticker(shape, color).let { StickerChoice(it, it !in taken) } }
        }
    }

    /**
     * Un couple peut être choisi s'il est libre. Quand les 64 sont pris, tout couple est
     * permis (doublon, avec avertissement, comme l'attribution automatique).
     */
    fun canChoose(sticker: Sticker, used: Collection<Sticker>, own: Sticker? = null): Boolean {
        val choices = choices(used, own)
        return choices.none { it.free } || choices.first { it.sticker == sticker }.free
    }
}

/** Période affichée par le calendrier, pour le bouton + (US-18). */
enum class PeriodKind { WEEK, MONTH }

/**
 * Bouton + pré-rempli (US-18) : « Nouvelle tâche » ou « Nouvelle absence » sur la période
 * affichée ([start] → [end] : la semaine, ou le mois calendaire).
 */
object QuickAdd {

    /**
     * Date proposée : aujourd'hui si la période le contient, sinon son premier jour ; jamais
     * dans le passé (période passée → aujourd'hui).
     */
    fun taskDate(start: LocalDate, end: LocalDate, today: LocalDate): LocalDate =
        if (today in DateSpan(start, end)) today else maxOf(start, today)

    /**
     * Dates proposées pour une absence. Début comme pour une tâche, mais jamais dans le passé
     * (une absence passée est refusée) ; fin = dimanche de la semaine affichée, ou le début
     * seul depuis la vue mois.
     */
    fun absence(start: LocalDate, end: LocalDate, kind: PeriodKind, today: LocalDate): DateSpan {
        val from = taskDate(start, end, today)
        val to = if (kind == PeriodKind.WEEK) maxOf(end, from) else from
        return DateSpan(from, to)
    }
}
