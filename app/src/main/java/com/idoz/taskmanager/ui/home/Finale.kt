package com.idoz.taskmanager.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.idoz.taskmanager.core.EclatFinale
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.ui.badges.BadgeAssets
import com.idoz.taskmanager.ui.components.shapePath
import com.idoz.taskmanager.ui.theme.toColor
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

const val TAG_FINALE = "eclat_finale"

/** Durée de chaque animation (maquette validée le 22 déc.). */
private fun EclatFinale.millis(): Int = when (this) {
    EclatFinale.SUN -> 3_600
    EclatFinale.HILLS -> 5_500
    else -> 2_000
}

/** Laisse finir les étincelles de la dernière coche, et s'ouvrir une éventuelle popin de badge. */
private const val FINALE_DELAY_MILLIS = 900L

/**
 * Animation de fin de journée (palier 8, maquette validée le 21 déc.) : jouée une fois par jour, la
 * première fois que l'accueil est affiché alors que tout est fait. Rien si les animations sont coupées.
 */
class FinaleState internal constructor() {
    internal val progress = Animatable(0f)
    internal var playing by mutableStateOf<EclatFinale?>(null)

    /** Vagues qui montent, restent hautes, puis redescendent (0 → 1 → 0) ; 0 pour les autres animations. */
    internal val swell: Float
        get() = if (playing == EclatFinale.HILLS) smooth(progress.value / 0.31f) * (1f - smooth((progress.value - 0.62f) / 0.38f)) else 0f

    /** Avance des vagues, en tours : deux tours entiers, pour reprendre leur houle ordinaire sans saut. */
    internal val sway: Float get() = if (playing == EclatFinale.HILLS) 2f * smooth(progress.value) else 0f
}

/** Départ et arrivée en douceur, de 0 à 1. */
private fun smooth(x: Float): Float = x.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/** [due] : tout est fait et l'animation du jour n'a pas été vue ; [onPlayed] la note comme vue. */
@Composable
fun rememberFinale(finale: EclatFinale, due: Boolean, onPlayed: () -> Unit): FinaleState {
    val state = remember { FinaleState() }
    val context = LocalContext.current
    LaunchedEffect(finale, due) {
        if (!due || finale == EclatFinale.NONE) return@LaunchedEffect
        delay(FINALE_DELAY_MILLIS)
        if (!BadgeAssets.animationsOff(context)) {
            state.progress.snapTo(0f)
            state.playing = finale
            try {
                state.progress.animateTo(1f, tween(finale.millis(), easing = LinearEasing))
            } finally {
                state.playing = null
            }
        }
        // Seulement une fois vue en entier : interrompue (popin de badge, accueil quitté), elle se rejouera.
        onPlayed()
    }
    return state
}

/** C : soleil qui traverse l'écran d'un bord à l'autre, par-dessus l'accueil comme la pluie de gommettes. */
@Composable
fun FinaleSun(finale: FinaleState, modifier: Modifier = Modifier) {
    if (finale.playing != EclatFinale.SUN) return
    Canvas(modifier.fillMaxSize().testTag(TAG_FINALE)) { drawSun(finale.progress.value) }
}

/** A : pluie de gommettes, par-dessus l'accueil (un Canvas laisse passer les touchers). */
@Composable
fun FinaleRain(finale: FinaleState, modifier: Modifier = Modifier) {
    if (finale.playing != EclatFinale.STICKERS) return
    Canvas(modifier.fillMaxSize().testTag(TAG_FINALE)) { drawRain(finale.progress.value) }
}

private fun DrawScope.drawSun(p: Float) {
    val radius = 46.dp.toPx()
    val halo = 60.dp.toPx()
    // Entièrement hors de l'écran au départ et à l'arrivée ; courbe peu bombée (maquette de 760 de haut).
    val center = Offset(
        x = -halo + p * (size.width + 2 * halo),
        y = size.height * (500f - 190f * sin(PI * p).toFloat()) / 760f,
    )
    drawCircle(Color(0xFFFFE59A), halo, center, alpha = 0.35f)
    drawCircle(Color(0xFFFFD766), radius, center)
    drawCircle(Color.White, radius, center, style = Stroke(3.dp.toPx()))
}

/** Position de chaque gommette au milieu de la chute, dans un accueil de 390 × 760 (maquette). */
private val RAIN = listOf(
    40f to 150f, 110f to 210f, 180f to 120f, 250f to 260f, 320f to 170f, 70f to 330f,
    210f to 380f, 300f to 430f, 140f to 470f, 30f to 520f, 260f to 540f, 350f to 330f,
)
private val RAIN_SHAPES = listOf(
    StickerShape.CIRCLE, StickerShape.STAR, StickerShape.HEART, StickerShape.TRIANGLE,
    StickerShape.DIAMOND, StickerShape.DROP, StickerShape.HEXAGON, StickerShape.SQUARE,
)

private fun DrawScope.drawRain(p: Float) {
    val side = 22.dp.toPx()
    // Chute régulière et douce ; apparition et disparition en fondu.
    val fall = (p - 0.5f) * 240.dp.toPx()
    val alpha = 0.95f * minOf(p / 0.15f, (1f - p) / 0.25f, 1f)
    RAIN.forEachIndexed { i, (x, y) ->
        val path = shapePath(RAIN_SHAPES[i % 8], Size(side, side))
        val color = StickerColor.entries[i % 8].toColor(saturated = true)
        translate(size.width * x / 390f, size.height * y / 760f + fall) {
            rotate(i * 23f + (p - 0.5f) * 60f, pivot = Offset(side / 2, side / 2)) {
                drawPath(path, Color.White, alpha = alpha, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round))
                drawPath(path, color, alpha = alpha)
            }
        }
    }
}
