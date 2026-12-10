package com.idoz.taskmanager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Base versionnée. Règle : jamais de `fallbackToDestructiveMigration` ; chaque évolution
 * de schéma passe par une migration testée (schémas exportés dans app/schemas).
 */
@Database(
    entities = [TaskEntity::class, OccurrenceEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun occurrenceDao(): OccurrenceDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "taskmanager.db").build()
    }
}
