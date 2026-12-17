package com.idoz.taskmanager.ui.badges

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idoz.taskmanager.core.BadgeCatalog
import com.idoz.taskmanager.core.BadgeCell
import com.idoz.taskmanager.core.BadgeGallery
import com.idoz.taskmanager.core.EarnedBadge
import com.idoz.taskmanager.data.BadgeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Badges (incrément 11) : galerie, fiche ouverte, popin des nouveaux badges.
 * La popin garde la liste capturée à son ouverture ; à la fermeture, seuls ces badges sont vus.
 */
class BadgesViewModel(private val badges: BadgeRepository) : ViewModel() {

    val gallery: StateFlow<BadgeGallery?> = badges.observeGallery()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val unseen: StateFlow<List<EarnedBadge>> = badges.observeUnseen()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _popin = MutableStateFlow<List<BadgeCell>>(emptyList())

    /** Badges montrés dans la popin (vide : pas de popin). */
    val popin: StateFlow<List<BadgeCell>> = _popin.asStateFlow()

    private val _sheet = MutableStateFlow<BadgeCell?>(null)

    /** Fiche ouverte (badge gagné), au-dessus de la galerie ou de la popin. */
    val sheet: StateFlow<BadgeCell?> = _sheet.asStateFlow()

    private var shown: List<EarnedBadge> = emptyList()

    /** Ouvre la popin sur les badges non vus, si elle n'est pas déjà ouverte. */
    fun showPopin(list: List<EarnedBadge>) {
        if (_popin.value.isNotEmpty() || list.isEmpty()) return
        shown = list
        _popin.value = list.map { BadgeCell(BadgeCatalog[it.code], it.year, it.on) }
    }

    /** Fermer / « Voir mes badges » : les badges de la popin sont vus. */
    fun closePopin() {
        val seen = shown
        shown = emptyList()
        _popin.value = emptyList()
        _sheet.value = null
        viewModelScope.launch { badges.markSeen(seen) }
    }

    fun openSheet(cell: BadgeCell) {
        if (cell.earned) _sheet.value = cell
    }

    fun closeSheet() {
        _sheet.value = null
    }
}
