package com.idoz.taskmanager.core

/** Formes de gommette (8). */
enum class StickerShape { CIRCLE, SQUARE, TRIANGLE, DIAMOND, STAR, HEXAGON, HEART, DROP }

/**
 * Couleurs pastel propres aux tâches (8). Aucune n'est verte, rouge ou grise :
 * ces teintes sont réservées aux statuts (faite, manquée, annulée).
 */
enum class StickerColor { BLUE, LAVENDER, PEACH, YELLOW, PINK, AQUA, SAND, MAUVE }

data class Sticker(val shape: StickerShape, val color: StickerColor)

/** Résultat d'attribution : [isDuplicate] vaut vrai si les 64 couples étaient déjà pris. */
data class StickerAllocation(val sticker: Sticker, val isDuplicate: Boolean)

object StickerAllocator {

    /**
     * Ordre de distribution : les 8 premières gommettes ont toutes une couleur ET une forme
     * différentes, puis on décale la forme d'un cran à chaque tour de couleurs.
     */
    val order: List<Sticker> = (0 until 64).map { k ->
        val color = k % 8
        val shape = (k % 8 + k / 8) % 8
        Sticker(StickerShape.entries[shape], StickerColor.entries[color])
    }

    /**
     * Attribue la première gommette libre parmi celles des tâches actives.
     * Si les 64 couples sont pris, réutilise le couple le moins utilisé (doublon signalé).
     */
    fun allocate(used: Collection<Sticker>): StickerAllocation {
        val usedSet = used.toSet()
        order.firstOrNull { it !in usedSet }?.let { return StickerAllocation(it, isDuplicate = false) }
        val counts = used.groupingBy { it }.eachCount()
        val leastUsed = order.minBy { counts[it] ?: 0 }
        return StickerAllocation(leastUsed, isDuplicate = true)
    }
}
