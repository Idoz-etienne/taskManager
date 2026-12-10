package com.idoz.taskmanager

import android.app.Application
import androidx.annotation.VisibleForTesting
import com.idoz.taskmanager.core.SystemClock
import com.idoz.taskmanager.data.AppDatabase
import com.idoz.taskmanager.data.TaskRepository

/** Injection manuelle : suffisante pour l'app, sans framework de DI. */
class TaskManagerApp : Application() {

    private var current: TaskRepository? = null

    /**
     * Dépôt de l'application, créé au premier accès. Les tests système le remplacent
     * (base en mémoire + horloge fixe) avant de lancer l'activité.
     */
    var repository: TaskRepository
        get() = current ?: TaskRepository(AppDatabase.create(this), SystemClock()).also { current = it }
        @VisibleForTesting set(value) {
            current = value
        }
}
