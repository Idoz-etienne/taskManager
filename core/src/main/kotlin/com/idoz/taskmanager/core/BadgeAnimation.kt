package com.idoz.taskmanager.core

import kotlin.math.abs

/**
 * Animations de déblocage des badges (incrément 11, BAD-07), traduites des prototypes validés
 * (badges/animations.md) par tools/badges/build-assets.js. Unités : viewBox 120, millisecondes.
 *
 * Séquence commune : badge verrouillé (toujours dessous), fond révélé par un cercle qui grandit
 * (400 ms + 500 ms), puis les calques d'élément, chacun avec sa piste.
 */
object BadgeAnimationSpec {
    /** Révélation du fond : cercle de rayon 0 → 72 (60 % du côté) centré, 400 ms + 500 ms, ease-out. */
    val FOND = AnimTrack(
        delay = 400,
        duration = 500,
        easing = Easing.EASE_OUT,
        pivot = null,
        keyframes = listOf(
            AnimKeyframe(0f, clip = AnimClip.Circle(0f, 60f, 60f)),
            AnimKeyframe(1f, clip = AnimClip.Circle(72f, 60f, 60f)),
        ),
    )
}

/** Découpe d'un calque (coordonnées du viewBox 120). */
sealed interface AnimClip {
    data class Inset(val top: Float, val right: Float, val bottom: Float, val left: Float) : AnimClip
    data class Circle(val radius: Float, val cx: Float, val cy: Float) : AnimClip
}

/** Clé d'animation : seules les propriétés données sont animées (comme Web Animations). */
data class AnimKeyframe(
    val offset: Float,
    val tx: Float? = null,
    val ty: Float? = null,
    val sx: Float? = null,
    val sy: Float? = null,
    val rotation: Float? = null,
    val alpha: Float? = null,
    val clip: AnimClip? = null,
    /** Palier : la valeur reste celle de cette clé jusqu'à la suivante. */
    val step: Boolean = false,
)

/** État d'un calque à un instant : transformation autour de [pivot], opacité, découpe. */
data class LayerFrame(
    val tx: Float = 0f,
    val ty: Float = 0f,
    val sx: Float = 1f,
    val sy: Float = 1f,
    val rotation: Float = 0f,
    val alpha: Float = 1f,
    val clip: AnimClip? = null,
    val pivotX: Float = 60f,
    val pivotY: Float = 60f,
) {
    companion object {
        val IDENTITY = LayerFrame()
    }
}

/** Courbes CSS (cubic-bezier). */
enum class Easing(private val x1: Float, private val y1: Float, private val x2: Float, private val y2: Float) {
    LINEAR(0f, 0f, 1f, 1f),
    EASE_OUT(0f, 0f, 0.58f, 1f),
    EASE_IN(0.42f, 0f, 1f, 1f),
    EASE_IN_OUT(0.42f, 0f, 0.58f, 1f),
    ;

    fun transform(t: Float): Float {
        if (this == LINEAR || t <= 0f || t >= 1f) return t.coerceIn(0f, 1f)
        // Résolution de x(u) = t par Newton puis dichotomie.
        var u = t
        repeat(8) {
            val x = bezier(u, x1, x2) - t
            if (abs(x) < 1e-5f) return bezier(u, y1, y2)
            val d = derivative(u, x1, x2)
            if (abs(d) < 1e-6f) return@repeat
            u -= x / d
        }
        var lo = 0f
        var hi = 1f
        u = t
        repeat(30) {
            val x = bezier(u, x1, x2)
            if (abs(x - t) < 1e-5f) return bezier(u, y1, y2)
            if (x < t) lo = u else hi = u
            u = (lo + hi) / 2
        }
        return bezier(u, y1, y2)
    }

    private fun bezier(u: Float, a: Float, b: Float): Float {
        val v = 1 - u
        return 3 * v * v * u * a + 3 * v * u * u * b + u * u * u
    }

    private fun derivative(u: Float, a: Float, b: Float): Float {
        val v = 1 - u
        return 3 * v * v * a + 6 * v * u * (b - a) + 3 * u * u * (1 - b)
    }

    companion object {
        fun of(css: String): Easing = when (css) {
            "linear" -> LINEAR
            "ease-in" -> EASE_IN
            "ease-in-out" -> EASE_IN_OUT
            else -> EASE_OUT
        }
    }
}

/**
 * Piste d'un calque : commence à [delay] ms, dure [duration] ms ; avant, l'état de la 1re clé
 * (remplissage « both »), après, celui de la dernière. La courbe s'applique à toute la durée.
 */
data class AnimTrack(
    val delay: Int,
    val duration: Int,
    val easing: Easing,
    val pivot: Pair<Float, Float>?,
    val keyframes: List<AnimKeyframe>,
) {
    val end: Int get() = delay + duration

    fun sample(timeMs: Float): LayerFrame {
        val raw = ((timeMs - delay) / duration).coerceIn(0f, 1f)
        val p = easing.transform(raw)
        fun prop(get: (AnimKeyframe) -> Float?, neutral: Float): Float = interpolate(p, get, neutral)
        return LayerFrame(
            tx = prop({ it.tx }, 0f),
            ty = prop({ it.ty }, 0f),
            sx = prop({ it.sx }, 1f),
            sy = prop({ it.sy }, 1f),
            rotation = prop({ it.rotation }, 0f),
            alpha = prop({ it.alpha }, 1f),
            clip = clipAt(p),
            pivotX = pivot?.first ?: 60f,
            pivotY = pivot?.second ?: 60f,
        )
    }

    private fun interpolate(p: Float, get: (AnimKeyframe) -> Float?, neutral: Float): Float {
        val points = keyframes.mapNotNull { k -> get(k)?.let { Triple(k.offset, it, k.step) } }.toMutableList()
        if (points.isEmpty()) return neutral
        if (points.first().first > 0f) points.add(0, Triple(0f, neutral, false))
        if (points.last().first < 1f) points.add(Triple(1f, neutral, false))
        if (p <= points.first().first) return points.first().second
        for (i in 0 until points.lastIndex) {
            val (o1, v1, step) = points[i]
            val (o2, v2) = points[i + 1]
            if (p <= o2) {
                if (step) return if (p >= o2) v2 else v1
                val f = if (o2 > o1) (p - o1) / (o2 - o1) else 1f
                return v1 + (v2 - v1) * f
            }
        }
        return points.last().second
    }

    private fun clipAt(p: Float): AnimClip? {
        val points = keyframes.filter { it.clip != null }
        if (points.isEmpty()) return null
        if (p <= points.first().offset) return points.first().clip
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            if (p <= b.offset) {
                if (a.step) return if (p >= b.offset) b.clip else a.clip
                val f = if (b.offset > a.offset) (p - a.offset) / (b.offset - a.offset) else 1f
                return lerp(a.clip!!, b.clip!!, f)
            }
        }
        return points.last().clip
    }

    private fun lerp(a: AnimClip, b: AnimClip, f: Float): AnimClip {
        fun l(x: Float, y: Float) = x + (y - x) * f
        return when {
            a is AnimClip.Inset && b is AnimClip.Inset -> AnimClip.Inset(l(a.top, b.top), l(a.right, b.right), l(a.bottom, b.bottom), l(a.left, b.left))
            a is AnimClip.Circle && b is AnimClip.Circle -> AnimClip.Circle(l(a.radius, b.radius), l(a.cx, b.cx), l(a.cy, b.cy))
            else -> if (f < 1f) a else b
        }
    }
}

/** Calque d'élément : image, piste éventuelle, découpe fixe éventuelle (appliquée avant sa piste). */
data class AnimLayer(val image: String, val track: AnimTrack? = null, val clip: AnimClip? = null)

/** Animation d'un badge : calques dans l'ordre d'empilement, et piste de groupe éventuelle. */
data class BadgeAnim(val code: String, val name: String, val layers: List<AnimLayer>, val group: AnimTrack? = null) {
    /** Durée totale (ms) : fin de la dernière piste. */
    val duration: Int
        get() = (layers.mapNotNull { it.track?.end } + listOfNotNull(group?.end) + BadgeAnimationSpec.FOND.end).max()
}
