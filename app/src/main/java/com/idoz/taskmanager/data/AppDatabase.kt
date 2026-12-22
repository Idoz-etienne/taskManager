package com.idoz.taskmanager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Base versionnée. Règle : jamais de `fallbackToDestructiveMigration` ; chaque évolution
 * de schéma passe par une migration testée (schémas exportés dans app/schemas).
 */
@Database(
    entities = [
        TaskEntity::class, OccurrenceEntity::class, AbsenceEntity::class, CategoryEntity::class,
        BadgeEntity::class, BadgeDrawEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun occurrenceDao(): OccurrenceDao
    abstract fun absenceDao(): AbsenceDao
    abstract fun categoryDao(): CategoryDao
    abstract fun badgeDao(): BadgeDao

    companion object {
        const val NAME = "taskmanager.db"

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()

        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
    }
}

/** v1 → v2 (incrément 2) : récurrence, créneaux et jour fixé. Les tâches existantes restent ponctuelles. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE task ADD COLUMN end_date INTEGER")
        db.execSQL("ALTER TABLE task ADD COLUMN recurrence TEXT NOT NULL DEFAULT 'NONE'")
        db.execSQL("ALTER TABLE task ADD COLUMN interval_weeks INTEGER NOT NULL DEFAULT 1")
        db.execSQL("UPDATE task SET schedule_type = 'FIXED' WHERE schedule_type = 'ONE_OFF'")
        db.execSQL("ALTER TABLE occurrence ADD COLUMN end_date INTEGER")
        db.execSQL("ALTER TABLE occurrence ADD COLUMN pinned_date INTEGER")
    }
}

/**
 * v2 → v3 (incrément 3) : date ferme / flexible et décalages. Les tâches existantes deviennent
 * des dates flexibles (valeur par défaut de US-05), aucune occurrence n'est décalée.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE task ADD COLUMN firm INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE occurrence ADD COLUMN shifts INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * v3 → v4 (incrément 5) : absences. Les tâches existantes deviennent « domicile uniquement »
 * (valeur par défaut de US-06) ; aucune occurrence n'est adaptée tant qu'aucune absence n'existe.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE task ADD COLUMN away_ok INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE occurrence ADD COLUMN away_action TEXT")
        db.execSQL("ALTER TABLE occurrence ADD COLUMN conflict_since INTEGER")
        db.execSQL("ALTER TABLE occurrence ADD COLUMN origin_date INTEGER")
        db.execSQL("ALTER TABLE occurrence ADD COLUMN origin_end INTEGER")
        db.execSQL("ALTER TABLE occurrence ADD COLUMN origin_pinned INTEGER")
        db.execSQL("ALTER TABLE occurrence ADD COLUMN origin_shifts INTEGER")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `absence` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `start_date` INTEGER NOT NULL, `end_date` INTEGER NOT NULL, " +
                "`created_at` INTEGER NOT NULL)",
        )
    }
}

/**
 * v4 → v5 (incrément 8) : catégories. Les tâches existantes sont « Sans catégorie » et gardent
 * leur gommette.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE task ADD COLUMN category_id INTEGER")
        db.execSQL("ALTER TABLE task ADD COLUMN shape_custom INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `category` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `shape` TEXT NOT NULL, `created_at` INTEGER NOT NULL)",
        )
    }
}

/**
 * v7 → v8 (F5) : saison (mois actifs) et pause (jour de reprise) d'une tâche. Les tâches
 * existantes restent actives toute l'année, sans pause.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE task ADD COLUMN season_months INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE task ADD COLUMN resume_on INTEGER")
    }
}

/**
 * v6 → v7 (incrément 13, RAT-01 à RAT-04) : jour où une occurrence est devenue manquée et marque
 * « rattrapée ». Les manquées existantes n'ont pas de jour : il est déduit (lendemain de leur fin).
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE occurrence ADD COLUMN missed_on INTEGER")
        db.execSQL("ALTER TABLE occurrence ADD COLUMN caught_up INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * v5 → v6 (incrément 11) : badges gagnés, tirages des surprises, et marque « Déjà faite » des
 * occurrences (aucune occurrence existante n'est marquée). Les badges déjà mérités sont calculés
 * à la 1re ouverture.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE occurrence ADD COLUMN already_done INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `badge` (`code` TEXT NOT NULL, `year` INTEGER NOT NULL, " +
                "`earned_on` INTEGER NOT NULL, `seen` INTEGER NOT NULL, PRIMARY KEY(`code`, `year`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `badge_draw` (`year` INTEGER NOT NULL, `code` TEXT NOT NULL, " +
                "`position` INTEGER NOT NULL, `active` INTEGER NOT NULL, PRIMARY KEY(`year`, `code`))",
        )
    }
}
