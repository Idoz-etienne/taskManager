package com.idoz.taskmanager.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.Schedule
import com.idoz.taskmanager.core.TaskGroup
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
    ONE_OFF("Sans répétition"),
    ;

    fun accepts(task: Task): Boolean = when (this) {
        ALL -> true
        SLOTS -> task.schedule is Schedule.Slot
        FIXED -> task.schedule is Schedule.Fixed
        ONE_OFF -> !task.schedule.isRecurring
    }
}

/** Filtre par catégorie de « Mes tâches » (incrément 8, US-50). */
sealed interface CategoryFilter {
    fun accepts(task: Task): Boolean

    data object All : CategoryFilter {
        override fun accepts(task: Task) = true
    }

    data object Uncategorized : CategoryFilter {
        override fun accepts(task: Task) = task.categoryId == null
    }

    data class Of(val categoryId: Long) : CategoryFilter {
        override fun accepts(task: Task) = task.categoryId == categoryId
    }
}

data class TaskListUiState(
    val query: String = "",
    val filter: TaskFilter = TaskFilter.ALL,
    val categoryFilter: CategoryFilter = CategoryFilter.All,
    /** Catégories existantes : filtre et sections n'apparaissent que s'il y en a. */
    val categories: List<Category> = emptyList(),
    /** Tâches retenues, groupées par catégorie puis « Sans catégorie » (US-50). */
    val groups: List<TaskGroup> = emptyList(),
    /** Tâches retenues, dans l'ordre d'affichage. */
    val tasks: List<Task> = emptyList(),
    /** Nombre total de tâches actives, pour distinguer « aucune tâche » de « aucun résultat ». */
    val total: Int = 0,
    val loaded: Boolean = false,
    /** Aujourd'hui : tâches en pause ou hors saison estompées (F5). */
    val today: java.time.LocalDate? = null,
)

class TaskListViewModel(repository: TaskRepository) : ViewModel() {

    private val criteria = MutableStateFlow(TaskListUiState())

    val state: StateFlow<TaskListUiState> =
        combine(criteria, repository.observeTasks(), repository.observeCategories()) { c, all, categories ->
            val q = fold(c.query.trim())
            // Catégorie filtrée supprimée entre-temps : plus de filtre.
            val categoryFilter = c.categoryFilter.takeUnless { f ->
                f is CategoryFilter.Of && categories.none { it.id == f.categoryId }
            } ?: CategoryFilter.All
            val kept = all.filter {
                c.filter.accepts(it) && categoryFilter.accepts(it) && (q.isEmpty() || fold(it.name).contains(q))
            }
            val groups = CategoryRules.group(kept, categories)
            c.copy(
                categoryFilter = categoryFilter,
                categories = categories,
                groups = groups,
                tasks = groups.flatMap { it.tasks },
                total = all.size,
                loaded = true,
                today = repository.today(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskListUiState())

    fun onQueryChange(value: String) = criteria.update { it.copy(query = value) }
    fun onFilterChange(filter: TaskFilter) = criteria.update { it.copy(filter = filter) }
    fun onCategoryFilterChange(filter: CategoryFilter) = criteria.update { it.copy(categoryFilter = filter) }
    fun reset() = criteria.update { TaskListUiState() }

    private companion object {
        /** Recherche insensible à la casse et aux accents (« menage » trouve « Ménage »). */
        fun fold(s: String): String =
            Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
    }
}
