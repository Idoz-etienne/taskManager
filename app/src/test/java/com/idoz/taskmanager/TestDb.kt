package com.idoz.taskmanager

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.idoz.taskmanager.core.FixedClock
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.OccurrenceEvents
import com.idoz.taskmanager.data.TaskRepository
import java.time.LocalDate

/** Mardi 15 décembre 2026 : date de la démo de l'incrément 1. */
val DEMO_DAY: LocalDate = LocalDate.of(2026, 12, 15)

class TestEnv(today: LocalDate = DEMO_DAY, events: OccurrenceEvents = OccurrenceEvents.NONE) {
    val clock = FixedClock(today)
    val db: AppDatabase = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(),
        AppDatabase::class.java,
    ).build()
    val repository = TaskRepository(db, clock, now = { 1_000L }, events = events)

    fun close() = db.close()
}
