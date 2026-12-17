package com.idoz.taskmanager.core

import java.time.LocalDate

/** Une case de la galerie : badge de la série [year] (0 = Héritage), gagné le [earnedOn] ou pas encore. */
data class BadgeCell(val def: BadgeDef, val year: Int, val earnedOn: LocalDate?) {
    val earned: Boolean get() = earnedOn != null
}

/** Série d'une année : socle puis surprises tirées, dans l'ordre du tirage. */
data class BadgeYear(val year: Int, val yearly: List<BadgeCell>, val surprises: List<BadgeCell>) {
    val cells: List<BadgeCell> get() = yearly + surprises
    val earnedCount: Int get() = cells.count { it.earned }

    /** « N badges sur 24 » : 12 du socle + les surprises tirées (moins de 12 si pas assez d'atteignables). */
    val total: Int get() = cells.size
}

/**
 * Galerie (BAD-04) : série de l'année en haut, Héritage dessous (caché tant qu'aucun badge
 * Héritage n'est gagné), années passées repliées, de la plus récente à la plus ancienne.
 */
data class BadgeGallery(val current: BadgeYear, val heritage: List<BadgeCell>, val past: List<BadgeYear>) {
    val showHeritage: Boolean get() = heritage.any { it.earned }

    companion object {
        fun of(state: BadgeState, today: LocalDate): BadgeGallery {
            val earned = state.earned.associateBy { it.code to it.year }
            fun cell(def: BadgeDef, year: Int) = BadgeCell(def, year, earned[def.code to year]?.on)
            fun year(y: Int) = BadgeYear(
                y,
                BadgeCatalog.yearly.map { cell(it, y) },
                state.surprisesOf(y).map { cell(BadgeCatalog[it], y) },
            )
            val pastYears = (state.earned.map { it.year } + state.draws.map { it.year })
                .filter { it in 1 until today.year }.distinct().sortedDescending()
            return BadgeGallery(
                current = year(today.year),
                heritage = BadgeCatalog.heritage.map { cell(it, 0) },
                past = pastYears.map(::year).filter { it.earnedCount > 0 },
            )
        }
    }
}
