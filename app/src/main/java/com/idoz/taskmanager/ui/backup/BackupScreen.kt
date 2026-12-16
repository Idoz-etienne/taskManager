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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.data.BackupData
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted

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
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Retour") }
        Text("Sauvegarde", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Exportez vos tâches, leur historique, leurs catégories et vos absences dans un fichier JSON (non chiffré), " +
                "à conserver hors du téléphone.",
            color = Muted,
        )
        Button(
            onClick = { exportLauncher.launch(viewModel.suggestedFileName()) },
            enabled = !state.exporting && !state.importing,
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Exporter mes données") }
        when (val r = state.result) {
            ExportResult.Success -> Text("Export enregistré.", color = Ink, fontWeight = FontWeight.Bold)
            is ExportResult.Failure -> Text("Échec de l'export : ${r.message}", color = MaterialTheme.colorScheme.error)
            null -> Unit
        }

        Text("Restaurer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Restaurez un export (par exemple sur un nouveau téléphone). Les données actuelles " +
                "seront remplacées, après confirmation.",
            color = Muted,
        )
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
            enabled = !state.exporting && !state.importing,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Importer une sauvegarde") }
        when (val r = state.importResult) {
            is ImportResult.Success -> Text(
                "Données restaurées : ${plural(r.tasks, "tâche")}, ${plural(r.absences, "absence")}.",
                color = Ink,
                fontWeight = FontWeight.Bold,
            )
            is ImportResult.Failure -> Text(
                "Fichier refusé : ${r.message}. Vos données n'ont pas changé.",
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

private fun plural(n: Int, word: String) = "$n $word${if (n > 1) "s" else ""}"

@Composable
private fun ConfirmImportDialog(data: BackupData, importing: Boolean, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Remplacer vos données ?") },
        text = {
            val from = data.exportedAt?.take(10)?.let { " du $it" } ?: ""
            Text(
                "La sauvegarde$from contient ${plural(data.activeTasks, "tâche")} et " +
                    "${plural(data.absences.size, "absence")}. Toutes vos données actuelles seront " +
                    "remplacées. Pensez à exporter d'abord si vous voulez les garder.",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !importing) { Text("Remplacer") }
        },
        dismissButton = { TextButton(onClick = onCancel, enabled = !importing) { Text("Annuler") } },
    )
}
