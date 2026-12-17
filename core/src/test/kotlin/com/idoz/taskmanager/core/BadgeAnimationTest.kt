package com.idoz.taskmanager.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Incrément 11 (BAD-07) : lecture des pistes d'animation, comme Web Animations. */
class BadgeAnimationTest {

    private val pop = AnimTrack(
        delay = 950,
        duration = 600,
        easing = Easing.LINEAR,
        pivot = 60f to 60f,
        keyframes = listOf(
            AnimKeyframe(0f, sx = 0f, sy = 0f, alpha = 0f),
            AnimKeyframe(0.65f, sx = 1.15f, sy = 1.15f, alpha = 1f),
            AnimKeyframe(1f, sx = 1f, sy = 1f, alpha = 1f),
        ),
    )

    @Test
    fun `avant le debut, etat de la premiere cle, apres, de la derniere`() {
        assertEquals(0f, pop.sample(0f).sx)
        assertEquals(0f, pop.sample(0f).alpha)
        assertEquals(1f, pop.sample(5_000f).sx)
        assertEquals(1f, pop.sample(5_000f).alpha)
        assertEquals(1550, pop.end)
    }

    @Test
    fun `interpolation lineaire entre les cles`() {
        val mid = pop.sample(950f + 0.65f * 600 / 2)
        assertEquals(0.575f, mid.sx, 0.01f)
        assertEquals(1.15f, pop.sample(950f + 0.65f * 600).sx, 0.001f)
    }

    @Test
    fun `propriete absente d une cle - interpolee depuis ses voisines, neutre aux bouts`() {
        val t = AnimTrack(0, 100, Easing.LINEAR, null, listOf(AnimKeyframe(0f, ty = -40f, alpha = 0f), AnimKeyframe(0.6f, ty = 0f), AnimKeyframe(1f, ty = 0f, alpha = 1f)))
        assertEquals(0.5f, t.sample(50f).alpha, 0.001f)
        // Sans opacité dans les clés : opacité neutre (1).
        assertEquals(1f, AnimTrack(0, 100, Easing.LINEAR, null, listOf(AnimKeyframe(0f, tx = 1f))).sample(50f).alpha)
    }

    @Test
    fun `paliers et decoupes`() {
        val steps = AnimTrack(
            0, 100, Easing.LINEAR, null,
            listOf(
                AnimKeyframe(0f, clip = AnimClip.Inset(0f, 100f, 0f, 0f), step = true),
                AnimKeyframe(0.5f, clip = AnimClip.Inset(0f, 50f, 0f, 0f), step = true),
                AnimKeyframe(1f, clip = AnimClip.Inset(0f, 0f, 0f, 0f)),
            ),
        )
        assertEquals(AnimClip.Inset(0f, 100f, 0f, 0f), steps.sample(40f).clip)
        assertEquals(AnimClip.Inset(0f, 50f, 0f, 0f), steps.sample(60f).clip)
        val circle = BadgeAnimationSpec.FOND.sample(400f + 500f).clip as AnimClip.Circle
        assertEquals(72f, circle.radius, 0.01f)
        assertEquals(0f, (BadgeAnimationSpec.FOND.sample(0f).clip as AnimClip.Circle).radius)
    }

    @Test
    fun `courbes CSS - ease-out rapide au debut, bornes exactes`() {
        Easing.entries.forEach {
            assertEquals(0f, it.transform(0f))
            assertEquals(1f, it.transform(1f))
        }
        assertTrue(Easing.EASE_OUT.transform(0.5f) > 0.5f)
        assertTrue(Easing.EASE_IN.transform(0.5f) < 0.5f)
        assertEquals(0.5f, Easing.EASE_IN_OUT.transform(0.5f), 0.01f)
    }

    @Test
    fun `duree totale - fin de la derniere piste`() {
        val anim = BadgeAnim("S01", "S01-premier-pas", listOf(AnimLayer("S01-premier-pas-element", pop)))
        assertEquals(1550, anim.duration)
    }
}
