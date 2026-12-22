package com.idoz.taskmanager.ui.eclat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.Eclat
import com.idoz.taskmanager.core.EclatAnnouncement
import com.idoz.taskmanager.core.EclatBackground
import com.idoz.taskmanager.core.EclatElement
import com.idoz.taskmanager.core.EclatFinale
import com.idoz.taskmanager.core.EclatLook
import com.idoz.taskmanager.core.SparkChoice
import com.idoz.taskmanager.core.Sticker
import com.idoz.taskmanager.core.StickerColor
import com.idoz.taskmanager.data.UserSettings
import com.idoz.taskmanager.ui.theme.EclatTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Éclat vu par l'interface (incrément 12). */
data class EclatUiState(
    /** Badges gagnés, toutes années et Héritage. */
    val badges: Int = 0,
    /** Palier atteint (jamais en baisse), même éclat éteint. */
    val reached: Int = 0,
    val enabled: Boolean = true,
    /** Palier forcé par les outils de test (APK debug), sinon null. */
    val forced: Int? = null,
    val theme: EclatTheme = EclatTheme(),
    /** Annonce à montrer : dans la popin de badge s'il y en a une, sinon en bandeau sur l'accueil. */
    val announcement: EclatAnnouncement? = null,
    /** Éléments nouveaux à animer sur l'accueil (« l'éclat qui arrive »). */
    val arrivals: Set<EclatElement> = emptySet(),
) {
    val look: EclatLook get() = theme.look

    /** Lien vers l'écran Détail, dès le palier 7 ; l'interrupteur « Éclat » n'enlève que la couleur. */
    val detail: Boolean get() = (forced ?: reached) >= Eclat.DETAIL_PALIER
}

/**
 * Éclat (ECL-01 à ECL-09) : palier calculé depuis le nombre de badges, retenu au plus haut,
 * annonce une seule fois, animation de l'élément nouveau une seule fois.
 */
class EclatViewModel(
    private val settings: UserSettings,
    badgeCount: Flow<Int>,
) : ViewModel() {

    private val base = combine(
        badgeCount,
        settings.eclatEnabled,
        settings.eclatHighest,
        settings.eclatForced,
    ) { count, enabled, highest, forced -> Base(count, Eclat.reached(count, highest), enabled, forced) }

    private val choices = combine(settings.greetingSticker, settings.headerTint, settings.background, settings.finale, settings.sparks) { sticker, tint, bg, finale, sparks ->
        Choices(sticker, tint, bg, finale, sparks)
    }

    val state: StateFlow<EclatUiState> = combine(
        base,
        choices,
        settings.eclatAnnounced,
        settings.eclatAnimated,
    ) { b, c, announced, animated -> b.toState(c, announced, animated) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initial())

    init {
        // Le palier atteint est retenu : il ne redescendra pas (import, badges effacés…).
        viewModelScope.launch { base.collect { settings.raiseEclatHighest(it.reached) } }
    }

    private fun initial() = Base(
        count = 0,
        reached = Eclat.reached(0, settings.eclatHighest.value),
        enabled = settings.eclatEnabled.value,
        forced = settings.eclatForced.value,
    ).toState(
        Choices(settings.greetingSticker.value, settings.headerTint.value, settings.background.value, settings.finale.value, settings.sparks.value),
        settings.eclatAnnounced.value,
        settings.eclatAnimated.value,
    )

    /** L'annonce a été montrée (popin fermée ou bandeau fermé). */
    fun announcementShown() {
        val s = state.value
        settings.setEclatAnnounced(Eclat.announcedAfter(s.forced ?: s.reached, settings.eclatAnnounced.value))
    }

    /** L'animation des éléments nouveaux a été lancée : elle ne se rejouera pas. */
    fun arrivalsPlayed() {
        settings.setEclatAnimated(maxOf(settings.eclatAnimated.value, state.value.look.palier))
    }

    fun setEnabled(enabled: Boolean) = settings.setEclatEnabled(enabled, state.value.forced ?: state.value.reached)

    fun setGreetingSticker(sticker: Sticker) = settings.setGreetingSticker(sticker)

    fun setHeaderTint(color: StickerColor) = settings.setHeaderTint(color)

    fun setBackground(background: EclatBackground) = settings.setBackground(background)

    fun setFinale(finale: EclatFinale) = settings.setFinale(finale)

    fun setSparks(sparks: SparkChoice) = settings.setSparks(sparks)

    private data class Choices(val sticker: Sticker, val tint: StickerColor, val background: EclatBackground, val finale: EclatFinale, val sparks: SparkChoice)

    private data class Base(val count: Int, val reached: Int, val enabled: Boolean, val forced: Int?) {
        fun toState(c: Choices, announced: Int, animated: Int): EclatUiState {
            val shown = Eclat.shown(enabled, reached, forced)
            val look = EclatLook(shown)
            return EclatUiState(
                badges = count,
                reached = reached,
                enabled = enabled,
                forced = forced,
                theme = EclatTheme(look, c.sticker, c.tint, c.background, c.finale, c.sparks),
                announcement = Eclat.announcement(enabled, forced ?: reached, announced),
                arrivals = if (enabled && shown > animated) look.arrivalsSince(animated) else emptySet(),
            )
        }
    }
}
