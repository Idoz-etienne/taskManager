package com.idoz.taskmanager

import android.app.Application
import com.idoz.taskmanager.core.SystemClock
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository

/** Injection manuelle : suffisante pour une app mono-écran, sans framework de DI. */
class TaskManagerApp : Application() {
    val repository: TaskRepository by lazy {
        TaskRepository(AppDatabase.create(this), SystemClock())
    }
}
