package com.idoz.taskmanager.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.ui.home.rememberDecorScroll
import com.idoz.taskmanager.ui.components.mainButtonColors
import com.idoz.taskmanager.ui.components.opaqueOutlinedButtonColors
import com.idoz.taskmanager.R
import com.idoz.taskmanager.data.BackupData
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.palette

@Composable
fun BackupScreen(viewModel: BackupViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Sélecteur de fichiers Android : l'utilisateur choisit où enregistrer (Téléchargements, Drive…).
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export { context.contentResolver.openOutputStream(uri) }
    }
    // Import (US-35) : n'importe quel fichier (certains gestionnaires ne typent pas le JSON).
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.readImport { context.contentResolver.openInputStream(uri) }
    }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberDecorScroll()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) }
        Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            stringResource(R.string.backup_intro),
            color = palette.muted,
        )
        Button(
            onClick = { exportLauncher.launch(viewModel.suggestedFileName()) },
            enabled = !state.exporting && !state.importing,
            colors = mainButtonColors(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(stringResource(R.string.backup_export)) }
        when (val r = state.result) {
            ExportResult.Success -> Text(stringResource(R.string.backup_export_done), color = palette.ink, fontWeight = FontWeight.Bold)
            is ExportResult.Failure -> Text(stringResource(R.string.backup_export_failed, r.message), color = MaterialTheme.colorScheme.error)
            null -> Unit
        }

        Text(stringResource(R.string.backup_restore), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            stringResource(R.string.backup_restore_intro),
            color = palette.muted,
        )
        OutlinedButton(
            colors = opaqueOutlinedButtonColors(),
            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
            enabled = !state.exporting && !state.importing,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(stringResource(R.string.backup_import)) }
        when (val r = state.importResult) {
            is ImportResult.Success -> Text(
                stringResource(R.string.backup_restored, tasksLabel(r.tasks), absencesLabel(r.absences)),
                color = palette.ink,
                fontWeight = FontWeight.Bold,
            )
            is ImportResult.Failure -> Text(
                stringResource(R.string.backup_refused, r.message),
                color = MaterialTheme.colorScheme.error,
            )
            null -> Unit
        }
    }

    state.pendingImport?.let { data ->
        ConfirmImportDialog(
            data = data,
            importing = state.importing,
            onConfirm = viewModel::confirmImport,
            onCancel = viewModel::cancelImport,
        )
    }
}

@Composable
private fun tasksLabel(n: Int) = stringResource(if (n > 1) R.string.backup_task_many else R.string.backup_task_one, n)

@Composable
private fun absencesLabel(n: Int) = stringResource(if (n > 1) R.string.backup_absence_many else R.string.backup_absence_one, n)

@Composable
private fun ConfirmImportDialog(data: BackupData, importing: Boolean, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.backup_confirm_title)) },
        text = {
            val from = data.exportedAt?.take(10)?.let { stringResource(R.string.backup_confirm_from, it) } ?: ""
            Text(
                stringResource(R.string.backup_confirm_text, from, tasksLabel(data.activeTasks), absencesLabel(data.absences.size)),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !importing) { Text(stringResource(R.string.backup_replace)) }
        },
        dismissButton = { TextButton(onClick = onCancel, enabled = !importing) { Text(stringResource(R.string.common_cancel)) } },
    )
}
