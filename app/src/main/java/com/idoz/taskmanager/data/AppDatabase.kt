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
    entities = [TaskEntity::class, OccurrenceEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun occurrenceDao(): OccurrenceDao

    companion object {
        const val NAME = "taskmanager.db"

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()

        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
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
