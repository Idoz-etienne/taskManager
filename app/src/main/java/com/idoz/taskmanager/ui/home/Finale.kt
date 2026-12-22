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
import androidx.compose.runtime.mutableIntStateOf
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

private const val FINALE_MILLIS = 2_000

/** Laisse finir les étincelles de la dernière coche, et s'ouvrir une éventuelle popin de badge. */
private const val FINALE_DELAY_MILLIS = 900L

/**
 * Animation de fin de journée (palier 8, maquette validée le 21 déc.) : jouée une fois par jour, la
 * première fois que l'accueil est affiché alors que tout est fait. Rien si les animations sont coupées.
 */
class FinaleState internal constructor() {
    internal val progress = Animatable(0f)
    internal var playing by mutableStateOf<EclatFinale?>(null)

    /** Collines qui montent (0 → 1 → 0) et ondulent une fois ; 0 pour les autres animations. */
    internal val swell: Float get() = if (playing == EclatFinale.HILLS) sin(PI * progress.value).toFloat() else 0f
    internal val sway: Float get() = if (playing == EclatFinale.HILLS) 0.1f * sin(2 * PI * progress.value).toFloat() else 0f
}

/** [due] : tout est fait et l'animation du jour n'a pas été jouée ; [onPlayed] la note comme jouée. */
@Composable
fun rememberFinale(finale: EclatFinale, due: Boolean, onPlayed: () -> Unit): FinaleState {
    val state = remember { FinaleState() }
    val context = LocalContext.current
    var runs by remember { mutableIntStateOf(0) }
    var next by remember { mutableStateOf(EclatFinale.NONE) }
    LaunchedEffect(finale, due) {
        if (due && finale != EclatFinale.NONE) {
            delay(FINALE_DELAY_MILLIS)
            next = finale
            runs++
            onPlayed()
        }
    }
    LaunchedEffect(runs) {
        if (runs == 0 || BadgeAssets.animationsOff(context)) return@LaunchedEffect
        state.progress.snapTo(0f)
        state.playing = next
        try {
            state.progress.animateTo(1f, tween(FINALE_MILLIS, easing = LinearEasing))
        } finally {
            state.playing = null
        }
    }
    return state
}

/** C : petit soleil qui se lève. À placer derrière les collines. */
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
    val up = FastOutSlowInEasing.transform((p / 0.7f).coerceAtMost(1f))
    val alpha = 0.95f * ((1f - p) / 0.15f).coerceAtMost(1f)
    val radius = 37.5.dp.toPx()
    // Du bas de l'écran jusqu'à 125 dp : la moitié du soleil dépasse de la colline.
    val center = Offset(size.width * 95f / 390f, size.height + radius - up * (125.dp.toPx() + radius))
    drawCircle(Color(0xFFFFE59A), radius, center, alpha = alpha)
    drawCircle(Color.White, radius, center, alpha = alpha, style = Stroke(3.dp.toPx()))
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
