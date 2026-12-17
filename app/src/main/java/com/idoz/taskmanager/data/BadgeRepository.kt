package com.idoz.taskmanager.data

import androidx.room.withTransaction
import com.idoz.taskmanager.core.AbsenceCalendar
import com.idoz.taskmanager.core.AppDay
import com.idoz.taskmanager.core.BadgeCatalog
import com.idoz.taskmanager.core.BadgeEngine
import com.idoz.taskmanager.core.BadgeGallery
import com.idoz.taskmanager.core.BadgeHistory
import com.idoz.taskmanager.core.BadgeOccurrence
import com.idoz.taskmanager.core.BadgeState
import com.idoz.taskmanager.core.BadgeTask
import com.idoz.taskmanager.core.Clock
import com.idoz.taskmanager.core.DrawnSurprise
import com.idoz.taskmanager.core.EarnedBadge
import com.idoz.taskmanager.core.OccurrenceStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.random.Random

/**
 * Badges (incrément 11) : calcul, stockage, galerie et popin. Le calcul relit tout l'historique
 * et n'ajoute que ce qui manque (jamais de retrait). Appelé après chaque coche, choix d'un jour,
 * import, et à chaque ouverture / changement de jour (anniversaires).
 */
class BadgeRepository(
    private val db: AppDatabase,
    private val clock: Clock,
    private val random: Random = Random.Default,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) {
    private val dao = db.badgeDao()
    private val mutex = Mutex()

    private fun Long.toAppDay(): LocalDate? =
        if (this <= 0) null else AppDay.of(LocalDateTime.ofInstant(Instant.ofEpochMilli(this), zone()))

    /** Historique vu par le moteur : toutes les tâches (actives ou non), occurrences, absences. */
    suspend fun history(): BadgeHistory {
        val tasks = db.taskDao().all().map { t ->
            BadgeTask(
                id = t.id,
                sticker = t.sticker(),
                recurrence = t.schedule().recurrence,
                slot = t.scheduleType == TYPE_SLOT,
                firm = t.firm,
                active = t.active,
                createdOn = t.createdAt.toAppDay(),
            )
        }
        val occurrences = db.occurrenceDao().all().map { o ->
            BadgeOccurrence(
                taskId = o.taskId,
                date = o.date.toDate(),
                status = OccurrenceStatus.valueOf(o.status),
                endDate = (o.endDate ?: o.date).toDate(),
                pinnedDate = o.pinnedDate?.toDate(),
                doneAt = o.doneAt?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), zone()) },
                shifts = o.shifts,
                alreadyDone = o.alreadyDone,
                caughtUp = o.caughtUp,
            )
        }
        val absences = AbsenceCalendar(db.absenceDao().all().map { it.toAbsence() })
        return BadgeHistory(tasks, occurrences, absences)
    }

    suspend fun state(): BadgeState = BadgeState(dao.all().map { it.toEarned() }, dao.draws().map { it.toDrawn() })

    /**
     * Calcule les badges au jour courant : tirage de l'année s'il manque, remplacements à partir
     * de septembre, nouveaux badges (non vus : popin). Renvoie les badges nouvellement gagnés.
     */
    suspend fun evaluate(): List<EarnedBadge> = mutex.withLock {
        db.withTransaction {
            val update = BadgeEngine.evaluate(state(), history(), clock.today(), random)
            if (update.isEmpty) return@withTransaction emptyList()
            dao.upsertDraws((update.retired + update.draws).map { it.toEntity() })
            dao.insertAll(update.earned.map { BadgeEntity(it.code, it.year, it.on.toEpochDay(), seen = false) })
            update.earned
        }
    }

    /** Badges gagnés pas encore montrés (popin), dans l'ordre : socle, surprises, Héritage. */
    fun observeUnseen(): Flow<List<EarnedBadge>> = dao.observeAll().map { list ->
        list.filter { !it.seen }.map { it.toEarned() }
            .sortedWith(compareBy({ BadgeCatalog.all.indexOf(BadgeCatalog[it.code]) }, { it.year }))
    }

    /** La popin a été fermée : ses badges sont vus (ceux gagnés pendant qu'elle était ouverte restent à montrer). */
    suspend fun markSeen(badges: List<EarnedBadge>) = db.withTransaction {
        badges.forEach { dao.markSeen(it.code, it.year) }
    }

    /** Tous les badges sont vus (outils de test). */
    suspend fun markAllSeen() = dao.markAllSeen()

    /** Nombre de badges gagnés, toutes années et Héritage (palier d'éclat, incrément 12). */
    fun observeCount(): Flow<Int> = dao.observeAll().map { it.size }

    /** Galerie (BAD-04), tenue à jour. */
    fun observeGallery(): Flow<BadgeGallery> =
        combine(dao.observeAll(), dao.observeDraws()) { earned, draws ->
            BadgeGallery.of(BadgeState(earned.map { it.toEarned() }, draws.map { it.toDrawn() }), clock.today())
        }

    suspend fun gallery(): BadgeGallery = BadgeGallery.of(state(), clock.today())

    // ------------------------------------------------------ Sauvegarde (BAD-03)

    suspend fun earnedEntities(): List<BadgeEntity> = dao.all()

    suspend fun drawEntities(): List<BadgeDrawEntity> = dao.draws()

    /** Import : remplace badges et tirages (appelé dans la transaction de l'import). */
    internal suspend fun replaceAll(earned: List<BadgeEntity>, draws: List<BadgeDrawEntity>) {
        dao.clear()
        dao.clearDraws()
        dao.insertAll(earned.map { it.copy(seen = true) })
        dao.upsertDraws(draws)
    }

    // ------------------------------------------------- Outils de test (BAD-08)

    /** Débloque tous les badges de la série en cours (socle + surprises tirées) et l'Héritage. */
    suspend fun unlockAll() = mutex.withLock {
        val today = clock.today()
        db.withTransaction {
            if (dao.draws().none { it.year == today.year }) {
                val drawn = BadgeEngine.draw(today.year, history(), today, random)
                dao.upsertDraws(drawn.map { it.toEntity() })
            }
            val surprises = BadgeState(draws = dao.draws().map { it.toDrawn() }).surprisesOf(today.year)
            val codes = BadgeCatalog.yearly.map { it.code to today.year } + surprises.map { it to today.year } +
                BadgeCatalog.heritage.map { it.code to 0 }
            dao.insertAll(codes.map { (code, year) -> BadgeEntity(code, year, today.toEpochDay(), seen = false) })
        }
    }

    /** Efface badges et tirages (le prochain calcul refait le tirage et recalcule depuis l'historique). */
    suspend fun clearAll() = mutex.withLock {
        db.withTransaction {
            dao.clear()
            dao.clearDraws()
        }
    }

    /** Refait le tirage de l'année en cours (les badges déjà gagnés restent). */
    suspend fun redraw() {
        mutex.withLock { dao.clearDraws(clock.today().year) }
        evaluate()
    }
}

private fun BadgeEntity.toEarned() = EarnedBadge(code, year, earnedOn.toDate())

private fun BadgeDrawEntity.toDrawn() = DrawnSurprise(year, code, position, active)

private fun DrawnSurprise.toEntity() = BadgeDrawEntity(year, code, position, active)
