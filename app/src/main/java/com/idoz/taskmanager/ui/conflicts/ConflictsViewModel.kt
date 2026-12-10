package com.idoz.taskmanager.ui.conflicts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.ConflictOption
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Un conflit et l'option cochée (par défaut : celle proposée par les règles). */
data class ConflictRow(val item: TaskRepository.ConflictItem, val selected: ConflictOption)

data class ConflictsUiState(
    val rows: List<ConflictRow> = emptyList(),
    val loaded: Boolean = false,
    /** Option grisée touchée : explication affichée sous son conflit. */
    val explained: Pair<Long, ConflictOption>? = null,
    val saving: Boolean = false,
    /** Tous les choix sont appliqués : l'écran se ferme. */
    val finished: Boolean = false,
)

/** Écran « Conflits à arbitrer » (US-31) : un choix pré-coché par conflit, un bouton valide tout. */
class ConflictsViewModel(private val repository: TaskRepository) : ViewModel() {

    private val choices = MutableStateFlow<Map<Long, ConflictOption>>(emptyMap())
    private val ui = MutableStateFlow(ConflictsUiState())

    val state: StateFlow<ConflictsUiState> =
        combine(repository.observeConflicts(), choices, ui) { items, picked, u ->
            u.copy(
                rows = items.map { item ->
                    val id = item.occurrence.occurrenceId
                    val choice = picked[id]?.takeIf { item.conflict.choice(it)?.available == true }
                    ConflictRow(item, choice ?: item.conflict.default)
                },
                loaded = true,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConflictsUiState())

    fun reset() {
        choices.value = emptyMap()
        ui.value = ConflictsUiState()
    }

    /** Coche [option] ; une option grisée n'est pas cochée, son explication s'affiche. */
    fun pick(occurrenceId: Long, option: ConflictOption) {
        val row = state.value.rows.firstOrNull { it.item.occurrence.occurrenceId == occurrenceId } ?: return
        val choice = row.item.conflict.choice(option) ?: return
        if (!choice.available) {
            ui.update { it.copy(explained = occurrenceId to option) }
            return
        }
        choices.update { it + (occurrenceId to option) }
        ui.update { it.copy(explained = null) }
    }

    /** « Valider tous les choix ». */
    fun validate() {
        if (ui.value.saving) return
        val selected = state.value.rows.associate { it.item.occurrence.occurrenceId to it.selected }
        ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            repository.resolveConflicts(selected)
            ui.update { it.copy(saving = false, finished = true) }
        }
    }
}
