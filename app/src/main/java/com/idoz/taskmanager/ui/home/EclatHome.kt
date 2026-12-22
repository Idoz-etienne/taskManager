package com.idoz.taskmanager.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.EclatAnnouncement
import com.idoz.taskmanager.core.EclatBackground
import com.idoz.taskmanager.core.EclatElement
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.core.StickerShape
import com.idoz.taskmanager.ui.badges.BadgeAssets
import com.idoz.taskmanager.ui.components.Sparkle
import com.idoz.taskmanager.ui.components.shapePath
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.palette
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.toColor
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val TAG_ECLAT_BANNER = "eclat_banner"
const val TAG_ECLAT_HILLS = "eclat_hills"
const val TAG_ECLAT_CONFETTI = "eclat_confetti"
const val TAG_ECLAT_HEADER = "eclat_header"
const val TAG_CALENDAR_GRADIENT = "eclat_calendar_gradient"
const val TAG_GREETING_STICKER = "greeting_sticker"

/**
 * Animation de « l'éclat qui arrive » (incrément 12, maquette validée) : seul l'élément nouveau
 * s'anime, une fois, ~1,5 s. La gommette fait « plop » avec une étincelle, la bande se teinte puis
 * un reflet la traverse, les collines montent du bas l'une après l'autre avec un rebond de vague ;
 * fond et pastels : fondu (thème) + reflet. Coupée si « supprimer les animations » est activé.
 */
class EclatArrival internal constructor(start: Set<EclatElement>) {
    val stickerScale = Animatable(if (EclatElement.STICKER in start) 0f else 1f)
    val sparkle = Animatable(0f)
    val headerAlpha = Animatable(if (EclatElement.HEADER in start) 0f else 1f)
    val sheen = Animatable(-1f)
    /** Décalage vers le bas des collines (1 = cachées), arrière puis avant. */
    val hillBack = Animatable(if (EclatElement.HILLS in start) 1f else 0f)
    val hillFront = Animatable(if (EclatElement.HILLS in start) 1f else 0f)

    suspend fun play(elements: Set<EclatElement>) = coroutineScope {
        if (EclatElement.STICKER in elements) {
            launch {
                stickerScale.snapTo(0f)
                delay(150)
                stickerScale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                delay(350)
                sparkle.snapTo(0f)
                sparkle.animateTo(1f, tween(700))
            }
        }
        if (EclatElement.HEADER in elements) {
            launch {
                headerAlpha.snapTo(0f)
                headerAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
            }
        }
        if (EclatElement.HEADER in elements || EclatElement.COLORS in elements) {
            launch {
                delay(400)
                sheen.snapTo(-1f)
                sheen.animateTo(2f, tween(900, easing = FastOutSlowInEasing))
            }
        }
        if (EclatElement.HILLS in elements) {
            launch {
                hillBack.snapTo(1f)
                hillBack.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
            }
            launch {
                hillFront.snapTo(1f)
                delay(250)
                hillFront.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
            }
        }
    }

    /** Tout à l'état final (animations coupées). */
    suspend fun finish() {
        stickerScale.snapTo(1f)
        sparkle.snapTo(0f)
        headerAlpha.snapTo(1f)
        sheen.snapTo(-1f)
        hillBack.snapTo(0f)
        hillFront.snapTo(0f)
    }
}

/**
 * Joue les [arrivals] dès que rien ne les masque ([blocked] : popin de badge à venir ou ouverte),
 * puis appelle [onPlayed] (elles ne se rejoueront pas).
 */
@Composable
fun rememberEclatArrival(arrivals: Set<EclatElement>, blocked: Boolean, onPlayed: () -> Unit): EclatArrival {
    val arrival = remember { EclatArrival(arrivals) }
    val context = LocalContext.current
    var runs by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(emptySet<EclatElement>()) }
    LaunchedEffect(arrivals, blocked) {
        if (arrivals.isNotEmpty() && !blocked) {
            playing = arrivals
            runs++
            onPlayed()
        }
    }
    LaunchedEffect(runs) {
        if (runs == 0) return@LaunchedEffect
        if (BadgeAssets.animationsOff(context)) arrival.finish() else arrival.play(playing)
    }
    return arrival
}

/**
 * Bande d'en-tête teintée (éclat 2) : pleine largeur, du haut de l'écran jusqu'à [bottom] px
 * (incrément 13, FIN-01 : milieu du sélecteur Semaine / Mois). Elle défile avec le contenu, seul le
 * fond du bas est fixe (retour du 22 déc.) : [bottom] remonte et [scrolled] px sont déjà sortis par le
 * haut. Le reflet la traverse à l'arrivée de l'éclat.
 */
fun Modifier.headerBand(
    color: Color,
    alpha: () -> Float,
    sheen: () -> Float,
    bottom: () -> Float,
    scrolled: () -> Float,
    /** Couleur du motif (palier 9), ou null. */
    motif: Color? = null,
    motifSeconds: () -> Float = { 0f },
): Modifier =
    drawBehind {
        val left = 0f
        val w = size.width
        val visible = bottom()
        if (visible <= 0f) return@drawBehind
        val t = -scrolled()
        val h = visible - t
        drawRect(color.copy(alpha = alpha()), topLeft = Offset(left, t), size = Size(w, h))
        if (motif != null) drawMotif(motif, left, t, w, h, motifSeconds())
        val p = sheen()
        if (p > -1f && p < 2f) {
            val x = left + p * w
            val band = 90.dp.toPx()
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.8f), Color.White.copy(alpha = 0f)),
                    startX = x - band,
                    endX = x + band,
                ),
                topLeft = Offset(left, t),
                size = Size(w, h),
            )
        }
    }

/** Hauteur du fond du bas de l'accueil (FIN-02, incrément 13 : 180 dp au lieu de 120). */
val BACKDROP_HEIGHT = 180.dp

/**
 * Fond du bas de l'accueil, fixe derrière le contenu : vagues de la couleur de l'en-tête (palier 3) ou gommettes
 * semées (choix du palier 5, ECL-11). À partir du palier 5, il bouge très lentement en continu
 * (ECL-12) : houle des vagues (un tour en 40 et 55 s), gommettes qui flottent (5 dp, 6°, 7 à 13 s).
 * L'animation suit l'horloge d'images de Compose : elle s'arrête d'elle-même quand l'accueil n'est
 * plus à l'écran, et reste figée si « supprimer les animations » est activé.
 */
@Composable
fun EclatBackdrop(
    background: EclatBackground,
    /** Couleur de l'en-tête, reprise par les vagues. */
    color: StickerColor,
    saturated: Boolean,
    animated: Boolean,
    arrival: EclatArrival,
    finale: FinaleState,
    modifier: Modifier = Modifier,
    /** Décor plus soutenu (palier 10). */
    vivid: Boolean = false,
) {
    val seconds = rememberBackdropSeconds(animated)
    val moving = seconds != null
    val tag = if (background == EclatBackground.STICKERS) TAG_ECLAT_CONFETTI else TAG_ECLAT_HILLS
    val animatedLabel = stringResource(R.string.home_animated)
    val waves = palette.waves(color, saturated, vivid)
    /** Hauteur de l'écran, pour monter les vagues jusqu'à sa moitié en fin de journée. */
    var screen by remember { mutableIntStateOf(0) }
    Canvas(
        modifier.fillMaxWidth().height(BACKDROP_HEIGHT).onGloballyPositioned { screen = it.findRootCoordinates().size.height }.testTag(tag).semantics {
            if (moving) stateDescription = animatedLabel
        },
    ) {
        val t = seconds?.value ?: 0f
        when (background) {
            // Fin de journée (palier 8) : les vagues montent jusqu'au milieu de l'écran, puis se calment.
            EclatBackground.HILLS ->
                drawWaves(waves, t, arrival.hillBack.value, arrival.hillFront.value, finale.swell, finale.sway, screen)
            EclatBackground.STICKERS -> {
                // Pas de vagues à l'écran : elles sortent du bas, puis y retournent.
                val swell = finale.swell
                val hidden = (1f - 4f * swell).coerceAtLeast(0f)
                if (swell > 0f) drawWaves(waves, t, hidden, hidden, swell, finale.sway, screen)
                drawConfetti(t, vivid)
            }
        }
    }
}

/** Temps du décor animé en secondes, ou null s'il est figé (avant le palier 5, animations coupées). */
@Composable
fun rememberBackdropSeconds(animated: Boolean): State<Float>? {
    if (!animated || BadgeAssets.animationsOff(LocalContext.current)) return null
    return rememberInfiniteTransition(label = "fond").animateFloat(
        initialValue = 0f,
        targetValue = BACKDROP_LOOP_SECONDS,
        animationSpec = infiniteRepeatable(tween((BACKDROP_LOOP_SECONDS * 1000).toInt(), easing = LinearEasing)),
        label = "temps",
    )
}

/** Motif de la bande (palier 9) : x, y et taille dans une bande de 390 × 128 (maquette). */
private class Motif(val x: Float, val y: Float, val size: Float, val shape: StickerShape)

private val MOTIF = listOf(
    Motif(14f, 10f, 18f, StickerShape.CIRCLE),
    Motif(64f, 98f, 16f, StickerShape.STAR),
    Motif(118f, 6f, 14f, StickerShape.HEART),
    Motif(176f, 104f, 16f, StickerShape.DIAMOND),
    Motif(222f, 4f, 16f, StickerShape.DROP),
    Motif(268f, 100f, 14f, StickerShape.TRIANGLE),
    Motif(318f, 8f, 18f, StickerShape.HEXAGON),
    Motif(356f, 96f, 16f, StickerShape.SQUARE),
    Motif(355f, 46f, 12f, StickerShape.CIRCLE),
)

/** Gommettes ton sur ton de la bande ; elles flottent (3 dp, 6°) si le fond du bas est animé. */
private fun DrawScope.drawMotif(color: Color, left: Float, top: Float, width: Float, height: Float, seconds: Float) {
    clipRect(left, top, left + width, top + height) {
        MOTIF.forEachIndexed { i, m ->
            val wave = floating(i, seconds)
            val side = m.size.dp.toPx()
            translate(left + m.x * width / 390f, top + m.y * height / 128f - wave * 3.dp.toPx()) {
                rotate(i * 17f + wave * 6f, pivot = Offset(side / 2, side / 2)) {
                    drawPath(shapePath(m.shape, Size(side, side)), color)
                }
            }
        }
    }
}

/** Va-et-vient de 0 à 1 de la [i]-ième gommette, en 7 à 13 s, décalé des autres. */
private fun floating(i: Int, seconds: Float): Float {
    val period = 7f + (i * 5) % 7
    val phase = (i * 3.7f) % 9f
    return ((1 - kotlin.math.cos(2 * PI * ((seconds + phase) / period))) / 2).toFloat()
}

/** Reflet de la gommette de l'accueil (palier 12) : à l'ouverture, puis toutes les 45 s. */
@Composable
fun rememberStickerSheen(on: Boolean): () -> Float {
    val sheen = remember { Animatable(-1f) }
    val context = LocalContext.current
    LaunchedEffect(on) {
        if (!on || BadgeAssets.animationsOff(context)) {
            sheen.snapTo(-1f)
            return@LaunchedEffect
        }
        delay(800)
        while (true) {
            sheen.snapTo(0f)
            sheen.animateTo(1f, tween(1_000, easing = FastOutSlowInEasing))
            delay(45_000)
        }
    }
    return { sheen.value }
}

/** Aperçu fixe d'un fond, pour le choix dans Réglages (ECL-11). */
@Composable
fun BackdropPreview(background: EclatBackground, color: StickerColor, modifier: Modifier = Modifier, vivid: Boolean = false) {
    val waves = palette.waves(color, saturated = true, vivid)
    Canvas(modifier) {
        when (background) {
            EclatBackground.HILLS -> drawWaves(waves, seconds = 0f, back = 0f, front = 0f)
            EclatBackground.STICKERS -> drawConfetti(0f, vivid)
        }
    }
}

/** Un tour complet de l'animation : multiple de 40 et de 55 s, pour que la houle boucle sans saut. */
private const val BACKDROP_LOOP_SECONDS = 2200f

/**
 * Deux vagues régulières (une sinusoïde par largeur d'écran, retour du 22 déc.), pleines jusqu'en bas.
 * Décalées de [seconds] / période, elles glissent sans fin (arrière vers la gauche, avant vers la
 * droite). [back] et [front] : décalage vers le bas de l'arrivée (1 = cachée). Fin de journée : [swell]
 * les monte (1 = au milieu de l'écran, haut de [screen] px) et [sway] les fait avancer, en tours.
 */
private fun DrawScope.drawWaves(
    colors: Pair<Color, Color>,
    seconds: Float,
    back: Float,
    front: Float,
    swell: Float = 0f,
    sway: Float = 0f,
    screen: Int = 0,
) {
    val w = size.width
    val h = size.height
    fun wave(level: Float, top: Float, amplitude: Float, turns: Float): Path = Path().apply {
        // Niveau moyen au-dessus du bas : [level] de la zone au repos, [top] de l'écran en fin de journée.
        val rest = level * h
        val mean = h - (rest + (top * screen - rest).coerceAtLeast(0f) * swell)
        val height = amplitude * h * (1f + 0.8f * swell)
        moveTo(0f, h)
        for (i in 0..WAVE_STEPS) {
            val x = i.toFloat() / WAVE_STEPS
            lineTo(x * w, mean - height * sin(2 * PI * (x + turns)).toFloat())
        }
        lineTo(w, h)
        close()
    }
    val backPath = wave(level = 0.555f, top = 0.52f, amplitude = 0.09f, turns = (seconds / 40f + sway).mod(1f))
    val frontPath = wave(level = 0.345f, top = 0.46f, amplitude = 0.08f, turns = (0.3f - seconds / 55f - sway).mod(1f))
    translate(top = back * h) { drawPath(backPath, colors.first) }
    translate(top = front * h) { drawPath(frontPath, colors.second) }
}

private const val WAVE_STEPS = 60

/** Gommettes semées (maquette inc.12, variante A) : x, y depuis le bas, taille, forme, couleur, angle. */
private val CONFETTI: List<Confetto> = listOf(
    Confetto(14f, 18f, 12f, StickerShape.STAR, StickerColor.YELLOW, -12f),
    Confetto(48f, 62f, 9f, StickerShape.CIRCLE, StickerColor.BLUE, 0f),
    Confetto(80f, 24f, 11f, StickerShape.HEART, StickerColor.PINK, 10f),
    Confetto(118f, 84f, 8f, StickerShape.DIAMOND, StickerColor.MAUVE, 0f),
    Confetto(150f, 40f, 12f, StickerShape.DROP, StickerColor.AQUA, -8f),
    Confetto(190f, 14f, 9f, StickerShape.TRIANGLE, StickerColor.PEACH, 14f),
    Confetto(222f, 70f, 10f, StickerShape.HEXAGON, StickerColor.LAVENDER, 0f),
    Confetto(256f, 30f, 12f, StickerShape.SQUARE, StickerColor.SAND, 12f),
    Confetto(292f, 96f, 8f, StickerShape.CIRCLE, StickerColor.PINK, 0f),
    Confetto(24f, 110f, 8f, StickerShape.TRIANGLE, StickerColor.AQUA, -6f),
    Confetto(176f, 120f, 7f, StickerShape.STAR, StickerColor.LAVENDER, 0f),
    Confetto(100f, 140f, 7f, StickerShape.CIRCLE, StickerColor.YELLOW, 0f),
    Confetto(240f, 130f, 7f, StickerShape.HEART, StickerColor.PEACH, -10f),
    Confetto(330f, 150f, 6f, StickerShape.DIAMOND, StickerColor.BLUE, 0f),
    Confetto(350f, 40f, 11f, StickerShape.STAR, StickerColor.PINK, 8f),
    Confetto(300f, 60f, 9f, StickerShape.DROP, StickerColor.LAVENDER, 0f),
)

private data class Confetto(val x: Float, val y: Float, val size: Float, val shape: StickerShape, val color: StickerColor, val angle: Float)

/**
 * Gommettes semées dans un repère 390 × 180 ; tailles en dp ×1,5 (lisibles sur téléphone). Chacune
 * flotte : monte de 5 dp et tourne de 6° puis revient, en 7 à 13 s, décalée des autres.
 */
private fun DrawScope.drawConfetti(seconds: Float, vivid: Boolean) {
    val sx = size.width / 390f
    val sy = size.height / 180f
    CONFETTI.forEachIndexed { i, c ->
        val wave = floating(i, seconds)
        val side = (c.size * 1.5f).dp.toPx()
        val left = c.x * sx
        val top = size.height - c.y * sy - side - wave * 5.dp.toPx()
        val path = shapePath(c.shape, Size(side, side))
        translate(left = left, top = top) {
            rotate(c.angle + wave * 6f, pivot = Offset(side / 2, side / 2)) {
                drawPath(path, c.color.toColor(saturated = true).copy(alpha = if (vivid) 0.85f else 0.6f))
            }
        }
    }
}

/** Étincelle du « plop » : apparaît puis s'efface en grossissant un peu. */
@Composable
fun ArrivalSparkle(arrival: EclatArrival, modifier: Modifier = Modifier) {
    val p = arrival.sparkle.value
    if (p <= 0f || p >= 1f) return
    Sparkle(
        modifier.graphicsLayer {
            alpha = if (p < 0.3f) p / 0.3f else 1f - (p - 0.3f) / 0.7f
            val s = 0.5f + p * 0.8f
            scaleX = s
            scaleY = s
        },
    )
}

/**
 * Bandeau de l'accueil (ECL-08) : seulement quand aucune popin de badge ne s'ouvre (mise à jour,
 * import, palier forcé). Une seule fois, fermé d'un toucher ; « Choisir » ouvre les Réglages.
 */
@Composable
fun EclatBanner(announcement: EclatAnnouncement, onClose: () -> Unit, onChoose: () -> Unit) {
    val closeLabel = stringResource(R.string.home_close_announcement)
    Row(
        Modifier.fillMaxWidth().background(palette.card, RoundedCornerShape(14.dp))
            .border(1.dp, if (palette.dark) palette.chip else Color(0xFFECE8DC), RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag(TAG_ECLAT_BANNER),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Sparkle(size = 18.dp)
        Column(Modifier.weight(1f).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(announcement.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.ink)
            announcement.detail?.let { detail ->
                Text(detail.removeSuffix(" dans Réglages.") + ".", fontSize = 13.sp, color = palette.ink)
                TextButton(onClick = onChoose, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text(stringResource(R.string.home_choose), fontWeight = FontWeight.Bold)
                }
            }
        }
        TextButton(
            onClick = onClose,
            modifier = Modifier.size(44.dp).semantics { contentDescription = closeLabel },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        ) {
            Text("✕", color = palette.muted, fontSize = 18.sp)
        }
    }
}
