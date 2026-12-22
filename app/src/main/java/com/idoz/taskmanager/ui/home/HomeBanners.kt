package com.idoz.taskmanager.ui.home

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.R

/**
 * Texte du bandeau « Notifications coupées » (US-23, US-25 ; règle décidée le 18 déc., inc.14 C4) :
 * seulement si Android bloque les notifications ([systemAllowed] faux) alors qu'un réglage de
 * Hokori en attend. Rappel éteint par l'utilisateur lui-même : pas de bandeau pour le rappel.
 */
fun notificationsBannerText(context: Context, systemAllowed: Boolean, reminderOn: Boolean, shiftNoticesOn: Boolean): String? = when {
    systemAllowed -> null
    reminderOn -> context.getString(R.string.home_banner_no_reminder)
    shiftNoticesOn -> context.getString(R.string.home_banner_no_shift)
    else -> null
}

/** Notifications coupées par Android alors que Hokori en attend : bouton « Activer ». */
@Composable
internal fun NotificationsBanner(text: String, onEnable: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onEnable) { Text(stringResource(R.string.home_enable)) }
        }
    }
}

/** Conflits d'absence en attente (US-31) : bandeau tant qu'il en reste. */
@Composable
internal fun ConflictsBanner(count: Int, onOpen: () -> Unit) {
    Surface(color = ConflictBackground, shape = RoundedCornerShape(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Text(
                if (count == 1) stringResource(R.string.conflicts_count_one) else stringResource(R.string.conflicts_count_many, count),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = ConflictText,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpen) { Text(stringResource(R.string.home_arbitrate)) }
        }
    }
}

private val ConflictBackground = Color(0xFFFDF0E8)
internal val ConflictText = Color(0xFF8A3E1E)
