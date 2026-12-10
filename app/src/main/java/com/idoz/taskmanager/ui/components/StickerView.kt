package com.idoz.taskmanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.core.OccurrenceStatus
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.ui.theme.CancelledGrey
import com.idoz.taskmanager.ui.theme.DoneGreen
import com.idoz.taskmanager.ui.theme.MissedRed
import com.idoz.taskmanager.ui.theme.toColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Gommette : forme + couleur de la tâche ; la couleur cède la place au statut (vert, rouge, gris). */
@Composable
fun StickerView(
    sticker: Sticker,
    modifier: Modifier = Modifier,
    status: OccurrenceStatus = OccurrenceStatus.TODO,
    size: Dp = 16.dp,
    contentDescription: String? = null,
    /** Jour fixé dans un créneau : contour noir plein (US-15). */
    pinned: Boolean = false,
) {
    val fill = when (status) {
        OccurrenceStatus.TODO -> sticker.color.toColor()
        OccurrenceStatus.DONE -> DoneGreen
        OccurrenceStatus.MISSED -> MissedRed
        OccurrenceStatus.CANCELLED -> CancelledGrey
    }
    val semantics = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Canvas(modifier.size(size).then(semantics)) {
        val path = shapePath(sticker.shape, this.size)
        drawPath(path, fill, style = Fill)
        if (pinned) {
            drawPath(path, Color.Black, style = Stroke(width = 2.dp.toPx()))
        } else {
            drawPath(path, fill.copy(alpha = 1f).darken(), style = Stroke(width = 1.dp.toPx()))
        }
    }
}

private fun Color.darken(): Color =
    copy(red = red * 0.8f, green = green * 0.8f, blue = blue * 0.8f)

private fun polygon(center: Offset, radius: Float, points: Int, startAngle: Double): Path = Path().apply {
    for (i in 0 until points) {
        val a = startAngle + 2 * PI * i / points
        val p = Offset(center.x + radius * cos(a).toFloat(), center.y + radius * sin(a).toFloat())
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

internal fun shapePath(shape: StickerShape, size: Size): Path {
    val w = size.width
    val h = size.height
    val c = Offset(w / 2, h / 2)
    val r = minOf(w, h) / 2 * 0.92f
    return when (shape) {
        StickerShape.CIRCLE -> Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(c, r))
        }
        StickerShape.SQUARE -> Path().apply {
            val s = r * 0.85f
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    c.x - s, c.y - s, c.x + s, c.y + s,
                    androidx.compose.ui.geometry.CornerRadius(s * 0.25f),
                ),
            )
        }
        StickerShape.TRIANGLE -> polygon(Offset(c.x, c.y + r * 0.15f), r * 1.05f, 3, -PI / 2)
        StickerShape.DIAMOND -> polygon(c, r, 4, -PI / 2)
        StickerShape.HEXAGON -> polygon(c, r, 6, 0.0)
        StickerShape.STAR -> Path().apply {
            for (i in 0 until 10) {
                val rad = if (i % 2 == 0) r else r * 0.45f
                val a = -PI / 2 + PI * i / 5
                val x = c.x + rad * cos(a).toFloat()
                val y = c.y + rad * sin(a).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        StickerShape.HEART -> Path().apply {
            val top = c.y - r * 0.45f
            moveTo(c.x, c.y + r * 0.9f)
            cubicTo(c.x - r * 1.3f, c.y + r * 0.1f, c.x - r * 0.9f, c.y - r * 1.1f, c.x, top)
            cubicTo(c.x + r * 0.9f, c.y - r * 1.1f, c.x + r * 1.3f, c.y + r * 0.1f, c.x, c.y + r * 0.9f)
            close()
        }
        StickerShape.DROP -> Path().apply {
            moveTo(c.x, c.y - r)
            cubicTo(c.x + r * 0.35f, c.y - r * 0.45f, c.x + r * 0.8f, c.y, c.x + r * 0.8f, c.y + r * 0.3f)
            cubicTo(c.x + r * 0.8f, c.y + r * 0.75f, c.x + r * 0.42f, c.y + r, c.x, c.y + r)
            cubicTo(c.x - r * 0.42f, c.y + r, c.x - r * 0.8f, c.y + r * 0.75f, c.x - r * 0.8f, c.y + r * 0.3f)
            cubicTo(c.x - r * 0.8f, c.y, c.x - r * 0.35f, c.y - r * 0.45f, c.x, c.y - r)
            close()
        }
    }
}
