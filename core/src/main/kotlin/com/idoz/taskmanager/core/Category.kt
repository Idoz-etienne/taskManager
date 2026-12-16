package com.idoz.taskmanager.core

import java.text.Normalizer

/** Catégorie de tâches créée par l'utilisateur (incrément 8) : un nom et une forme de gommette. */
data class Category(val id: Long, val name: String, val shape: StickerShape)

/** Groupe de « Mes tâches » : une catégorie (null = « Sans catégorie ») et ses tâches. */
data class TaskGroup(val category: Category?, val tasks: List<Task>)

object CategoryRules {

    const val MAX_NAME_LENGTH = 30

    enum class NameError { EMPTY, TOO_LONG, DUPLICATE }

    fun normalizeName(raw: String): String = TaskRules.normalizeName(raw)

    /** Clé de comparaison des noms : insensible à la casse, aux accents et aux espaces en trop. */
    fun key(name: String): String =
        Normalizer.normalize(normalizeName(name), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    /** Nom vide, trop long, ou déjà pris par une autre catégorie que [ownId]. */
    fun validateName(raw: String, existing: Collection<Category>, ownId: Long? = null): NameError? {
        val name = normalizeName(raw)
        return when {
            name.isEmpty() -> NameError.EMPTY
            name.length > MAX_NAME_LENGTH -> NameError.TOO_LONG
            existing.any { it.id != ownId && key(it.name) == key(name) } -> NameError.DUPLICATE
            else -> null
        }
    }

    /** Catégories dans l'ordre d'affichage (nom, sans tenir compte de la casse ni des accents). */
    fun sorted(categories: Collection<Category>): List<Category> =
        categories.sortedWith(compareBy<Category>({ key(it.name) }, { it.id }))

    /**
     * Forme proposée pour une nouvelle catégorie : la première forme qu'aucune autre catégorie
     * n'utilise ; si les 8 sont prises, la moins utilisée (à égalité, la première dans l'ordre).
     */
    fun defaultShape(categoryShapes: Collection<StickerShape>): StickerShape {
        val counts = categoryShapes.groupingBy { it }.eachCount()
        return StickerShape.entries.minBy { counts[it] ?: 0 }
    }

    /**
     * Gommette d'une tâche qui prend la forme [shape] de sa catégorie. On garde la couleur
     * [preferredColor] si le couple est libre parmi [used] (gommettes des autres tâches actives),
     * sinon la première couleur libre pour cette forme ; si les 8 couleurs de la forme sont prises,
     * la couleur préférée (ou la moins utilisée) est partagée (doublon signalé).
     */
    fun stickerFor(shape: StickerShape, preferredColor: StickerColor?, used: Collection<Sticker>): StickerAllocation {
        val usedSet = used.toSet()
        preferredColor?.let { Sticker(shape, it) }?.takeIf { it !in usedSet }
            ?.let { return StickerAllocation(it, isDuplicate = false) }
        val candidates = StickerAllocator.order.filter { it.shape == shape }
        candidates.firstOrNull { it !in usedSet }?.let { return StickerAllocation(it, isDuplicate = false) }
        val fallback = preferredColor?.let { Sticker(shape, it) }
            ?: used.groupingBy { it }.eachCount().let { counts -> candidates.minBy { counts[it] ?: 0 } }
        return StickerAllocation(fallback, isDuplicate = true)
    }

    /**
     * Groupes de « Mes tâches » : une section par catégorie (ordre des noms), puis « Sans
     * catégorie » ; les sections vides sont omises. Une tâche dont la catégorie n'existe plus
     * va dans « Sans catégorie ». L'ordre des tâches est conservé dans chaque section.
     */
    fun group(tasks: List<Task>, categories: Collection<Category>): List<TaskGroup> {
        val known = categories.associateBy { it.id }
        val byCategory = tasks.groupBy { t -> t.categoryId?.takeIf { it in known } }
        return sorted(categories).mapNotNull { c -> byCategory[c.id]?.let { TaskGroup(c, it) } } +
            listOfNotNull(byCategory[null]?.let { TaskGroup(null, it) })
    }
}

/** Disposition des puces de catégorie du formulaire (0.8.1) : 2 lignes au plus, défilant vers la droite. */
object ChipRows {
    /** Jusqu'à [oneRowMax] puces : une seule ligne ; au-delà, deux lignes, la première prenant la moitié arrondie au-dessus. */
    fun <T> split(items: List<T>, oneRowMax: Int = 3): List<List<T>> = when {
        items.isEmpty() -> emptyList()
        items.size <= oneRowMax -> listOf(items)
        else -> items.chunked((items.size + 1) / 2)
    }
}
