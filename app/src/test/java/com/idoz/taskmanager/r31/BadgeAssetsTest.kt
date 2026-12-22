package com.idoz.taskmanager.r31

import com.idoz.taskmanager.core.BadgeCatalog
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 1.8.0 (surprise R31) : chaque badge du catalogue a ses images (final, verrouillé, fond,
 * au moins un élément) et son animation dans les assets générés par tools/badges.
 */
class BadgeAssetsTest {

    private val dir = File("src/main/assets/badges")

    @Test
    fun chaque_badge_a_ses_images_et_son_animation() {
        val anims = File(dir, "animations.json").readText()
        BadgeCatalog.all.forEach { def ->
            listOf("", "-verrouille", "-fond", "-element").forEach { suf ->
                assertTrue("${def.asset}$suf.webp", File(dir, "${def.asset}$suf.webp").isFile)
            }
            assertTrue("animation ${def.code}", anims.contains("\"${def.code}\":"))
        }
    }

    @Test
    fun r31_jamais_trop_tard_a_trois_calques() {
        listOf("element", "element2", "element3").forEach {
            assertTrue(it, File(dir, "R31-jamais-trop-tard-$it.webp").isFile)
        }
    }
}
