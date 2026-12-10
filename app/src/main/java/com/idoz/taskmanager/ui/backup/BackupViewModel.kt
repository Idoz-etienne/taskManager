package com.idoz.taskmanager.ui.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.data.BackupFormat
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

sealed interface ExportResult {
    data object Success : ExportResult
    data class Failure(val message: String) : ExportResult
}

data class BackupUiState(val exporting: Boolean = false, val result: ExportResult? = null)

/** Sauvegarde (US-34) : export JSON vers un fichier choisi par l'utilisateur. */
class BackupViewModel(
    private val repository: TaskRepository,
    private val appVersion: String,
) : ViewModel() {

    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    fun suggestedFileName(): String = BackupFormat.fileName(repository.today())

    fun reset() {
        _state.value = BackupUiState()
    }

    /** Écrit l'export dans le flux ouvert par [open] (null : écriture impossible). */
    fun export(open: () -> OutputStream?) {
        if (_state.value.exporting) return
        _state.value = BackupUiState(exporting = true)
        viewModelScope.launch {
            val result = try {
                val json = repository.exportJson(appVersion)
                withContext(Dispatchers.IO) {
                    val stream = open() ?: error("fichier inaccessible")
                    stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                ExportResult.Success
            } catch (e: Exception) {
                ExportResult.Failure(e.message ?: e.javaClass.simpleName)
            }
            _state.value = BackupUiState(exporting = false, result = result)
        }
    }
}
