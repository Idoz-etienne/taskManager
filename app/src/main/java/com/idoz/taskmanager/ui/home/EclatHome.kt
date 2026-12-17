package com.idoz.taskmanager.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idoz.taskmanager.core.EclatAnnouncement
import com.idoz.taskmanager.core.EclatElement
import com.idoz.taskmanager.ui.badges.BadgeAssets
import com.idoz.taskmanager.ui.components.Sparkle
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.Muted
import com.idoz.taskmanager.ui.theme.hillColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val TAG_ECLAT_BANNER = "eclat_banner"
const val TAG_ECLAT_HILLS = "eclat_hills"
const val TAG_ECLAT_HEADER = "eclat_header"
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
 * Bande d'en-tête teintée (éclat 2) : pleine largeur et jusqu'en haut de l'écran (variante B
 * validée). Dessinée derrière le premier élément de l'accueil, au-delà de ses marges ([sides],
 * [top]) ; le reflet la traverse à l'arrivée de l'éclat.
 */
fun Modifier.headerBand(color: Color, alpha: () -> Float, sheen: () -> Float, sides: Dp, top: Dp, bottom: Dp): Modifier =
    drawBehind {
        val left = -sides.toPx()
        val t = -top.toPx()
        val w = size.width + 2 * sides.toPx()
        val h = size.height + top.toPx() + bottom.toPx()
        drawRect(color.copy(alpha = alpha()), topLeft = Offset(left, t), size = Size(w, h))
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

/** Collines pastel du bas de l'accueil (palier 3, maquette validée), fixes derrière le contenu. */
@Composable
fun EclatHills(saturated: Boolean, arrival: EclatArrival, modifier: Modifier = Modifier) {
    val (back, front) = hillColors(saturated)
    Canvas(modifier.fillMaxWidth().height(120.dp).testTag(TAG_ECLAT_HILLS)) {
        val w = size.width
        val h = size.height
        val sx = w / 390f
        val sy = h / 120f
        fun hill(points: List<Float>): Path = Path().apply {
            // points : y de départ puis triplets de Bézier (x1,y1,x2,y2,x,y) dans un repère 390 × 120.
            moveTo(0f, points[0] * sy)
            var i = 1
            while (i + 5 < points.size + 1) {
                cubicTo(points[i] * sx, points[i + 1] * sy, points[i + 2] * sx, points[i + 3] * sy, points[i + 4] * sx, points[i + 5] * sy)
                i += 6
            }
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        val backPath = hill(listOf(70f, 70f, 40f, 130f, 45f, 200f, 70f, 270f, 95f, 330f, 80f, 390f, 55f))
        val frontPath = hill(listOf(95f, 80f, 70f, 150f, 78f, 220f, 96f, 290f, 112f, 340f, 100f, 390f, 88f))
        translate(top = arrival.hillBack.value * h) { drawPath(backPath, back) }
        translate(top = arrival.hillFront.value * h) { drawPath(frontPath, front) }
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
    Row(
        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFFECE8DC), RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag(TAG_ECLAT_BANNER),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Sparkle(size = 18.dp)
        Column(Modifier.weight(1f).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(announcement.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Ink)
            announcement.detail?.let { detail ->
                Text(detail.removeSuffix(" dans Réglages.") + ".", fontSize = 13.sp, color = Ink)
                TextButton(onClick = onChoose, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text("Choisir", fontWeight = FontWeight.Bold)
                }
            }
        }
        TextButton(
            onClick = onClose,
            modifier = Modifier.size(44.dp).semantics { contentDescription = "Fermer l'annonce" },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        ) {
            Text("✕", color = Muted, fontSize = 18.sp)
        }
    }
}
