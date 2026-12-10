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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted

@Composable
fun BackupScreen(viewModel: BackupViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Sélecteur de fichiers Android : l'utilisateur choisit où enregistrer (Téléchargements, Drive…).
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export { context.contentResolver.openOutputStream(uri) }
    }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Retour") }
        Text("Sauvegarde", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Exportez vos tâches et leur historique dans un fichier JSON (non chiffré), " +
                "à conserver hors du téléphone. La restauration arrivera dans une prochaine version.",
            color = Muted,
        )
        Button(
            onClick = { launcher.launch(viewModel.suggestedFileName()) },
            enabled = !state.exporting,
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Exporter mes données") }
        when (val r = state.result) {
            ExportResult.Success -> Text("Export enregistré.", color = Ink, fontWeight = FontWeight.Bold)
            is ExportResult.Failure -> Text("Échec de l'export : ${r.message}", color = MaterialTheme.colorScheme.error)
            null -> Unit
        }
    }
}
