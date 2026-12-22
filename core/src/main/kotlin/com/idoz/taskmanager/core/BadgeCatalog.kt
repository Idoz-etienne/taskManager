package com.idoz.taskmanager.core

/** Famille d'un badge (incrément 11). */
enum class BadgeFamily {
    /** Socle : 12 badges, les mêmes chaque année (S01–S12). */
    YEARLY,

    /** Surprises : réserve de 31 (R01–R31), 12 tirées au sort chaque année. */
    SURPRISE,

    /** Héritage : 8 paliers sur toute la vie de l'app (H01–H08). */
    HERITAGE,
}

/**
 * Un badge du catalogue. [code] : identifiant stocké (S01…) ; [asset] : nom des visuels
 * (assets/badges) ; [how] : critère révélé une fois le badge gagné (« Comment ») ; [text] :
 * texte positif au vouvoiement (validés le 17 déc.) ; [target] : seuil à atteindre.
 */
data class BadgeDef(
    val code: String,
    val family: BadgeFamily,
    val asset: String,
    val name: String,
    val how: String,
    val text: String,
    val target: Int,
)

/** Catalogue des 50 badges (textes validés le 17 déc. 2026). */
object BadgeCatalog {

    /** Nombre de surprises tirées chaque année. */
    const val SURPRISES_PER_YEAR = 12

    private fun s(code: String, asset: String, name: String, how: String, text: String, target: Int) =
        BadgeDef(code, BadgeFamily.YEARLY, "$code-$asset", name, how, text, target)

    private fun r(code: String, asset: String, name: String, how: String, text: String, target: Int) =
        BadgeDef(code, BadgeFamily.SURPRISE, "$code-$asset", name, how, text, target)

    private fun h(code: String, asset: String, name: String, how: String, text: String, target: Int) =
        BadgeDef(code, BadgeFamily.HERITAGE, "$code-$asset", name, how, text, target)

    val yearly: List<BadgeDef> = listOf(
        s("S01", "premier-pas", "Premier pas", "Votre 1re tâche faite de l'année.", "Première tâche de l'année : c'est lancé.", 1),
        s("S02", "c-est-parti", "C'est parti", "10 tâches faites dans l'année.", "Dix tâches déjà. La machine est lancée.", 10),
        s("S03", "sur-la-lancee", "Sur la lancée", "25 tâches faites dans l'année.", "25 tâches cette année. Vous avez trouvé votre rythme.", 25),
        s("S04", "cap-des-50", "Cap des 50", "50 tâches faites dans l'année.", "50 tâches cette année. Un beau cap.", 50),
        s("S05", "centaine", "Centaine", "100 tâches faites dans l'année.", "100 tâches faites cette année. Ça se voit.", 100),
        s("S06", "belle-annee", "Belle année", "150 tâches faites dans l'année.", "150 tâches cette année. Votre intérieur vous dit merci.", 150),
        s("S07", "grande-annee", "Grande année", "200 tâches faites dans l'année.", "200 tâches cette année. Quelle année !", 200),
        s("S08", "journees-bouclees", "Journées bouclées", "10 journées où tout ce qui était prévu est fait.", "Dix journées où tout était fait. Joli rythme.", 10),
        s("S09", "mains-de-fee", "Mains de fée", "50 journées où tout ce qui était prévu est fait.", "Cinquante journées bouclées. Vous avez des mains de fée.", 50),
        s("S10", "tour-complet", "Tour complet", "8 tâches récurrentes différentes faites dans l'année.", "Huit tâches différentes cette année : vous avez fait le tour.", 8),
        s("S11", "retour-au-nid", "Retour au nid", "Une tâche faite après une absence.", "De retour, et déjà une tâche de faite.", 1),
        s("S12", "quatre-saisons", "Quatre saisons", "Au moins une tâche faite à chaque saison : hiver, printemps, été et automne.", "Une tâche à chaque saison : vous étiez là toute l'année.", 4),
    )

    val surprises: List<BadgeDef> = listOf(
        r("R01", "rebond", "Rebond", "Une tâche faite dans les 2 jours après un oubli.", "Vous avez repris sans attendre.", 1),
        r("R02", "sur-le-fil", "Sur le fil", "5 créneaux faits le dernier jour.", "Juste à temps, c'est toujours dans les temps.", 5),
        r("R03", "anticipation", "Anticipation", "10 tâches faites avant leur date.", "Dix tâches faites en avance. Vous avez une longueur d'avance.", 10),
        r("R04", "planificateur", "Planificateur", "Le jour d'un créneau choisi 10 fois.", "Dix fois, vous avez choisi votre jour. Bien organisé.", 10),
        r("R05", "deja-fait", "Déjà fait !", "5 tâches cochées après coup : « Déjà faite » ou un jour passé du calendrier.", "Cinq fois, c'était déjà fait. Rien ne vous échappe.", 5),
        r("R06", "heros-du-quotidien", "Héros du quotidien", "5 tâches faites le même jour.", "Cinq tâches dans la même journée. Une vraie journée de héros du quotidien !", 5),
        r("R07", "semaines-pleines", "Semaines pleines", "5 semaines où tout ce qui était prévu est fait.", "Cinq semaines où tout était fait. De belles semaines.", 5),
        r("R08", "fidele", "Fidèle", "La même tâche hebdomadaire faite 26 fois.", "La même tâche, 26 fois cette année. Une vraie habitude.", 26),
        r("R09", "leve-tot", "Lève-tôt", "15 tâches faites avant 9 h.", "15 tâches faites avant 9 h. Le matin vous réussit.", 15),
        r("R10", "collectionneur", "Collectionneur", "Une tâche de chacune des 8 formes faite.", "Une tâche de chaque forme. La collection est complète.", 8),
        r("R11", "premier-du-mois", "Premier du mois", "Une tâche faite un 1er du mois, 4 fois.", "Quatre mois commencés par une tâche faite.", 4),
        r("R12", "week-end-actif", "Week-end actif", "20 tâches faites un samedi ou un dimanche.", "20 tâches le week-end. Le week-end aussi, ça avance.", 20),
        r("R13", "oiseau-de-nuit", "Oiseau de nuit", "20 tâches faites après 20 h.", "20 tâches faites le soir. La soirée vous va bien.", 20),
        r("R14", "pause-de-midi", "Pause de midi", "20 tâches faites entre 12 h et 14 h.", "20 tâches glissées entre midi et deux.", 20),
        r("R15", "lundi-plein-d-elan", "Lundi plein d'élan", "Une tâche faite un lundi, 15 fois.", "15 lundis lancés par une tâche faite.", 15),
        r("R16", "menage-de-printemps", "Ménage de printemps", "30 tâches faites entre le 20 mars et le 20 juin.", "30 tâches au printemps. La maison respire.", 30),
        r("R17", "ete-tranquille", "Été tranquille", "10 tâches faites en juillet et août.", "Dix tâches en plein été. Tranquille, mais fait.", 10),
        r("R18", "fetes-rangees", "Fêtes rangées", "3 tâches faites entre le 20 et le 31 décembre.", "Trois tâches pendant les fêtes. Tout est prêt.", 3),
        r("R19", "marathon", "Marathon", "30 tâches faites dans un même mois.", "30 tâches dans le même mois. Un vrai marathon.", 30),
        r("R20", "semaine-de-legende", "Semaine de légende", "10 tâches faites dans une même semaine.", "Dix tâches dans la même semaine. Une semaine de légende.", 10),
        r("R21", "mois-actifs", "Mois actifs", "6 mois avec au moins 10 tâches faites.", "Six mois à 10 tâches ou plus. Vous tenez la distance.", 6),
        r("R22", "ponctuel", "Ponctuel", "10 tâches à date ferme faites le jour prévu.", "Dix rendez-vous tenus pile le bon jour.", 10),
        r("R23", "mieux-vaut-tard", "Mieux vaut tard", "5 tâches à date flexible faites après un décalage.", "Cinq tâches menées au bout, à votre rythme.", 5),
        r("R24", "arc-en-ciel", "Arc-en-ciel", "Des tâches des 8 couleurs faites dans une même semaine.", "Les huit couleurs dans la même semaine. Un vrai arc-en-ciel.", 8),
        r("R25", "duo", "Duo", "2 tâches différentes faites le même jour, 20 fois.", "20 journées à deux tâches. Un beau duo.", 20),
        r("R26", "mois-boucle", "Mois bouclé", "Toutes les tâches mensuelles faites dans un même mois, 3 fois.", "Trois mois où toutes les tâches mensuelles sont faites.", 3),
        r("R27", "vieille-amie", "Vieille amie", "Votre plus ancienne tâche faite 20 fois dans l'année.", "Votre plus ancienne tâche, 20 fois cette année. Une vieille amie.", 20),
        r("R28", "nouvelle-habitude", "Nouvelle habitude", "Une tâche créée cette année faite 5 fois.", "Une nouvelle tâche, déjà faite 5 fois. L'habitude est prise.", 5),
        r("R29", "toujours-de-retour", "Toujours de retour", "Une tâche faite au retour de 3 absences.", "Trois absences, et à chaque retour vous reprenez.", 3),
        r("R30", "joyeux-anniversaire", "Joyeux anniversaire", "Une tâche faite le jour anniversaire de vos débuts, ou après.", "Hokori fête un an de plus avec vous.", 1),
        // Ajouté le 22 déc. (point « tâches rattrapées ») ; texte : clin d'œil à Retour vers le futur.
        r("R31", "jamais-trop-tard", "Jamais trop tard", "5 tâches rattrapées dans l'année.", "Un petit retour vers le passé, et vous voilà de retour vers le futur.", 5),
    )

    val heritage: List<BadgeDef> = listOf(
        h("H01", "100-taches", "Cent", "100 tâches depuis vos débuts.", "100 tâches depuis vos débuts. Vos premières étoiles.", 100),
        h("H02", "1-an", "Premier anniversaire", "1 an avec Hokori.", "Un an avec Hokori. Merci de votre fidélité.", 1),
        h("H03", "300-taches", "Trois cents", "300 tâches depuis vos débuts.", "300 tâches. Le ciel s'allume.", 300),
        h("H04", "2-ans", "Deux ans", "2 ans avec Hokori.", "Deux ans ensemble. Vos habitudes ont pris racine.", 2),
        h("H05", "600-taches", "Six cents", "600 tâches depuis vos débuts.", "600 tâches. Votre ciel se remplit d'étoiles.", 600),
        h("H06", "1000-taches", "Mille", "1 000 tâches depuis vos débuts.", "1 000 tâches depuis vos débuts. Une vraie voie lactée.", 1000),
        h("H07", "5-ans", "Cinq ans", "5 ans avec Hokori.", "Cinq ans avec Hokori. Un bel anniversaire.", 5),
        h("H08", "2000-taches", "Deux mille", "2 000 tâches depuis vos débuts.", "2 000 tâches ! Que dire :o", 2000),
    )

    val all: List<BadgeDef> = yearly + surprises + heritage

    private val byCode = all.associateBy { it.code }

    operator fun get(code: String): BadgeDef = byCode.getValue(code)

    fun find(code: String): BadgeDef? = byCode[code]

    /** Badges Héritage liés au temps (anniversaires d'usage) plutôt qu'au nombre de tâches. */
    val ANNIVERSARIES = setOf("H02", "H04", "H07")
}
