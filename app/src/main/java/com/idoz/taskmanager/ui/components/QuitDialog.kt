package com.idoz.taskmanager.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.idoz.taskmanager.R

/** « Retour » pendant une création où quelque chose a été saisi (1.16.0, choix du 23 déc.). */
@Composable
fun QuitDialog(onStay: () -> Unit, onQuit: () -> Unit) {
    AlertDialog(
        onDismissRequest = onStay,
        title = { Text(stringResource(R.string.quit_title)) },
        text = { Text(stringResource(R.string.quit_text)) },
        confirmButton = { TextButton(onClick = onQuit) { Text(stringResource(R.string.quit_confirm)) } },
        dismissButton = { TextButton(onClick = onStay) { Text(stringResource(R.string.quit_stay)) } },
    )
}
