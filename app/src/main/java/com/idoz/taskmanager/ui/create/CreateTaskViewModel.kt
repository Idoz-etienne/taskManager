package com.idoz.taskmanager.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.StickerAllocation
import com.idoz.taskmanager.core.TaskRules
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class CreateTaskUiState(
    val name: String = "",
    val date: LocalDate,
    /** Erreur affichée seulement après une tentative d'enregistrement ou une saisie. */
    val nameError: TaskRules.NameError? = null,
    val saving: Boolean = false,
    /** Gommette attribuée après enregistrement : signale la fin de l'écran. */
    val saved: StickerAllocation? = null,
)

class CreateTaskViewModel(private val repository: TaskRepository) : ViewModel() {

    private val _state = MutableStateFlow(CreateTaskUiState(date = repository.today()))
    val state: StateFlow<CreateTaskUiState> = _state.asStateFlow()

    val nextSticker: StateFlow<StickerAllocation?> = repository.observeNextSticker()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun reset() {
        _state.value = CreateTaskUiState(date = repository.today())
    }

    fun onNameChange(value: String) {
        // Pendant la saisie, seule l'erreur « trop long » s'affiche ; « vide » attend l'enregistrement.
        val error = TaskRules.validateName(value).takeIf { it == TaskRules.NameError.TOO_LONG }
        _state.update { it.copy(name = value, nameError = error) }
    }

    fun onDateChange(date: LocalDate) = _state.update { it.copy(date = date) }

    fun save() {
        val current = _state.value
        if (current.saving) return
        val error = TaskRules.validateName(current.name)
        if (error != null) {
            _state.update { it.copy(nameError = error) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val allocation = repository.createOneOffTask(current.name, current.date)
            _state.update { it.copy(saving = false, saved = allocation) }
        }
    }
}
