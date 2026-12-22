package com.idoz.taskmanager.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.palette

/** Icône d'une action du dialogue du jour (inc.14 C3). */
enum class DayActionIcon { PIN, UNPIN, EDIT, DONE }

/** Une action : libellé court sous l'icône, [description] complète pour l'accessibilité et les tests. */
data class DayAction(
    val label: String,
    val description: String,
    val icon: DayActionIcon,
    val primary: Boolean = false,
    val onClick: () -> Unit,
)

private val ChipShape = RoundedCornerShape(12.dp)
private val ChipWidth = 56.dp
private val ChipHeight = 48.dp

/**
 * Les trois places des actions d'une tâche, en colonnes fixes (maquette C3 variante A, validée le
 * 18 déc.) : Fixer | Modifier | Faite. « Modifier » est toujours au milieu et « Faite » à droite ;
 * une place sans action reste vide, pour que les boutons restent alignés d'une ligne à l'autre.
 */
@Composable
fun DayActionSlots(pin: DayAction?, edit: DayAction, done: DayAction?) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(pin, edit, done).forEach { action ->
            if (action == null) Box(Modifier.size(ChipWidth, ChipHeight)) else DayActionChip(action)
        }
    }
}

@Composable
private fun DayActionChip(action: DayAction) {
    val content = if (action.primary) palette.onButton else palette.ink
    Surface(
        onClick = action.onClick,
        shape = ChipShape,
        color = if (action.primary) palette.button else palette.chip,
        modifier = Modifier
            .size(ChipWidth, ChipHeight)
            .semantics { contentDescription = action.description },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Canvas(Modifier.size(18.dp)) { drawActionIcon(action.icon, content) }
            Text(action.label, color = content, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Icônes tracées sur une grille de 24 (comme la maquette). */
private fun DrawScope.drawActionIcon(icon: DayActionIcon, color: Color) {
    val u = size.width / 24f
    val stroke = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun calendar() {
        drawRoundRect(color, p(4f, 5f), Size(16f * u, 15f * u), CornerRadius(3f * u), style = stroke)
        drawLine(color, p(4f, 10f), p(20f, 10f), stroke.width, StrokeCap.Round)
        drawLine(color, p(9f, 3f), p(9f, 7f), stroke.width, StrokeCap.Round)
        drawLine(color, p(15f, 3f), p(15f, 7f), stroke.width, StrokeCap.Round)
    }
    when (icon) {
        DayActionIcon.PIN -> calendar()
        DayActionIcon.UNPIN -> {
            calendar()
            drawLine(color, p(9.5f, 13f), p(14.5f, 18f), stroke.width, StrokeCap.Round)
            drawLine(color, p(14.5f, 13f), p(9.5f, 18f), stroke.width, StrokeCap.Round)
        }
        DayActionIcon.EDIT -> drawPath(
            Path().apply {
                moveTo(4f * u, 20f * u); lineTo(8f * u, 20f * u); lineTo(19f * u, 9f * u)
                lineTo(15f * u, 5f * u); lineTo(4f * u, 16f * u); close()
            },
            color,
            style = stroke,
        )
        DayActionIcon.DONE -> drawPath(
            Path().apply { moveTo(5f * u, 12f * u); lineTo(10f * u, 17f * u); lineTo(19f * u, 7f * u) },
            color,
            style = Stroke(width = 2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
