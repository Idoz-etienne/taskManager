package com.idoz.taskmanager.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.composed
import com.idoz.taskmanager.core.Hatch
import com.idoz.taskmanager.ui.theme.LocalPalette

/** Hachures légères d'une absence (US-27) ; blanc translucide en thème sombre (F8). */
fun Modifier.hatched(hatch: Hatch?): Modifier = if (hatch == null) {
    this
} else {
    composed {
        val color = LocalPalette.current.hatch
        drawBehind { drawHatch(hatch, color) }
    }
}

/**
 * Écart des hachures diagonales, mesuré à l'horizontale. Leur écart réel (perpendiculaire aux
 * traits) est step / √2 ≈ 5 dp : les hachures droites utilisent ce même écart réel, pour que
 * les 4 directions paraissent aussi denses (incrément 9, retour sur l'incrément 7).
 */
private val DiagonalStep = 7.dp
internal val StraightStep = 5.dp

private fun DrawScope.drawHatch(hatch: Hatch, color: Color) {
    val step = DiagonalStep.toPx()
    val straight = StraightStep.toPx()
    val stroke = 1.2.dp.toPx()
    val w = size.width
    val h = size.height
    clipRect {
        when (hatch) {
            Hatch.HORIZONTAL -> {
                var y = straight / 2
                while (y < h) {
                    drawLine(color, Offset(0f, y), Offset(w, y), stroke)
                    y += straight
                }
            }
            Hatch.VERTICAL -> {
                var x = straight / 2
                while (x < w) {
                    drawLine(color, Offset(x, 0f), Offset(x, h), stroke)
                    x += straight
                }
            }
            // « / » : monte vers la droite.
            Hatch.SLASH -> {
                var c = 0f
                while (c < w + h) {
                    drawLine(color, Offset(c - h, h), Offset(c, 0f), stroke)
                    c += step
                }
            }
            // « \ » : descend vers la droite.
            Hatch.BACKSLASH -> {
                var c = -h
                while (c < w) {
                    drawLine(color, Offset(c, 0f), Offset(c + h, h), stroke)
                    c += step
                }
            }
        }
    }
}

/** Petit échantillon des hachures d'une absence, rappelé dans la liste des absences. */
@Composable
fun HatchSwatch(hatch: Hatch, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier
            .size(width = 26.dp, height = 16.dp)
            .clip(shape)
            // Même couleur que les hachures (retour du 22 déc.) ; la marge évite qu'elles se superposent au contour.
            .border(1.dp, LocalPalette.current.hatch, shape)
            .padding(1.dp)
            .hatched(hatch),
    )
}
