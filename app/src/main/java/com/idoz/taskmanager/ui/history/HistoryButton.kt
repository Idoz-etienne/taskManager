package com.idoz.taskmanager.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.palette

/** Bouton « Historique » (F3) : horloge dessinée, dans le style des boutons du dialogue du jour. */
@Composable
fun HistoryButton(onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(12.dp), color = palette.chip) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            val ink = palette.ink
            Canvas(Modifier.size(18.dp)) {
                val u = size.width / 24f
                val w = 2f * u
                drawCircle(ink, radius = 9f * u, center = Offset(12f * u, 12f * u), style = Stroke(width = w))
                drawLine(ink, Offset(12f * u, 12f * u), Offset(12f * u, 7f * u), w, StrokeCap.Round)
                drawLine(ink, Offset(12f * u, 12f * u), Offset(15.5f * u, 14f * u), w, StrokeCap.Round)
            }
            Text(stringResource(R.string.history_button), color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}
