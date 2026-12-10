package com.idoz.taskmanager.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Hachures d'une absence dans le calendrier (US-27) : 4 directions en rotation, dans cet ordre. */
enum class Hatch(val symbol: String) {
    SLASH("/"),
    BACKSLASH("\\"),
    HORIZONTAL("_"),
    VERTICAL("|"),
    ;

    companion object {
        /** Direction de la n-ième absence créée (n ≥ 1) : / puis \ puis _ puis |, et on recommence. */
        fun forIndex(n: Long): Hatch = entries[((n - 1).mod(entries.size.toLong())).toInt()]
    }
}

/** Période d'absence (US-26) : aucune tâche « domicile uniquement » possible ces jours-là. */
data class Absence(val id: Long, val name: String, val start: LocalDate, val end: LocalDate) {
    init {
        require(!end.isBefore(start)) { "fin avant début" }
    }

    operator fun contains(day: LocalDate): Boolean = !day.isBefore(start) && !day.isAfter(end)

    val days: Long get() = ChronoUnit.DAYS.between(start, end) + 1

    val span: DateSpan get() = DateSpan(start, end)

    /** Les hachures suivent l'ordre de création (identifiant). */
    val hatch: Hatch get() = Hatch.forIndex(id)
}

/**
 * Jours bloqués par un ensemble d'absences. Des absences qui se chevauchent ou se touchent
 * forment un seul bloc : « avant » et « après » une absence sautent donc les absences voisines.
 */
class AbsenceCalendar(val absences: List<Absence>) {

    val blocks: List<DateSpan> = absences.sortedBy { it.start }.fold(mutableListOf<DateSpan>()) { acc, a ->
        val last = acc.lastOrNull()
        if (last != null && !a.start.isAfter(last.end.plusDays(1))) {
            acc[acc.lastIndex] = DateSpan(last.start, maxOf(last.end, a.end))
        } else {
            acc += a.span
        }
        acc
    }

    fun isBlocked(day: LocalDate): Boolean = blocks.any { day in it }

    /** Bloc d'absence contenant [day], ou null. */
    fun blockOf(day: LocalDate): DateSpan? = blocks.firstOrNull { day in it }

    /** Absences couvrant [day], dans l'ordre de leur début. */
    fun absencesOn(day: LocalDate): List<Absence> = absences.filter { day in it }.sortedBy { it.start }

    /**
     * Absence qui commence ce jour-là (premier jour d'un bloc), pour la notification du premier
     * jour (US-33) ; null si [day] n'ouvre pas de bloc (absence déjà en cours la veille).
     */
    fun startingOn(day: LocalDate): Absence? {
        val block = blockOf(day) ?: return null
        if (block.start != day) return null
        return absencesOn(day).maxByOrNull { it.end }
    }

    /** Dernier jour du bloc d'absence contenant [day]. */
    fun blockEnd(day: LocalDate): LocalDate? = blockOf(day)?.end

    fun intersects(span: DateSpan): Boolean = blocks.any { !it.end.isBefore(span.start) && !it.start.isAfter(span.end) }

    companion object {
        val EMPTY = AbsenceCalendar(emptyList())
    }
}

object AbsenceRules {
    const val MAX_NAME_LENGTH = 40
    const val DEFAULT_NAME = "Absence"

    /** L'écran Absences liste les absences en cours et celles qui commencent dans ce nombre de jours. */
    const val LISTING_DAYS = 30L

    enum class Error {
        /** Fin avant le début. */
        END_BEFORE_START,

        /** Absence entièrement passée. */
        IN_THE_PAST,

        /** Nom trop long. */
        NAME_TOO_LONG,
    }

    /** Le nom est facultatif : vide, l'absence s'appelle « Absence ». */
    fun normalizeName(raw: String): String = TaskRules.normalizeName(raw).ifEmpty { DEFAULT_NAME }

    fun validate(rawName: String, start: LocalDate, end: LocalDate, today: LocalDate): Error? = when {
        TaskRules.normalizeName(rawName).length > MAX_NAME_LENGTH -> Error.NAME_TOO_LONG
        end.isBefore(start) -> Error.END_BEFORE_START
        end.isBefore(today) -> Error.IN_THE_PAST
        else -> null
    }

    /** Absences affichées (en cours ou commençant dans les 30 jours) et absences plus lointaines. */
    data class Listing(val shown: List<Absence>, val later: List<Absence>)

    /** Jamais les absences passées (US-26). */
    fun listing(absences: List<Absence>, today: LocalDate): Listing {
        val upcoming = absences.filter { !it.end.isBefore(today) }.sortedWith(compareBy({ it.start }, { it.id }))
        val limit = today.plusDays(LISTING_DAYS)
        return Listing(upcoming.filter { !it.start.isAfter(limit) }, upcoming.filter { it.start.isAfter(limit) })
    }
}

/** Choix proposés pour une occurrence en conflit avec une absence (US-30, US-31). */
enum class ConflictOption { BEFORE, AFTER, CANCEL, MISS }

enum class ConflictKind {
    /** Date flexible (ponctuelle, ou récurrente dont l'occurrence suivante est loin) : avant / après. */
    FLEXIBLE_DATE,

    /** Date ferme, récurrente ou non : avant / après / annulée / manquée. */
    FIRM_DATE,

    /** Créneau entièrement couvert, occurrence suivante loin : avant / après. */
    SLOT_COVERED,

    /** Créneau en partie libre, mais son jour fixé tombe dans l'absence : jour libre avant / après. */
    PINNED_DAY,
}

/** Pourquoi une option est grisée. */
enum class Unavailable {
    /** « Avant » tomberait sur un jour passé. */
    PAST,

    /** « Avant » tomberait sur l'occurrence précédente (ou avant elle). */
    PREVIOUS_OCCURRENCE,

    /** « Après » atteindrait l'occurrence suivante. */
    NEXT_OCCURRENCE,

    /** Pas de jour libre de ce côté dans le créneau. */
    NO_FREE_DAY,
}

data class ConflictChoice(
    val option: ConflictOption,
    /** Nouvelle date (avant / après), null pour annulée / manquée. */
    val target: LocalDate? = null,
    val unavailable: Unavailable? = null,
) {
    val available: Boolean get() = unavailable == null
}

/** Ce qu'une absence fait à une occurrence. */
sealed interface AbsenceOutcome {
    /** Pas concernée (faisable hors domicile, hors absence, déjà réglée, passée). */
    data object Untouched : AbsenceOutcome

    /** Annulée automatiquement (gommette grise) : l'occurrence suivante arrive dans les 7 jours. */
    data object Cancelled : AbsenceOutcome

    /** Créneau réduit aux jours libres (US-28). */
    data class Reduced(val start: LocalDate, val end: LocalDate) : AbsenceOutcome

    /** À arbitrer (US-30, US-31) ; [default] est pré-coché et appliqué seul à l'échéance (US-32). */
    data class Conflict(
        val kind: ConflictKind,
        val choices: List<ConflictChoice>,
        val default: ConflictOption,
        /** Bloc d'absence en cause. */
        val block: DateSpan,
        /** Échéance : date de l'occurrence, ou date cible du choix par défaut si elle vient avant. */
        val deadline: LocalDate,
        /** Créneau en partie libre : sa période réduite aux jours libres, appliquée avec le choix. */
        val reduced: DateSpan? = null,
    ) : AbsenceOutcome {
        fun choice(option: ConflictOption): ConflictChoice? = choices.firstOrNull { it.option == option }
    }
}

/** Ce qu'il faut savoir d'une occurrence et de sa tâche pour lui appliquer les absences. */
data class AbsenceInput(
    /** Occurrence dans son état d'origine (avant toute adaptation à une absence). */
    val occurrence: Occurrence,
    val isSlot: Boolean,
    val firm: Boolean,
    val recurring: Boolean,
    /** Faisable hors domicile (US-06) : jamais touchée. */
    val awayOk: Boolean,
    /** Fin de l'occurrence précédente de la tâche, ou null. */
    val previousEnd: LocalDate? = null,
    /** Début de l'occurrence suivante de la tâche, ou null. */
    val nextStart: LocalDate? = null,
)

/**
 * Règles d'absence (US-28 à US-32), fonction pure des absences et de la date du jour.
 *
 * - Faisable hors domicile : jamais touchée.
 * - Créneau en partie couvert : réduit aux jours libres ; jour fixé dans l'absence → conflit.
 * - Règle générale (créneau entièrement couvert, date flexible récurrente) : annulée si
 *   l'occurrence suivante commence au plus 7 jours après la fin de l'absence, sinon conflit
 *   « avant / après », sans suppression possible.
 * - Date flexible ponctuelle : conflit avant / après.
 * - Date ferme (récurrente ou non) : conflit avant / après / annulée / manquée.
 */
object AbsenceEngine {

    /** Fenêtre de la règle générale, comptée depuis la fin de l'absence. */
    const val CANCEL_WINDOW_DAYS = 7L

    fun evaluate(input: AbsenceInput, calendar: AbsenceCalendar, today: LocalDate): AbsenceOutcome {
        val o = input.occurrence
        if (input.awayOk || o.status != OccurrenceStatus.TODO) return AbsenceOutcome.Untouched
        return if (input.isSlot) slot(input, calendar, today) else fixed(input, calendar, today)
    }

    private fun nextSoon(input: AbsenceInput, blockEnd: LocalDate): Boolean =
        input.recurring && input.nextStart != null &&
            ChronoUnit.DAYS.between(blockEnd, input.nextStart) <= CANCEL_WINDOW_DAYS

    private fun before(target: LocalDate, input: AbsenceInput, today: LocalDate) = ConflictChoice(
        ConflictOption.BEFORE,
        target,
        when {
            target.isBefore(today) -> Unavailable.PAST
            input.previousEnd != null && !target.isAfter(input.previousEnd) -> Unavailable.PREVIOUS_OCCURRENCE
            else -> null
        },
    )

    private fun after(target: LocalDate, input: AbsenceInput) = ConflictChoice(
        ConflictOption.AFTER,
        target,
        if (input.nextStart != null && !target.isBefore(input.nextStart)) Unavailable.NEXT_OCCURRENCE else null,
    )

    private fun fixed(input: AbsenceInput, calendar: AbsenceCalendar, today: LocalDate): AbsenceOutcome {
        val o = input.occurrence
        if (o.date.isBefore(today)) return AbsenceOutcome.Untouched
        val block = calendar.blockOf(o.date) ?: return AbsenceOutcome.Untouched
        val soon = nextSoon(input, block.end)
        if (!input.firm && soon) return AbsenceOutcome.Cancelled
        val before = before(block.start.minusDays(1), input, today)
        val after = after(block.end.plusDays(1), input)
        return if (input.firm) {
            val default = when {
                soon -> ConflictOption.CANCEL
                before.available -> ConflictOption.BEFORE
                after.available -> ConflictOption.AFTER
                else -> ConflictOption.CANCEL
            }
            val choices = listOf(before, after, ConflictChoice(ConflictOption.CANCEL), ConflictChoice(ConflictOption.MISS))
            conflict(ConflictKind.FIRM_DATE, choices, default, block, o.date)
        } else {
            val default = if (after.available) ConflictOption.AFTER else ConflictOption.BEFORE
            conflict(ConflictKind.FLEXIBLE_DATE, listOf(before, after), default, block, o.date)
        }
    }

    private fun slot(input: AbsenceInput, calendar: AbsenceCalendar, today: LocalDate): AbsenceOutcome {
        val o = input.occurrence
        if (o.endDate.isBefore(today)) return AbsenceOutcome.Untouched // en retard : règles de retard
        val days = generateSequence(o.date) { it.plusDays(1) }.takeWhile { !it.isAfter(o.endDate) }.toList()
        if (days.none(calendar::isBlocked)) return AbsenceOutcome.Untouched
        val free = days.filter { !calendar.isBlocked(it) && !it.isBefore(today) }
        val open = days.filter { !calendar.isBlocked(it) }

        if (free.isEmpty()) {
            val first = calendar.blockOf(maxOf(o.date, today)) ?: return AbsenceOutcome.Untouched
            val last = calendar.blockOf(o.endDate) ?: first
            val block = DateSpan(first.start, last.end)
            if (nextSoon(input, block.end)) return AbsenceOutcome.Cancelled
            val before = before(block.start.minusDays(1), input, today)
            val after = after(block.end.plusDays(1), input)
            val default = if (after.available) ConflictOption.AFTER else ConflictOption.BEFORE
            return conflict(ConflictKind.SLOT_COVERED, listOf(before, after), default, block, maxOf(o.date, today))
        }

        val reduced = DateSpan(open.first(), open.last())
        val pinned = o.pinnedDate
        if (pinned != null && calendar.isBlocked(pinned) && !pinned.isBefore(today)) {
            val b = free.lastOrNull { it.isBefore(pinned) }
            val a = free.firstOrNull { it.isAfter(pinned) }
            val choices = listOf(
                ConflictChoice(ConflictOption.BEFORE, b, if (b == null) Unavailable.NO_FREE_DAY else null),
                ConflictChoice(ConflictOption.AFTER, a, if (a == null) Unavailable.NO_FREE_DAY else null),
            )
            val default = if (a != null) ConflictOption.AFTER else ConflictOption.BEFORE
            return conflict(ConflictKind.PINNED_DAY, choices, default, calendar.blockOf(pinned)!!, pinned, reduced)
        }
        if (reduced.start == o.date && reduced.end == o.endDate) return AbsenceOutcome.Untouched
        return AbsenceOutcome.Reduced(reduced.start, reduced.end)
    }

    private fun conflict(
        kind: ConflictKind,
        choices: List<ConflictChoice>,
        default: ConflictOption,
        block: DateSpan,
        date: LocalDate,
        reduced: DateSpan? = null,
    ): AbsenceOutcome.Conflict {
        val target = choices.firstOrNull { it.option == default }?.target
        val deadline = if (target != null && target.isBefore(date)) target else date
        return AbsenceOutcome.Conflict(kind, choices, default, block, deadline, reduced)
    }

    /** Vrai si le choix par défaut doit être appliqué aujourd'hui, faute d'arbitrage (US-32). */
    fun isDue(conflict: AbsenceOutcome.Conflict, today: LocalDate): Boolean = !today.isBefore(conflict.deadline)

    /** Adaptation automatique (annulation, créneau réduit) ; null s'il n'y a rien à appliquer seul. */
    fun applyAuto(o: Occurrence, outcome: AbsenceOutcome): Occurrence? = when (outcome) {
        AbsenceOutcome.Cancelled -> o.copy(status = OccurrenceStatus.CANCELLED)
        is AbsenceOutcome.Reduced -> o.copy(date = outcome.start, endDate = outcome.end)
        else -> null
    }

    /** Applique [option] d'un conflit ; null si l'option n'existe pas ou est grisée. */
    fun resolve(o: Occurrence, conflict: AbsenceOutcome.Conflict, option: ConflictOption): Occurrence? {
        val choice = conflict.choice(option)?.takeIf { it.available } ?: return null
        return when (option) {
            ConflictOption.CANCEL -> o.copy(status = OccurrenceStatus.CANCELLED)
            ConflictOption.MISS -> o.copy(status = OccurrenceStatus.MISSED)
            ConflictOption.BEFORE, ConflictOption.AFTER -> {
                val t = choice.target ?: return null
                if (conflict.kind == ConflictKind.PINNED_DAY) {
                    val r = conflict.reduced ?: DateSpan(o.date, o.endDate)
                    o.copy(date = r.start, endDate = r.end, pinnedDate = t)
                } else {
                    o.copy(date = t, endDate = t, pinnedDate = null, shifts = 0)
                }
            }
        }
    }
}
