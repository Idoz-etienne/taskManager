package com.idoz.taskmanager.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.idoz.taskmanager.core.SparkChoice
import com.idoz.taskmanager.core.SparkColor
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.ui.badges.BadgeAssets
import com.idoz.taskmanager.ui.components.shapePath
import com.idoz.taskmanager.ui.components.sparklePath
import com.idoz.taskmanager.ui.theme.shade
import com.idoz.taskmanager.ui.theme.toColor

const val TAG_SPARKS = "eclat_sparks"

/** Aspect des étincelles de la coche : forme (null = étoile à 4 branches) et couleurs. */
data class SparkStyle(val shape: StickerShape?, val fill: Color, val edge: Color) {
    companion object {
        /** Étoile à 4 branches dorée (maquette A1, par défaut). */
        val GOLD = SparkStyle(null, Color(0xFFF5C842), Color(0xFFC99A1E))

        /** Étincelles choisies dans Réglages (palier 11), pour la gommette [task]. */
        fun of(choice: SparkChoice, task: Sticker): SparkStyle {
            val shape = choice.shapeFor(task)
            if (choice.color == SparkColor.GOLD) return GOLD.copy(shape = shape)
            val fill = task.color.toColor(saturated = true)
            return SparkStyle(shape, fill, fill.shade(0.8f))
        }
    }
}

/**
 * Étincelles à la coche (éclat 5, palier 7, maquette validée le 21 déc.) : cinq petites étincelles
 * autour de la gommette, puis un fondu. Ligne glissée : plus grandes, sur le squelette de la tâche
 * une fois le glissement fini (voir SwipeToDoneRow). Fenêtre du jour : autour de la gommette du calendrier, en 0,8 s,
 * par-dessus l'accueil ([SparkOverlay]). Rien si les animations sont coupées.
 */
class Sparks internal constructor(private val animated: () -> Boolean) {
    internal data class Burst(val id: Long, val center: Offset, val style: SparkStyle)

    private var nextId = 0L
    internal val bursts = mutableStateListOf<Burst>()

    /** Centre des gommettes du calendrier, par occurrence (coordonnées de la fenêtre). */
    internal val anchors = mutableMapOf<Long, Offset>()

    /** Faux si « supprimer les animations » est activé. */
    val enabled: Boolean get() = animated()

    /** Coche depuis le dialogue du jour : autour de la gommette du calendrier, si elle est visible. */
    fun burstAt(occurrenceId: Long, style: SparkStyle) {
        val center = anchors[occurrenceId] ?: return
        if (enabled) bursts += Burst(nextId++, center, style)
    }
}

@Composable
fun rememberSparks(): Sparks {
    val context = LocalContext.current
    return remember { Sparks { !BadgeAssets.animationsOff(context) } }
}

internal val LocalSparks = staticCompositionLocalOf<Sparks?> { null }

/** Retient où est dessinée la gommette du calendrier de cette occurrence. */
@Composable
internal fun Modifier.sparkAnchor(occurrenceId: Long): Modifier {
    val sparks = LocalSparks.current ?: return this
    DisposableEffect(sparks, occurrenceId) { onDispose { sparks.anchors.remove(occurrenceId) } }
    return onGloballyPositioned {
        val size = it.size.toSize()
        sparks.anchors[occurrenceId] = it.positionInWindow() + Offset(size.width / 2, size.height / 2)
    }
}

@Composable
fun SparkOverlay(sparks: Sparks, modifier: Modifier = Modifier) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Un Canvas ne prend pas les touchers : les lignes en dessous restent utilisables.
    if (sparks.bursts.isEmpty()) return
    sparks.bursts.toList().forEach { burst ->
        key(burst.id) {
            val progress = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                progress.animateTo(1f, tween(SPARKS_MILLIS, easing = LinearEasing))
                sparks.bursts.remove(burst)
            }
            Canvas(modifier.fillMaxSize().testTag(TAG_SPARKS).onGloballyPositioned { origin = it.positionInWindow() }) {
                drawSparks(burst.center - origin, burst.style, progress.value)
            }
        }
    }
}

private const val SPARKS_MILLIS = 800

/** Étincelle : centre par rapport à celui de la gommette, et taille, en dp (maquette). */
internal data class Spark(val x: Float, val y: Float, val size: Float)

private val SPARKS = listOf(
    Spark(-12f, -11f, 14f),
    Spark(14f, -19f, 10f),
    Spark(19f, 10f, 12f),
    Spark(-18f, 14f, 9f),
    Spark(-1f, 20f, 8f),
)

/** Coche en glissant (maquette validée le 22 déc.) : environ une fois et demie plus grandes. */
internal val ROW_SPARKS = listOf(
    Spark(-15f, -14f, 21f),
    Spark(17f, -22f, 15f),
    Spark(25f, 11f, 18f),
    Spark(-21f, 17f, 14f),
    Spark(2f, 25f, 13f),
)

/** [progress] de 0 à 1 : elles jaillissent l'une après l'autre, s'écartent un peu, puis s'effacent. */
internal fun DrawScope.drawSparks(center: Offset, style: SparkStyle, progress: Float, sparks: List<Spark> = SPARKS) {
    sparks.forEachIndexed { i, s ->
        val p = ((progress - i * 0.05f) / 0.8f).coerceIn(0f, 1f)
        if (p <= 0f || p >= 1f) return@forEachIndexed
        val grow = (p / 0.3f).coerceAtMost(1f)
        val alpha = if (p < 0.5f) 1f else (1f - p) / 0.5f
        val away = 0.6f + 0.4f * grow + 0.15f * p
        val side = s.size.dp.toPx() * grow
        val path = if (style.shape == null) sparklePath(side) else shapePath(style.shape, Size(side, side))
        translate(center.x + s.x.dp.toPx() * away - side / 2, center.y + s.y.dp.toPx() * away - side / 2) {
            drawPath(path, style.fill, alpha = alpha, style = Fill)
            drawPath(path, style.edge, alpha = alpha, style = Stroke(width = 0.8.dp.toPx()))
        }
    }
}
