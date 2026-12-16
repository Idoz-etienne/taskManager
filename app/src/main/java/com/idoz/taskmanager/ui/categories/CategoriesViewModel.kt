package com.idoz.taskmanager.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Category
import com.idoz.taskmanager.core.CategoryRules
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoriesUiState(
    val categories: List<Category> = emptyList(),
    /** Nombre de tâches actives par catégorie (message de confirmation de suppression). */
    val taskCounts: Map<Long, Int> = emptyMap(),
    val loaded: Boolean = false,
) {
    /** Forme proposée pour la prochaine catégorie (US-47). */
    val nextShape: StickerShape get() = CategoryRules.defaultShape(categories.map { it.shape })
}

/** Gestion des catégories (US-46, US-51), depuis le menu. */
class CategoriesViewModel(private val repository: TaskRepository) : ViewModel() {

    val state: StateFlow<CategoriesUiState> =
        combine(repository.observeCategories(), repository.observeTasks()) { categories, tasks ->
            CategoriesUiState(
                categories = categories,
                taskCounts = tasks.mapNotNull { it.categoryId }.groupingBy { it }.eachCount(),
                loaded = true,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    fun create(name: String, shape: StickerShape) {
        viewModelScope.launch { repository.createCategory(name, shape) }
    }

    fun update(id: Long, name: String, shape: StickerShape) {
        viewModelScope.launch { repository.updateCategory(id, name, shape) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.deleteCategory(id) }
    }
}
