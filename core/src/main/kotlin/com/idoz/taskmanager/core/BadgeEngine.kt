package com.idoz.taskmanager.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.MonthDay
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/** Tâche vue par le moteur de badges (incrément 11). [createdOn] : jour de création (null si inconnu). */
data class BadgeTask(
    val id: Long,
    val sticker: Sticker,
    val recurrence: Recurrence,
    val slot: Boolean,
    val firm: Boolean,
    val active: Boolean,
    val createdOn: LocalDate?,
) {
    val recurring: Boolean get() = recurrence != Recurrence.None
    val weekly: Boolean get() = recurrence == Recurrence.EveryWeeks(1)
    val monthly: Boolean get() = recurrence == Recurrence.MonthlySameDate || recurrence == Recurrence.MonthlySameWeekday
}

/**
 * Occurrence vue par le moteur. [date] : date (après décalages) ou premier jour du créneau ;
 * [doneAt] : heure de réalisation (heure de l'app) ; [alreadyDone] : faite par « Déjà faite »
 * depuis la notification de décalage ; [ideal] : occurrence à faire supposée faite à sa date
 * (calcul de l'atteignabilité seulement).
 */
data class BadgeOccurrence(
    val taskId: Long,
    val date: LocalDate,
    val status: OccurrenceStatus,
    val endDate: LocalDate = date,
    val pinnedDate: LocalDate? = null,
    val doneAt: LocalDateTime? = null,
    val shifts: Int = 0,
    val alreadyDone: Boolean = false,
    val ideal: Boolean = false,
    /** Rattrapée (incrément 13, RAT-03) : compte au jour du rattrapage, ne boucle aucune journée passée. */
    val caughtUp: Boolean = false,
)

/**
 * Tout ce que le moteur lit : tâches (actives ou non), occurrences, absences, et date de début
 * d'Hokori ([startedOn] : création de la plus ancienne tâche, décision du 17 déc.).
 */
data class BadgeHistory(
    val tasks: List<BadgeTask>,
    val occurrences: List<BadgeOccurrence>,
    val absences: AbsenceCalendar = AbsenceCalendar.EMPTY,
    val startedOn: LocalDate? = tasks.mapNotNull { it.createdOn }.minOrNull(),
)

/** Badge gagné : [year] = année de la série (0 pour l'Héritage), [on] = jour du gain. */
data class EarnedBadge(val code: String, val year: Int, val on: LocalDate)

/** Surprise tirée pour une année : [position] dans la série, [active] faux si remplacée. */
data class DrawnSurprise(val year: Int, val code: String, val position: Int, val active: Boolean = true)

/** Ce qui est déjà stocké : badges gagnés et tirages. */
data class BadgeState(val earned: List<EarnedBadge> = emptyList(), val draws: List<DrawnSurprise> = emptyList()) {
    fun has(code: String, year: Int): Boolean = earned.any { it.code == code && it.year == year }

    /** Surprises actives de [year], dans l'ordre du tirage. */
    fun surprisesOf(year: Int): List<String> =
        draws.filter { it.year == year && it.active }.sortedBy { it.position }.map { it.code }
}

/** Résultat d'une évaluation : à ajouter au stockage (le calcul n'enlève jamais rien). */
data class BadgeUpdate(
    val draws: List<DrawnSurprise> = emptyList(),
    /** Surprises remplacées en silence (désactivées), par année. */
    val retired: List<DrawnSurprise> = emptyList(),
    val earned: List<EarnedBadge> = emptyList(),
) {
    val isEmpty: Boolean get() = draws.isEmpty() && retired.isEmpty() && earned.isEmpty()
}

/**
 * Moteur de badges (incrément 11, BAD-01 / BAD-02), Kotlin pur et déterministe à horloge et
 * hasard injectés. Règles :
 * - Critères cumulatifs et positifs ; absences neutres ; un badge gagné ne se perd jamais.
 * - Séries sur l'année civile. Une tâche compte pour son jour PRÉVU (date fixe : sa date après
 *   décalages, même cochée en avance ; créneau : le jour où elle a été faite), comme les
 *   statistiques ; heure réelle pour R09, R13, R14 ; jour réel pour R02.
 * - Surprises : 12 tirées à la 1re ouverture de l'année parmi les critères atteignables avec
 *   les tâches actives ; remplacement silencieux à partir de septembre.
 */
object BadgeEngine {

    /** Remplacement des surprises devenues impossibles à partir de ce mois (septembre). */
    const val REPLACEMENT_MONTH = 9

    /** Années d'usage des badges Héritage « anniversaire ». */
    private val YEARS = mapOf("H02" to 1, "H04" to 2, "H07" to 5)

    /**
     * Badges dont on ne connaît pas l'instant où le critère a été rempli (jour d'un créneau
     * choisi : l'heure du choix n'est pas stockée) : gagnés le jour du calcul.
     */
    private val UNDATED = setOf("R04")

    // ------------------------------------------------------------------ Réalisations

    /** Une occurrence faite : [plannedDay] (jour qui compte), [doneDay] (jour réel), heure réelle. */
    private class Rec(val occ: BadgeOccurrence, val task: BadgeTask?, val plannedDay: LocalDate, val doneDay: LocalDate) {
        val time: LocalTime? get() = occ.doneAt?.toLocalTime()
        val ideal: Boolean get() = occ.ideal
    }

    private class Ctx(val h: BadgeHistory, val asOf: LocalDate) {
        val tasks = h.tasks.associateBy { it.id }

        /** Toutes les réalisations connues au jour [asOf] (jour réel ≤ asOf ; les idéales toujours). */
        val all: List<Rec> = h.occurrences.filter { it.status == OccurrenceStatus.DONE }.mapNotNull { o ->
            val task = tasks[o.taskId]
            val doneDay = o.doneAt?.let(AppDay::of) ?: (o.pinnedDate ?: o.date)
            val slot = task?.slot ?: (o.endDate != o.date)
            val planned = if (slot || o.caughtUp) doneDay else o.date
            if (!o.ideal && doneDay.isAfter(asOf)) null else Rec(o, task, planned, doneDay)
        }.sortedWith(compareBy({ it.doneDay }, { it.occ.doneAt }))

        private val byYear = HashMap<Int, List<Rec>>()

        /** Réalisations qui comptent pour la série [y] (calculées une fois par contexte). */
        fun year(y: Int): List<Rec> = byYear.getOrPut(y) { all.filter { it.plannedDay.year == y } }

        /** Derniers jours des occurrences manquées (un « oubli ») connus au jour [asOf], triés. */
        val missedEnds: List<LocalDate> by lazy {
            h.occurrences.filter { it.status == OccurrenceStatus.MISSED && it.endDate.isBefore(asOf) }.map { it.endDate }.sorted()
        }

        /** Vrai si un oubli s'est terminé 1 ou 2 jours avant [day] (R01, recherche dichotomique). */
        fun afterMissed(day: LocalDate): Boolean {
            val i = missedEnds.binarySearch(day.minusDays(2)).let { if (it < 0) -it - 1 else it }
            return i < missedEnds.size && missedEnds[i].isBefore(day)
        }
    }

    /** Valeur atteinte par le critère [code] pour la série [year] (ignorée pour l'Héritage) au jour [asOf]. */
    fun score(code: String, year: Int, h: BadgeHistory, asOf: LocalDate): Int = score(code, year, Ctx(h, asOf))

    private fun score(code: String, year: Int, c: Ctx): Int {
        val rs by lazy { c.year(year) }
        return when (code) {
            "S01", "S02", "S03", "S04", "S05", "S06", "S07" -> rs.size
            "S08", "S09" -> daysAllDone(c, year)
            "S10" -> rs.filter { it.task?.recurring == true }.map { it.occ.taskId }.distinct().size
            "S11", "R29" -> returns(c, year)
            "S12" -> rs.map { season(it.plannedDay) }.distinct().size
            "R01" -> rs.count { r -> r.ideal || c.afterMissed(r.doneDay) }
            "R02" -> rs.count { it.task?.slot == true && (it.ideal || it.doneDay == it.occ.endDate) }
            "R03" -> rs.count { it.ideal || it.doneDay.isBefore(it.occ.date) }
            "R04" -> c.h.occurrences.count {
                c.tasks[it.taskId]?.slot == true && it.status != OccurrenceStatus.CANCELLED &&
                    (it.pinnedDate?.year == year || (it.ideal && it.date.year == year))
            }
            // « Déjà faite » de la notification, ou coche depuis un jour passé du calendrier (décision
            // du 22 déc.) : toute tâche peut le faire, R05 n'est plus exclu du tirage.
            "R05" -> rs.count { it.occ.alreadyDone || it.ideal }
            "R06" -> rs.groupingBy { it.plannedDay }.eachCount().values.maxOrNull() ?: 0
            "R07" -> weeksAllDone(c, year)
            "R08" -> rs.filter { it.task?.weekly == true }.groupingBy { it.occ.taskId }.eachCount().values.maxOrNull() ?: 0
            "R09" -> rs.count { r -> r.ideal || r.time?.let { it >= AppDay.START && it < NINE } == true }
            "R10" -> rs.mapNotNull { it.task?.sticker?.shape }.distinct().size
            "R11" -> rs.filter { it.plannedDay.dayOfMonth == 1 }.map { it.plannedDay.monthValue }.distinct().size
            "R12" -> rs.count { it.plannedDay.dayOfWeek == DayOfWeek.SATURDAY || it.plannedDay.dayOfWeek == DayOfWeek.SUNDAY }
            "R13" -> rs.count { r -> r.ideal || r.time?.let { it >= TWENTY || it < AppDay.START } == true }
            "R14" -> rs.count { r -> r.ideal || r.time?.let { it >= NOON && it < TWO_PM } == true }
            "R15" -> rs.filter { it.plannedDay.dayOfWeek == DayOfWeek.MONDAY }.map { it.plannedDay }.distinct().size
            "R16" -> rs.count { MonthDay.from(it.plannedDay) in SPRING_START..SPRING_END }
            "R17" -> rs.count { it.plannedDay.monthValue == 7 || it.plannedDay.monthValue == 8 }
            "R18" -> rs.count { it.plannedDay.monthValue == 12 && it.plannedDay.dayOfMonth >= 20 }
            "R19" -> rs.groupingBy { it.plannedDay.monthValue }.eachCount().values.maxOrNull() ?: 0
            "R20" -> rs.groupingBy { Planner.weekStart(it.plannedDay) }.eachCount().values.maxOrNull() ?: 0
            "R21" -> rs.groupingBy { it.plannedDay.monthValue }.eachCount().values.count { it >= 10 }
            "R22" -> rs.count { it.task?.firm == true && (it.ideal || it.doneDay == it.occ.date) }
            "R23" -> rs.count { it.task.flexible && (it.ideal || it.occ.shifts > 0) }
            "R24" -> rs.groupBy { Planner.weekStart(it.plannedDay) }.values
                .maxOfOrNull { week -> week.mapNotNull { it.task?.sticker?.color }.distinct().size } ?: 0
            "R25" -> rs.groupBy { it.plannedDay }.values.count { day -> day.map { it.occ.taskId }.distinct().size >= 2 }
            "R26" -> monthsAllMonthlyDone(c, year)
            "R27" -> oldestTask(c.h)?.let { oldest -> rs.count { it.occ.taskId == oldest.id } } ?: 0
            "R28" -> rs.filter { it.task?.createdOn?.year == year }.groupingBy { it.occ.taskId }.eachCount().values.maxOrNull() ?: 0
            "R30" -> anniversary(c.h, year)?.let { day -> if (rs.any { !it.doneDay.isBefore(day) }) 1 else 0 } ?: 0
            // Rattrapées (point du 22 déc.) : comptent au jour du rattrapage, comme partout.
            "R31" -> rs.count { it.occ.caughtUp }
            "H01", "H03", "H05", "H06", "H08" -> c.all.count { !it.ideal }
            "H02", "H04", "H07" -> c.h.startedOn?.let { ChronoUnit.YEARS.between(it, c.asOf).toInt().coerceAtLeast(0) } ?: 0
            else -> 0
        }
    }

    private val BadgeTask?.flexible: Boolean get() = this != null && !slot && !firm

    private val NINE = LocalTime.of(9, 0)
    private val NOON = LocalTime.NOON
    private val TWO_PM = LocalTime.of(14, 0)
    private val TWENTY = LocalTime.of(20, 0)
    private val SPRING_START = MonthDay.of(3, 20)
    private val SPRING_END = MonthDay.of(6, 20)

    /**
     * Saison astronomique (S12, décision du 22 déc.) : printemps à partir du 20 mars, été du
     * 21 juin, automne du 22 septembre, hiver du 21 décembre (et jusqu'au 19 mars).
     */
    internal fun season(day: LocalDate): Int {
        val md = MonthDay.from(day)
        return when {
            md < SPRING_START -> 0
            md < SUMMER_START -> 1
            md < AUTUMN_START -> 2
            md < WINTER_START -> 3
            else -> 0
        }
    }

    private val SUMMER_START = MonthDay.of(6, 21)
    private val AUTUMN_START = MonthDay.of(9, 22)
    private val WINTER_START = MonthDay.of(12, 21)

    /** Occurrences qui comptent pour les « tout est fait » : ni annulées. */
    private fun counted(c: Ctx) = c.h.occurrences.filter { it.status != OccurrenceStatus.CANCELLED }

    /** Faite au jour [Ctx.asOf] (une idéale l'est toujours). */
    private fun isDone(o: BadgeOccurrence, c: Ctx): Boolean =
        o.status == OccurrenceStatus.DONE && !o.caughtUp && (o.ideal || (o.doneAt?.let(AppDay::of) ?: o.date) <= c.asOf)

    /**
     * Journées « tout est fait » (S08, S09, lot 2) : au moins une tâche prévue ce jour-là (date
     * fixe, ou jour fixé d'un créneau), toutes faites ; créneaux non fixés ignorés. Seulement
     * les jours déjà commencés (sauf calcul d'atteignabilité).
     */
    private fun daysAllDone(c: Ctx, year: Int): Int {
        val byDay = counted(c).mapNotNull { o ->
            val task = c.tasks[o.taskId] ?: return@mapNotNull null
            val day = if (task.slot) o.pinnedDate else o.date
            day?.let { it to o }
        }.groupBy({ it.first }, { it.second })
        return byDay.count { (day, list) ->
            day.year == year && !day.isAfter(c.asOf) && list.all { isDone(it, c) }
        }
    }

    /**
     * Semaines pleines (R07, lot 2) : du lundi au dimanche, au moins une occurrence prévue, toutes
     * faites, y compris les créneaux qui finissent dans la semaine. Une semaine appartient à
     * l'année de son jeudi.
     */
    private fun weeksAllDone(c: Ctx, year: Int): Int {
        val byWeek = counted(c).mapNotNull { o ->
            val task = c.tasks[o.taskId] ?: return@mapNotNull null
            Planner.weekStart(if (task.slot) o.endDate else o.date) to o
        }.groupBy({ it.first }, { it.second })
        return byWeek.count { (monday, list) ->
            monday.plusDays(3).year == year && !monday.isAfter(c.asOf) && list.all { isDone(it, c) }
        }
    }

    /** Mois où toutes les tâches mensuelles (occurrences du mois) sont faites (R26). */
    private fun monthsAllMonthlyDone(c: Ctx, year: Int): Int {
        val byMonth = counted(c).filter { c.tasks[it.taskId]?.monthly == true && it.date.year == year }
            .groupBy { it.date.monthValue }
        return byMonth.count { (month, list) ->
            !LocalDate.of(year, month, 1).isAfter(c.asOf) && list.all { isDone(it, c) }
        }
    }

    /**
     * Retours d'absence (S11, R29) : pour chaque bloc d'absence terminé, la 1re tâche faite après
     * sa fin (et avant le bloc suivant) ; on compte ceux dont la tâche compte pour [year].
     */
    private fun returns(c: Ctx, year: Int): Int {
        val blocks = c.h.absences.blocks
        return blocks.withIndex().count { (i, block) ->
            val next = blocks.getOrNull(i + 1)?.start
            val first = c.all.firstOrNull { it.doneDay.isAfter(block.end) && (next == null || it.doneDay.isBefore(next)) }
            first != null && first.plannedDay.year == year
        }
    }

    /** Au moins une tâche déjà rattrapée, toutes années confondues (R31). */
    private fun caughtUpOnce(h: BadgeHistory): Boolean =
        h.occurrences.any { it.status == OccurrenceStatus.DONE && it.caughtUp }

    /** Plus ancienne tâche active (R27). */
    private fun oldestTask(h: BadgeHistory): BadgeTask? =
        h.tasks.filter { it.active }.minWithOrNull(compareBy<BadgeTask>({ it.createdOn ?: LocalDate.MAX }, { it.id }))

    /** Jour anniversaire des débuts d'Hokori dans l'année [year], s'il y en a un (R30). */
    fun anniversary(h: BadgeHistory, year: Int): LocalDate? {
        val start = h.startedOn ?: return null
        if (start.year >= year) return null
        return start.withYear(year) // le 29 février devient le 28
    }

    fun isEarned(code: String, year: Int, h: BadgeHistory, asOf: LocalDate): Boolean = isEarned(code, year, Ctx(h, asOf))

    private fun isEarned(code: String, year: Int, c: Ctx): Boolean = score(code, year, c) >= BadgeCatalog[code].target

    /**
     * Jour du gain d'un badge rempli au jour [today] : le premier jour où son critère est
     * rempli (recherche dichotomique), pour dater justement les badges calculés après coup
     * (mise à jour, import). Jamais avant le 1er janvier de la série.
     */
    fun earnedOn(code: String, year: Int, h: BadgeHistory, today: LocalDate): LocalDate {
        if (code in UNDATED) return today
        val target = BadgeCatalog[code].target
        val start = h.startedOn ?: h.occurrences.minOfOrNull { it.date } ?: today
        var lo = if (BadgeCatalog[code].family == BadgeFamily.HERITAGE) minOf(start, today) else LocalDate.of(year, 1, 1)
        if (lo.isAfter(today)) return today
        var hi = today
        val ctx = { d: LocalDate -> score(code, year, Ctx(h, d)) >= target }
        if (ctx(lo)) return lo
        while (lo.isBefore(hi)) {
            val mid = lo.plusDays(ChronoUnit.DAYS.between(lo, hi) / 2)
            if (ctx(mid)) hi = mid else lo = mid.plusDays(1)
        }
        return hi
    }

    // ---------------------------------------------------------------- Atteignabilité

    /**
     * Historique « idéal » : toute occurrence à faire est supposée faite à sa date (créneau : jour
     * fixé ou premier jour), au plus tôt aujourd'hui. Sert à savoir si un critère peut encore
     * être rempli avec les tâches actives d'ici le 31 décembre.
     */
    fun idealized(h: BadgeHistory, today: LocalDate): BadgeHistory {
        val active = h.tasks.filter { it.active }.map { it.id }.toSet()
        return h.copy(
            occurrences = h.occurrences.map { o ->
                if (o.status != OccurrenceStatus.TODO || o.taskId !in active) return@map o
                val slot = o.endDate != o.date
                o.copy(status = OccurrenceStatus.DONE, ideal = true, date = if (slot) o.date else maxOf(today, o.date))
            },
        )
    }

    /** Jours restants jusqu'au 31 décembre, aujourd'hui compris. */
    private fun daysLeft(year: Int, today: LocalDate): Long =
        (ChronoUnit.DAYS.between(today, LocalDate.of(year, 12, 31)) + 1).coerceAtLeast(0)

    /**
     * Le critère de la surprise [code] peut encore être rempli pour [year] : ce qui est fait +
     * tout ce qui reste prévu d'ici le 31 décembre (tâches actives) couvre le seuil.
     */
    fun reachable(code: String, year: Int, h: BadgeHistory, today: LocalDate): Boolean =
        reachable(code, year, h, today, Ctx(idealized(h, today), LocalDate.of(year, 12, 31)))

    /** [ideal] : contexte de l'historique idéalisé au 31 décembre, partagé entre les badges. */
    private fun reachable(code: String, year: Int, h: BadgeHistory, today: LocalDate, ideal: Ctx): Boolean {
        val score = score(code, year, ideal)
        val target = BadgeCatalog[code].target
        return when (code) {
            // Une tâche peut encore être créée : 5 semaines suffisent pour 5 réalisations hebdomadaires.
            "R28" -> score >= target || daysLeft(year, today) >= 35
            // Tiré seulement si des absences ont déjà été déclarées ; d'autres peuvent l'être.
            "R29" -> h.absences.absences.isNotEmpty() && score + daysLeft(year, today) / 30 >= target
            // Un rattrapage ne se prévoit pas : comme R29, environ un par mois restant.
            "R31" -> score >= target || (caughtUpOnce(h) && score + daysLeft(year, today) / 30 >= target)
            else -> score >= target
        }
    }

    /**
     * Année « théorique » de [year] : les 12 prochains mois des tâches actives (occurrences à
     * faire matérialisées jusqu'à l'horizon d'un an), supposés faits et ramenés au début de
     * [year] par semaines entières (jours de la semaine gardés). Sert au tirage : une surprise
     * est tirée si les tâches actives permettent de la gagner sur une année complète, quel que
     * soit le temps qui reste (décision du 17 déc. : série 2026 normale, tirage compris).
     */
    fun fullYear(year: Int, h: BadgeHistory, today: LocalDate): BadgeHistory {
        val active = h.tasks.filter { it.active }.map { it.id }.toSet()
        val weeks = ChronoUnit.WEEKS.between(LocalDate.of(year, 1, 1), today).coerceAtLeast(0)
        val until = today.plusDays(364)
        return h.copy(
            occurrences = h.occurrences
                .filter { it.status == OccurrenceStatus.TODO && it.taskId in active && it.endDate >= today && it.date <= until }
                .map { o ->
                    o.copy(
                        date = o.date.minusWeeks(weeks),
                        endDate = o.endDate.minusWeeks(weeks),
                        pinnedDate = o.pinnedDate?.minusWeeks(weeks),
                        status = OccurrenceStatus.DONE,
                        ideal = true,
                        doneAt = null,
                    )
                },
        )
    }

    /** La surprise [code] peut être tirée pour [year] : gagnable sur une année complète avec les tâches actives. */
    fun drawable(code: String, year: Int, h: BadgeHistory, today: LocalDate): Boolean =
        drawable(code, year, h, lazy { Ctx(fullYear(year, h, today), LocalDate.of(year, 12, 31)) })

    /** [full] : contexte de l'année « théorique », partagé entre les surprises du tirage. */
    private fun drawable(code: String, year: Int, h: BadgeHistory, full: Lazy<Ctx>): Boolean {
        val target = BadgeCatalog[code].target
        return when (code) {
            // Une tâche peut toujours être créée dans l'année.
            "R28" -> true
            // Tiré seulement si des absences ont déjà été déclarées.
            "R29" -> h.absences.absences.isNotEmpty()
            // Tiré seulement si au moins une tâche a déjà été rattrapée (sinon, rien ne dit qu'il se gagne).
            "R31" -> caughtUpOnce(h)
            else -> score(code, year, full.value) >= target
        }
    }

    /**
     * Tirage des surprises de [year] (BAD-02) : au plus 12, sans doublon, parmi les critères
     * gagnables sur une année complète avec les tâches actives ; moins s'il n'y en a pas assez.
     * Une surprise tirée tard dans l'année peut être impossible : la règle de remplacement de
     * septembre s'applique ensuite (seulement par une surprise encore atteignable).
     */
    fun draw(year: Int, h: BadgeHistory, today: LocalDate, random: Random): List<DrawnSurprise> {
        val full = lazy { Ctx(fullYear(year, h, today), LocalDate.of(year, 12, 31)) }
        return BadgeCatalog.surprises.filter { drawable(it.code, year, h, full) }
            .shuffled(random)
            .take(BadgeCatalog.SURPRISES_PER_YEAR)
            .mapIndexed { i, def -> DrawnSurprise(year, def.code, i) }
    }

    /**
     * Remplacements silencieux (à partir de la 1re ouverture de septembre) : chaque surprise de
     * [year] pas encore gagnée et devenue impossible d'ici le 31 décembre est remplacée par un
     * critère de la réserve encore atteignable (jamais tiré cette année) ; sinon elle reste.
     */
    fun replacements(year: Int, state: BadgeState, h: BadgeHistory, today: LocalDate, random: Random): List<Pair<DrawnSurprise, DrawnSurprise>> {
        if (today.year != year || today.monthValue < REPLACEMENT_MONTH) return emptyList()
        val drawnThisYear = state.draws.filter { it.year == year }.map { it.code }.toMutableSet()
        val result = mutableListOf<Pair<DrawnSurprise, DrawnSurprise>>()
        // Contextes partagés entre les surprises : l'historique n'est trié qu'une fois (test de charge T3).
        val now by lazy { Ctx(h, today) }
        val ideal by lazy { Ctx(idealized(h, today), LocalDate.of(year, 12, 31)) }
        val reachableCodes = HashMap<String, Boolean>()
        fun canReach(code: String) = reachableCodes.getOrPut(code) { reachable(code, year, h, today, ideal) }
        state.draws.filter { it.year == year && it.active }.sortedBy { it.position }.forEach { d ->
            if (state.has(d.code, year) || isEarned(d.code, year, now) || canReach(d.code)) return@forEach
            val pick = BadgeCatalog.surprises.map { it.code }
                .filter { it !in drawnThisYear && canReach(it) }
                .shuffled(random).firstOrNull() ?: return@forEach
            drawnThisYear += pick
            result += d.copy(active = false) to DrawnSurprise(year, pick, d.position)
        }
        return result
    }

    // ------------------------------------------------------------------- Évaluation

    /**
     * Évaluation complète au jour [today] : tirage de l'année s'il manque, remplacements, puis
     * nouveaux badges gagnés (année en cours et précédente, Héritage). Ne retire jamais rien.
     */
    fun evaluate(state: BadgeState, h: BadgeHistory, today: LocalDate, random: Random): BadgeUpdate {
        val year = today.year
        val draws = mutableListOf<DrawnSurprise>()
        val retired = mutableListOf<DrawnSurprise>()
        var current = state
        if (state.draws.none { it.year == year }) {
            draws += draw(year, h, today, random)
            current = current.copy(draws = current.draws + draws)
        }
        replacements(year, current, h, today, random).forEach { (old, new) ->
            retired += old
            draws += new
            current = current.copy(draws = current.draws.map { if (it == old) old.copy(active = false) else it } + new)
        }
        val firstYear = h.startedOn?.year ?: year
        val earned = mutableListOf<EarnedBadge>()
        // Un seul contexte pour tous les badges : l'historique n'est trié qu'une fois (test de charge T3).
        val ctx = Ctx(h, today)
        for (y in listOf(year - 1, year).filter { it >= firstYear }) {
            val codes = BadgeCatalog.yearly.map { it.code } + current.surprisesOf(y)
            codes.filter { !current.has(it, y) && isEarned(it, y, ctx) }
                .forEach { earned += EarnedBadge(it, y, earnedOn(it, y, h, today)) }
        }
        BadgeCatalog.heritage.filter { !current.has(it.code, 0) && isEarned(it.code, 0, ctx) }
            .forEach { earned += EarnedBadge(it.code, 0, earnedOn(it.code, 0, h, today)) }
        return BadgeUpdate(draws, retired, earned)
    }
}
