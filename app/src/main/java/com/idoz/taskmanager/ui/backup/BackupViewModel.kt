package com.idoz.taskmanager.ui.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.data.BackupData
import com.idoz.taskmanager.data.BackupFormat
import com.idoz.taskmanager.data.ImportParse
import com.idoz.taskmanager.data.PreferencesBackup
import com.idoz.taskmanager.data.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream

sealed interface ExportResult {
    data object Success : ExportResult
    data class Failure(val message: String) : ExportResult
}

sealed interface ImportResult {
    /** Import fait : [tasks] tâches actives et [absences] absences restaurées. */
    data class Success(val tasks: Int, val absences: Int) : ImportResult

    /** Fichier refusé ou illisible : aucune donnée n'a changé. */
    data class Failure(val message: String) : ImportResult
}

data class BackupUiState(
    val exporting: Boolean = false,
    val result: ExportResult? = null,
    /** Lecture ou import en cours. */
    val importing: Boolean = false,
    /** Fichier lu et valide, en attente de confirmation (il remplacera les données). */
    val pendingImport: BackupData? = null,
    val importResult: ImportResult? = null,
)

/**
 * Sauvegarde : export JSON vers un fichier choisi par l'utilisateur (US-34) et restauration
 * d'un export (US-35), après confirmation, en remplaçant toutes les données.
 * [onImported] : à appeler après un import (rappel quotidien à reprogrammer).
 * [preferences] / [restorePreferences] (incrément 12) : réglages exportés (prénom, éclat) et
 * repris à l'import d'une sauvegarde qui en contient.
 */
class BackupViewModel(
    private val repository: TaskRepository,
    private val appVersion: String,
    private val onImported: suspend () -> Unit = {},
    private val preferences: () -> PreferencesBackup? = { null },
    private val restorePreferences: (PreferencesBackup) -> Unit = {},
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
                val json = repository.exportJson(appVersion, preferences())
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

    /**
     * Lit le fichier ouvert par [open] (null : lecture impossible) et le vérifie. Valide : il
     * attend la confirmation ([confirmImport]) ; invalide : échec affiché, rien ne change.
     */
    fun readImport(open: () -> InputStream?) {
        if (_state.value.importing) return
        _state.value = BackupUiState(importing = true)
        viewModelScope.launch {
            val parsed = try {
                val text = withContext(Dispatchers.IO) {
                    val stream = open() ?: error("fichier inaccessible")
                    stream.use { input ->
                        // Garde-fou : une sauvegarde réelle pèse quelques centaines de ko.
                        val bytes = input.readNBytesCompat(MAX_IMPORT_BYTES + 1)
                        if (bytes.size > MAX_IMPORT_BYTES) error("fichier trop volumineux")
                        String(bytes, Charsets.UTF_8)
                    }
                }
                BackupFormat.parse(text)
            } catch (e: Exception) {
                ImportParse.Invalid(e.message ?: e.javaClass.simpleName)
            }
            _state.value = when (parsed) {
                is ImportParse.Valid -> BackupUiState(pendingImport = parsed.data)
                is ImportParse.Invalid -> BackupUiState(importResult = ImportResult.Failure(parsed.reason))
            }
        }
    }

    /** Confirmation : les données actuelles sont remplacées par celles du fichier. */
    fun confirmImport() {
        val data = _state.value.pendingImport ?: return
        if (_state.value.importing) return
        _state.update { it.copy(importing = true) }
        viewModelScope.launch {
            val result = try {
                repository.importBackup(data)
                data.preferences?.let(restorePreferences)
                onImported()
                ImportResult.Success(data.activeTasks, data.absences.size)
            } catch (e: Exception) {
                ImportResult.Failure(e.message ?: e.javaClass.simpleName)
            }
            _state.value = BackupUiState(importResult = result)
        }
    }

    fun cancelImport() {
        _state.value = BackupUiState()
    }

    companion object {
        const val MAX_IMPORT_BYTES = 20 * 1024 * 1024
    }
}

/** `readNBytes` n'existe qu'à partir d'Android 13 : lecture bornée compatible API 26. */
private fun InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (out.size() < limit) {
        val n = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (n < 0) break
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}
