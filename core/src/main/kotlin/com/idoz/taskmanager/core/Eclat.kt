package com.idoz.taskmanager.core

/**
 * Éclat (incrément 12) : Hokori prend un peu de couleur au fil des badges gagnés (toutes années et
 * Héritage confondus). Seize paliers sont prévus ; [Eclat.MAX_PALIER] est
 * le dernier codé (paliers 7 et suivants : maquette validée le 21 déc.) :
 *
 * | Palier | Badges | Ce qui change                                                   |
 * |--------|--------|-----------------------------------------------------------------|
 * | 1      | 2      | gommette cochée (style sticker) devant « Bonjour »             |
 * | 2      | 5      | bande d'en-tête teintée (lavande clair)                         |
 * | 3      | 8      | personnalisation de la gommette + collines pastel en bas        |
 * | 4      | 12     | fond un peu plus chaud                                          |
 * | 5      | 16     | pastels plus saturés + choix et animation du fond (inc.13)     |
 * | 6      | 20     | personnalisation de la teinte de l'en-tête                      |
 * | 7      | 25     | étincelles à la coche                                           |
 *
 * Le palier ne redescend jamais : on retient le plus haut atteint (et on l'exporte).
 */
object Eclat {
    /** Badges requis pour chaque palier, du palier 1 au palier [MAX_PALIER]. */
    val THRESHOLDS: List<Int> = listOf(2, 5, 8, 12, 16, 20, 25, 30)

    const val MAX_PALIER = 8

    /** Palier qui ouvre l'écran Détail, tout en bas des Statistiques. */
    const val DETAIL_PALIER = 7

    /** Palier correspondant à un nombre de badges gagnés. */
    fun palierFor(badges: Int): Int = THRESHOLDS.count { badges >= it }

    /** Palier atteint : celui des badges, jamais en dessous du plus haut déjà retenu. */
    fun reached(badges: Int, highest: Int): Int = maxOf(palierFor(badges), highest.coerceIn(0, MAX_PALIER))

    /**
     * Palier affiché : 0 (design d'origine) si l'éclat est éteint ; sinon le palier atteint,
     * ou le palier forcé par les outils de test (APK debug).
     */
    fun shown(enabled: Boolean, reached: Int, forced: Int? = null): Int = when {
        !enabled -> 0
        forced != null -> forced.coerceIn(0, MAX_PALIER)
        else -> reached
    }

    /**
     * Annonce d'un nouveau palier (une seule fois) : null si rien de neuf depuis [announced],
     * ou si l'éclat est éteint (pas d'annonce, décision du 17 déc. : le palier est alors noté
     * comme annoncé, sans rattrapage au rallumage, voir [announcedAfter]).
     */
    fun announcement(enabled: Boolean, reached: Int, announced: Int): EclatAnnouncement? {
        if (!enabled || reached <= announced) return null
        val persos = EclatPerso.entries.filter { it.palier in (announced + 1)..reached }
        return EclatAnnouncement(reached, persos)
    }

    /** Palier noté comme annoncé : l'annonce montrée (ou sautée si l'éclat est éteint) vaut pour tout. */
    fun announcedAfter(reached: Int, announced: Int): Int = maxOf(reached, announced)
}

/** Personnalisations débloquées par un palier (incrément 12 : paliers 3 et 6 ; incrément 13 : palier 5). */
enum class EclatPerso(val palier: Int, val label: String) {
    GREETING_STICKER(3, "la gommette de l'accueil"),
    BACKGROUND(5, "le fond du bas de l'accueil"),
    HEADER_TINT(6, "la teinte de l'en-tête"),
    FINALE(8, "l'animation de fin de journée"),
}

/** Fond du bas de l'accueil (ECL-11) : collines (par défaut) ou gommettes semées. */
enum class EclatBackground { HILLS, STICKERS }

/** Animation jouée quand tout est fait pour aujourd'hui (palier 8) ; pluie de gommettes par défaut. */
enum class EclatFinale { STICKERS, HILLS, SUN, NONE }

/** Annonce d'un palier : une ligne dans la popin de badge, ou un bandeau sans popin. */
data class EclatAnnouncement(val palier: Int, val persos: List<EclatPerso>) {
    val title: String get() = TITLE

    /** « Nouveau : vous pouvez choisir … dans Réglages. », ou null s'il n'y a pas de personnalisation. */
    val detail: String?
        get() = when (persos.size) {
            0 -> null
            else -> "Nouveau : vous pouvez choisir ${frenchList(persos.map { it.label })} dans Réglages."
        }

    companion object {
        const val TITLE = "Hokori s'illumine un peu."

        /** « a », « a et b », « a, b et c ». */
        private fun frenchList(items: List<String>): String =
            if (items.size <= 1) items.joinToString() else items.dropLast(1).joinToString(", ") + " et " + items.last()
    }
}

/**
 * Ce que montre un palier (incrément 12). [palier] 0 = design d'origine (éclat éteint compris).
 * Les couleurs qui portent du sens (vert fait, rouge manqué, gris annulé, contours, hachures)
 * ne changent jamais.
 */
data class EclatLook(val palier: Int) {
    val greetingSticker: Boolean get() = palier >= 1
    val tintedHeader: Boolean get() = palier >= 2
    val stickerChoice: Boolean get() = palier >= EclatPerso.GREETING_STICKER.palier
    val hills: Boolean get() = palier >= 3
    val warmBackground: Boolean get() = palier >= 4
    val saturatedStickers: Boolean get() = palier >= 5
    val tintChoice: Boolean get() = palier >= EclatPerso.HEADER_TINT.palier

    /** Choix du fond du bas de l'accueil, collines ou gommettes (ECL-11, palier 5). */
    val backgroundChoice: Boolean get() = palier >= EclatPerso.BACKGROUND.palier

    /** Fond du bas de l'accueil animé en continu, très lentement (ECL-12, palier 5). */
    val animatedBackground: Boolean get() = palier >= 5

    /** Étincelles autour de la gommette cochée (éclat 5, palier 7). */
    val sparks: Boolean get() = palier >= 7

    /** Animation de fin de journée, à choisir dans Réglages (palier 8). */
    val finaleChoice: Boolean get() = palier >= EclatPerso.FINALE.palier

    /**
     * Niveau d'éclat affiché dans Réglages (« Éclat 4 ») : les paliers 1, 2, 4, 5 et 7. Les paliers 3
     * et 6 sont d'abord des personnalisations ; le palier 5 reste un niveau même avec le choix du fond.
     */
    val level: Int get() = (1..palier).count { it in LEVEL_PALIERS }

    /**
     * Ce que le passage de [from] à ce palier fait apparaître : sert à animer seulement
     * l'élément nouveau sur l'accueil (« l'éclat qui arrive »).
     */
    fun arrivalsSince(from: Int): Set<EclatElement> {
        val old = EclatLook(from)
        return buildSet {
            if (greetingSticker && !old.greetingSticker) add(EclatElement.STICKER)
            if (tintedHeader && !old.tintedHeader) add(EclatElement.HEADER)
            if (hills && !old.hills) add(EclatElement.HILLS)
            if ((warmBackground && !old.warmBackground) || (saturatedStickers && !old.saturatedStickers)) add(EclatElement.COLORS)
        }
    }

    companion object {
        val ORIGINAL = EclatLook(0)

        /** Paliers qui comptent comme un niveau d'éclat. */
        val LEVEL_PALIERS = setOf(1, 2, 4, 5, 7)
    }
}

/** Éléments animés à leur arrivée : gommette qui « plop », bande et reflet, collines en vagues, fondu des couleurs. */
enum class EclatElement { STICKER, HEADER, HILLS, COLORS }
