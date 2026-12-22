package com.idoz.taskmanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.theme.shade
import com.idoz.taskmanager.ui.theme.toColor

/**
 * Gommette de l'accueil (éclat 1, incrément 12, maquette validée) : une des 8 formes, cochée
 * comme le logo, en style sticker (liseré blanc, petite ombre, légèrement inclinée).
 */
@Composable
fun GreetingSticker(
    sticker: Sticker,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    saturated: Boolean = false,
    contentDescription: String? = null,
    /** Reflet (palier 12) : avance de 0 à 1 à travers la gommette ; hors de cet intervalle, rien. */
    sheen: () -> Float = { -1f },
) {
    val fill = sticker.color.toColor(saturated)
    val edge = palette.stickerEdge
    val semantics = if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier
    Canvas(modifier.size(size).rotate(-10f).then(semantics)) {
        val inset = this.size.minDimension * 0.12f
        val inner = Size(this.size.width - 2 * inset, this.size.height - 2 * inset)
        val path = shapePath(sticker.shape, inner)
        val border = this.size.minDimension * 0.16f
        translate(inset, inset) {
            // Ombre douce, un peu sous le sticker.
            translate(0f, 1.5.dp.toPx()) {
                drawPath(path, Ink.copy(alpha = 0.18f), style = Stroke(width = border, join = StrokeJoin.Round))
                drawPath(path, Ink.copy(alpha = 0.18f), style = Fill)
            }
            drawPath(path, edge, style = Stroke(width = border, join = StrokeJoin.Round))
            drawPath(path, fill, style = Fill)
            drawPath(path, fill.shade(0.8f), style = Stroke(width = 0.8.dp.toPx()))
            val w = inner.width
            val h = inner.height
            val p = sheen()
            if (p > 0f && p < 1f) {
                val x = (2 * p - 1) * 1.25f * w
                clipPath(path) {
                    drawRect(
                        Brush.linearGradient(
                            0.35f to Color.White.copy(alpha = 0f),
                            0.5f to Color.White.copy(alpha = 0.85f),
                            0.65f to Color.White.copy(alpha = 0f),
                            start = Offset(x, 0f),
                            end = Offset(x + w, h),
                        ),
                        size = inner,
                    )
                }
            }
            val check = Path().apply {
                moveTo(w * 0.30f, h * 0.53f)
                lineTo(w * 0.45f, h * 0.67f)
                lineTo(w * 0.72f, h * 0.37f)
            }
            drawPath(check, Ink, style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Étoile à 4 branches inscrite dans un carré de côté [side]. */
internal fun sparklePath(side: Float): Path {
    val r = side / 2
    val c = Offset(r, r)
    return Path().apply {
        moveTo(c.x, c.y - r)
        quadraticTo(c.x + r * 0.15f, c.y - r * 0.15f, c.x + r, c.y)
        quadraticTo(c.x + r * 0.15f, c.y + r * 0.15f, c.x, c.y + r)
        quadraticTo(c.x - r * 0.15f, c.y + r * 0.15f, c.x - r, c.y)
        quadraticTo(c.x - r * 0.15f, c.y - r * 0.15f, c.x, c.y - r)
        close()
    }
}

/** Petite étincelle qui accompagne le « plop » de la gommette. */
@Composable
fun Sparkle(modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Canvas(modifier.size(size)) {
        val path = sparklePath(this.size.minDimension)
        drawPath(path, Color(0xFFFFE59A), style = Fill)
        drawPath(path, Color(0xFFC9B26A), style = Stroke(width = 1.dp.toPx()))
    }
}
