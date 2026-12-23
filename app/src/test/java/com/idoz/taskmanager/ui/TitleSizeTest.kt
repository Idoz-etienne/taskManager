package com.idoz.taskmanager.ui

import com.idoz.taskmanager.ui.components.titleSize
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Titre à côté d'un lien d'ajout (1.15.2) : il rapetisse sur un téléphone étroit. */
class TitleSizeTest {

    @Test fun titre_qui_tient_garde_sa_taille() = assertEquals(28f, titleSize(28f, hasLink = true) { true })

    @Test fun titre_trop_large_prend_la_plus_grande_taille_qui_tient() = assertEquals(24f, titleSize(28f, hasLink = true) { it <= 24.5f })

    @Test fun rien_ne_tient_le_lien_passe_dessous() = assertNull(titleSize(28f, hasLink = true) { false })

    @Test fun sans_lien_la_taille_ne_change_jamais() = assertEquals(28f, titleSize(28f, hasLink = false) { false })
}
