package com.idoz.taskmanager.ui.badges

import android.content.Context
import android.graphics.BitmapFactory
import android.provider.Settings
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.AnimClip
import com.idoz.taskmanager.core.AnimKeyframe
import com.idoz.taskmanager.core.AnimLayer
import com.idoz.taskmanager.core.AnimTrack
import com.idoz.taskmanager.core.BadgeAnim
import com.idoz.taskmanager.core.BadgeAnimationSpec
import com.idoz.taskmanager.core.BadgeCatalog
import com.idoz.taskmanager.core.BadgeDef
import com.idoz.taskmanager.core.Easing
import com.idoz.taskmanager.core.LayerFrame
import org.json.JSONArray
import org.json.JSONObject

/**
 * Visuels des badges (incrément 11) : images WebP rendues depuis les SVG validés
 * (tools/badges/build-assets.js) et animations traduites des prototypes, dans assets/badges.
 */
object BadgeAssets {
    private const val DIR = "badges"

    private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    @Volatile private var anims: Map<String, BadgeAnim>? = null

    /** Image [name] (sans extension) ; [sample] = 2 pour les petites vignettes (moitié de la taille). */
    fun image(context: Context, name: String, sample: Int = 1): ImageBitmap {
        val key = "$name@$sample"
        cache.get(key)?.let { return it }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.assets.open("$DIR/$name.webp").use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("image de badge illisible : $name")
        return bitmap.asImageBitmap().also { cache.put(key, it) }
    }

    fun finalImage(def: BadgeDef) = def.asset

    fun lockedImage(def: BadgeDef) = "${def.asset}-verrouille"

    fun anim(context: Context, code: String): BadgeAnim =
        (anims ?: load(context).also { anims = it }).getValue(code)

    private fun load(context: Context): Map<String, BadgeAnim> {
        val root = JSONObject(context.assets.open("$DIR/animations.json").bufferedReader().use { it.readText() })
        return root.keys().asSequence().associateWith { code ->
            val o = root.getJSONObject(code)
            BadgeAnim(
                code = code,
                name = o.getString("name"),
                layers = o.getJSONArray("layers").objects().map { l ->
                    AnimLayer(l.getString("img"), l.optJSONObject("track")?.toTrack(), l.optJSONObject("clip")?.toClip())
                },
                group = o.optJSONObject("group")?.toTrack(),
            )
        }
    }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.f(key: String): Float? = if (has(key)) getDouble(key).toFloat() else null

    private fun JSONObject.toTrack() = AnimTrack(
        delay = getInt("delay"),
        duration = getInt("dur"),
        easing = Easing.of(getString("easing")),
        pivot = optJSONArray("pivot")?.let { it.getDouble(0).toFloat() to it.getDouble(1).toFloat() },
        keyframes = getJSONArray("kf").objects().map { k ->
            AnimKeyframe(
                offset = k.getDouble("o").toFloat(),
                tx = k.f("tx"), ty = k.f("ty"), sx = k.f("sx"), sy = k.f("sy"), rotation = k.f("r"), alpha = k.f("a"),
                clip = k.optJSONObject("clip")?.toClip(),
                step = k.optBoolean("step", false),
            )
        },
    )

    private fun JSONObject.toClip(): AnimClip = when (getString("t")) {
        "circle" -> AnimClip.Circle(f("r")!!, f("cx")!!, f("cy")!!)
        else -> AnimClip.Inset(f("top")!!, f("right")!!, f("bottom")!!, f("left")!!)
    }

    /** « Supprimer les animations » (réglage d'accessibilité) : durée des animations à 0. */
    fun animationsOff(context: Context): Boolean =
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}

/**
 * Un badge : gagné (visuel final) ou silhouette grise sans détail. [playKey] non nul : joue
 * l'animation de déblocage (rejouée quand il change), après [startDelayMs] ; coupée si le
 * téléphone est réglé sur « supprimer les animations ».
 */
@Composable
fun BadgeArt(
    def: BadgeDef,
    earned: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    playKey: Any? = null,
    startDelayMs: Int = 0,
    description: String? = null,
) {
    val context = LocalContext.current
    val sample = if (size.value <= 90f) 2 else 1
    val label = description ?: if (earned) stringResource(R.string.badge_named, def.name) else stringResource(R.string.badges_locked_yearly)
    val semantics = Modifier.semantics { contentDescription = label }
    if (!earned) {
        val locked = remember(def.code, sample) { BadgeAssets.image(context, BadgeAssets.lockedImage(def), sample) }
        Canvas(modifier.size(size).then(semantics)) { drawFull(locked) }
        return
    }
    val final = remember(def.code, sample) { BadgeAssets.image(context, BadgeAssets.finalImage(def), sample) }
    if (playKey == null || BadgeAssets.animationsOff(context)) {
        Canvas(modifier.size(size).then(semantics)) { drawFull(final) }
        return
    }
    val anim = remember(def.code) { BadgeAssets.anim(context, def.code) }
    val images = remember(def.code) {
        (anim.layers.map { it.image } + "${def.asset}-verrouille" + "${def.asset}-fond").associateWith { BadgeAssets.image(context, it) }
    }
    val time = remember(playKey) { Animatable(0f) }
    LaunchedEffect(playKey) {
        time.snapTo(0f)
        time.animateTo(
            (startDelayMs + anim.duration).toFloat(),
            tween(startDelayMs + anim.duration, easing = LinearEasing),
        )
    }
    Canvas(modifier.size(size).then(semantics)) {
        val t = time.value - startDelayMs
        if (t >= anim.duration) {
            drawFull(final)
            return@Canvas
        }
        val scale = this.size.width / 120f
        withTransform({ scale(scale, scale, Offset.Zero) }) {
            drawUnit(images.getValue("${def.asset}-verrouille"))
            val fond = BadgeAnimationSpec.FOND.sample(t)
            withClip(fond.clip) { drawUnit(images.getValue("${def.asset}-fond")) }
            val group = anim.group?.sample(t) ?: LayerFrame.IDENTITY
            anim.layers.forEach { layer ->
                val frame = layer.track?.sample(t) ?: LayerFrame.IDENTITY
                withFrame(group) {
                    withClip(layer.clip) {
                        withFrame(frame) {
                            withClip(frame.clip) { drawUnit(images.getValue(layer.image), group.alpha * frame.alpha) }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawFull(image: ImageBitmap) =
    drawImage(image, dstSize = IntSize(size.width.toInt(), size.height.toInt()))

/** Image dessinée sur le viewBox 120 (le canevas est déjà à l'échelle). */
private fun DrawScope.drawUnit(image: ImageBitmap, alpha: Float = 1f) {
    if (alpha <= 0f) return
    drawImage(image, dstSize = IntSize(120, 120), alpha = alpha.coerceIn(0f, 1f))
}

/** Transformation CSS : translate(pivot + t) · scale · rotate · translate(-pivot). */
private inline fun DrawScope.withFrame(f: LayerFrame, block: DrawScope.() -> Unit) {
    if (f == LayerFrame.IDENTITY) return block()
    withTransform({
        translate(f.pivotX + f.tx, f.pivotY + f.ty)
        scale(f.sx, f.sy, Offset.Zero)
        rotate(f.rotation, Offset.Zero)
        translate(-f.pivotX, -f.pivotY)
    }) { block() }
}

private inline fun DrawScope.withClip(clip: AnimClip?, block: DrawScope.() -> Unit) {
    when (clip) {
        null -> block()
        is AnimClip.Inset -> clipRect(clip.left, clip.top, 120f - clip.right, 120f - clip.bottom) { block() }
        is AnimClip.Circle -> clipPath(Path().apply { addOval(Rect(Offset(clip.cx, clip.cy), clip.radius)) }) { block() }
    }
}

/** Badge du catalogue par code. */
fun badge(code: String): BadgeDef = BadgeCatalog[code]
