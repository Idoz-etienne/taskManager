package com.idoz.taskmanager.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.Task
import com.idoz.taskmanager.core.isRecurring
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.text.Normalizer

/** Filtres de « Mes tâches » (US-08). Un même tâche peut relever de plusieurs filtres. */
enum class TaskFilter(val label: String) {
    ALL("Toutes"),
    SLOTS("Créneaux"),
    FIXED("Dates fixes"),
    ONE_OFF("Ponctuelles"),
    ;

    fun accepts(task: Task): Boolean = when (this) {
        ALL -> true
        SLOTS -> task.schedule is Schedule.Slot
        FIXED -> task.schedule is Schedule.Fixed
        ONE_OFF -> !task.schedule.isRecurring
    }
}

data class TaskListUiState(
    val query: String = "",
    val filter: TaskFilter = TaskFilter.ALL,
    val tasks: List<Task> = emptyList(),
    /** Nombre total de tâches actives, pour distinguer « aucune tâche » de « aucun résultat ». */
    val total: Int = 0,
    val loaded: Boolean = false,
)

class TaskListViewModel(repository: TaskRepository) : ViewModel() {

    private val criteria = MutableStateFlow(TaskListUiState())

    val state: StateFlow<TaskListUiState> = combine(criteria, repository.observeTasks()) { c, all ->
        val q = fold(c.query.trim())
        c.copy(
            tasks = all.filter { c.filter.accepts(it) && (q.isEmpty() || fold(it.name).contains(q)) },
            total = all.size,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskListUiState())

    fun onQueryChange(value: String) = criteria.update { it.copy(query = value) }
    fun onFilterChange(filter: TaskFilter) = criteria.update { it.copy(filter = filter) }
    fun reset() = criteria.update { TaskListUiState() }

    private companion object {
        /** Recherche insensible à la casse et aux accents (« menage » trouve « Ménage »). */
        fun fold(s: String): String =
            Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
    }
}
