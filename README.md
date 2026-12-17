# Hokori

Application Android hors ligne pour suivre des tâches récurrentes (ménage, administratif…).

*Hokori* (誇り / 埃) veut dire à la fois « fierté » et « poussière » en japonais : la poussière, c'est la tâche ; la fierté, c'est de l'avoir faite.

## Fonctionnalités livrées

Version actuelle : **0.12.0** (MVP complet, prise d'avance, incréments 7 à 12 : ergonomie, catégories, Motivation A, formulaire, badges, éclat ; découpage en user stories). Historique des versions : [CHANGELOG.md](CHANGELOG.md).

### Incrément 1 : squelette (0.1.0)

- Créer une tâche à date fixe (nom obligatoire), avec une gommette forme × couleur attribuée automatiquement.
- Voir la semaine (lundi → dimanche) avec les gommettes sous chaque jour, naviguer d'une semaine à l'autre.
- Liste « À faire aujourd'hui » ; un swipe vers la droite marque la tâche faite (gommette verte), « Annuler » pendant quelques secondes.

### Incrément 2 : récurrence et créneaux (0.2.0)

- **Récurrence** (US-03) : aucune, chaque semaine, toutes les N semaines (2 à 52), chaque mois à la même date (le 31 → dernier jour des mois courts), chaque mois le Nᵉ jour de semaine (un 5ᵉ devient « le dernier »).
- **Créneau** (US-04) : période début → fin, combinable avec la récurrence ; par défaut la semaine lundi → dimanche. Un créneau ne peut pas être plus long que l'écart entre deux occurrences.
- **Affichage d'un créneau** (US-14) : gommette sur chaque jour de la période, « Il vous reste X j » dans la liste du jour (aujourd'hui compris).
- **Jour fixé** (US-15) : toucher un jour de la semaine › « Fixer ce jour » ; la gommette ne reste que ce jour-là, avec un contour noir. Valable pour cette période seulement ; « Retirer le jour fixé » l'annule. Avant le jour fixé, la tâche n'apparaît pas dans « À faire aujourd'hui ».
- **Mes tâches** (US-08) : menu ☰ › Tâches, recherche (sans tenir compte des accents) et filtres Toutes / Créneaux / Dates fixes / Ponctuelles.
- **Modifier** (US-09) : le nom change partout ; la planification ne change que les occurrences à venir non faites (une période en cours déjà faite n'est pas recréée).
- **Supprimer** (US-10) : les occurrences à venir disparaissent, l'historique reste, la gommette redevient libre.
- **Exporter** (US-34) : menu ☰ › Réglages › Sauvegarde › Exporter (depuis la 0.12.0), fichier JSON versionné (`formatVersion`) enregistré via le sélecteur de fichiers Android.

### Incrément 3 : retard et décalage (0.3.0)

- **Date ferme / flexible** (US-05) : interrupteur « Date ferme » dans le formulaire, visible seulement pour une date fixe ; flexible par défaut (les tâches existantes le deviennent à la mise à jour).
- **Mise à jour quotidienne** (US-19) : à chaque ouverture de l'app et au passage de minuit (vérifié chaque minute pendant que l'app est ouverte). Après plusieurs jours sans ouvrir l'app, le rattrapage donne le même résultat que des passages quotidiens.
- **Décalage automatique** (US-20) : une date flexible non faite glisse au lendemain, 2 fois au plus, puis est manquée le jour suivant la 2ᵉ date décalée. Chaque jour quitté garde une gommette **fantôme** (contour pointillé, sans remplissage). Un décalage qui atteindrait l'occurrence suivante n'a pas lieu : l'occurrence est manquée. Dans « À faire aujourd'hui » : « Décalée du … » (« · dernier jour » au 2ᵉ décalage).
- **Date ferme manquée** (US-21) : rouge dès le lendemain, sans décalage.
- **Créneau en retard** (US-22) : après sa période, gommette pleine + contour pointillé, affichée sur aujourd'hui seulement (le pointillé remplace le contour noir d'un jour fixé), en tête de « À faire aujourd'hui ». Manqué au début de l'occurrence suivante ; un créneau ponctuel est manqué 7 jours après sa fin. Un créneau n'est jamais décalé.
- **Liste du jour** (US-11) : retards et dates décalées en tête de liste ; un swipe les marque faits (gommette verte sur la date actuelle ou la période du créneau).
- Supprimer une tâche efface aussi ses occurrences en retard.
- **Mes tâches** : bouton « + Nouvelle tâche » en haut de l'écran (second point d'entrée vers la création, retour à la liste après l'enregistrement).
- Base v3 (migration v2 → v3) ; l'export JSON gagne les clés `firm` et `shifts` (format inchangé : `formatVersion` 1).

### Incrément 4 : notifications (0.4.0)

- **Rappel quotidien** (US-23) : une notification par jour au plus, seulement s'il y a au moins une tâche dans « À faire aujourd'hui » (tâches du jour, dates décalées, créneaux en retard) : « 2 tâches aujourd'hui · Balai, Lessive ». Rien les jours sans tâche ; le rappel de la veille est retiré. Un appui ouvre l'accueil sur la semaine du jour et sa liste, quel que soit l'écran ouvert.
- **Heure du rappel** (US-24) : celle de l'alarme du réveil si une alarme est programmée ce jour-là, sinon **9 h 30**. Android ne donne que la *prochaine* alarme (`AlarmManager.getNextAlarmClock`) : l'app recalcule à chaque changement d'alarme. Une appli réveil qui ne déclare pas ses alarmes à Android n'est pas vue (rappel à 9 h 30).
- **Robustesse** : rappel reprogrammé au redémarrage du téléphone, à la mise à jour de l'app, au changement d'heure ou de fuseau et à chaque ouverture de l'app. Un rappel manqué (téléphone éteint à l'heure prévue) est envoyé au redémarrage s'il est encore le même jour. Alarme exacte, autorisée en veille (Doze).
- **Notification de décalage** (US-25) : quand une date flexible glisse au lendemain, « « Arroser » décalée · Pas faite le mardi 15 décembre : reportée à aujourd'hui (mercredi 16 décembre). » (« Dernier report possible » au 2ᵉ décalage). Canal discret (sans son). Envoyée au passage du rappel ou à l'ouverture de l'app, selon ce qui vient en premier ; un rattrapage de plusieurs jours n'envoie que l'état final, et rien si l'occurrence est déjà manquée.
- **« Déjà faite »** : bouton de la notification de décalage ; l'occurrence est faite **à sa date d'origine** (le fantôme redevient une gommette verte, plus de décalage). Marche aussi si l'occurrence est entre-temps devenue manquée. Cocher la tâche dans l'app retire la notification.
- **Notifications coupées** : bandeau « Notifications coupées : pas de rappel du jour » sur l'accueil, bouton « Activer » (demande Android 13+, sinon réglages de l'app). Aucune demande n'est faite au démarrage.
- Permissions ajoutées : notifications, démarrage du téléphone, alarmes exactes (`USE_EXACT_ALARM`, accordée d'office ; réservée par Google Play aux applis réveil/agenda, sans objet pour une app installée hors Play Store).

### Incrément 5 : absences (0.5.0)

- **Faisable hors domicile** (US-06) : interrupteur dans le formulaire de tâche, « non » par défaut (les tâches existantes le restent à la mise à jour). Une tâche faisable hors domicile n'est jamais touchée par une absence.
- **Absences** (US-26) : menu ☰ › Absences. Nom (facultatif, « Absence » par défaut) et dates choisies sur le calendrier. Liste des absences en cours et des 30 prochains jours, « Plus tard : N absences » pour les suivantes, jamais les absences passées. Toucher une absence pour la modifier, ✕ pour la supprimer.
- **Hachures** (US-27) : les jours d'absence sont hachurés dans la semaine ; directions en rotation dans l'ordre de création (/ puis \ puis _ puis |), rappelées dans la liste des absences et dans le détail du jour.
- **Créneau en partie couvert** (US-28) : réduit aux jours libres (ex. lun.–mer., absent lun. et mar. → mercredi) ; ses gommettes disparaissent des jours d'absence. Si son jour fixé tombe dans l'absence : conflit « jour libre avant / après ».
- **Règle générale** (US-29), tâches « domicile uniquement » : si l'occurrence suivante commence au plus 7 jours après la fin de l'absence, l'occurrence est **annulée** (gommette grise ; un créneau annulé n'a qu'une gommette, sur son premier jour). Sinon : conflit « avant / après l'absence », sans suppression. Ex. : balai hebdomadaire annulé, tâche mensuelle à arbitrer.
- **Dates précises** (US-30) : date flexible ponctuelle → avant / après ; date ferme (récurrente ou non) → avant / après / annulée / manquée.
- **Conflits à arbitrer** (US-31) : écran ouvert automatiquement quand une nouvelle absence en crée ; sinon bandeau « N conflits à arbitrer » sur l'accueil, badge sur ☰, entrée de menu et lien sur l'absence. Un choix pré-coché par conflit, « Valider tous les choix » applique tout. Une option impossible est grisée ; la toucher explique pourquoi (ex. « Après » qui atteindrait l'occurrence suivante). Les conflits sont aussi détectés à la création ou à la modification d'une tâche.
- **Choix par défaut automatique** (US-32) : un conflit non tranché reçoit son choix pré-coché à la date de l'occurrence (ou à la date « avant », si c'est elle le choix par défaut), avec rattrapage si l'app n'a pas été ouverte.
- **Modifier ou supprimer une absence** : les occurrences qu'elle touchait reviennent à leur état d'origine, puis les absences restantes leur sont réappliquées ; les conflits encore pertinents sont reproposés. Les décisions liées aux autres absences ne bougent pas.
- **Notifications** (US-33) : pendant une absence, le rappel du jour ne parle que des tâches faisables hors domicile (aucun rappel s'il n'y en a pas). Le **premier jour** de l'absence, le rappel est remplacé par « Bonne absence ! « Vacances » jusqu'au … : les tâches de la maison sont en pause. » (envoyé même sans tâche). ~~Notification « N conflits à arbitrer »~~ : supprimée en 0.7.0 (US-40).
- **Décalage et absence** : une date flexible « domicile uniquement » n'est jamais décalée dans une absence ; elle est manquée.
- **Sélecteur de plage** (demande du 10 déc.) : pour un créneau comme pour une absence, calendrier mensuel où l'on touche le premier jour puis le dernier ; la plage est surlignée. Pour un créneau, la plage définit la 1ʳᵉ occurrence, la récurrence la répète.
- Pendant une absence, la liste du jour ne garde que les tâches faisables hors domicile ; on ne peut pas fixer un jour d'absence dans un créneau « domicile uniquement ».
- Base v4 (migration v3 → v4 : table `absence`, colonnes `away_ok`, `away_action`, état d'origine des occurrences adaptées). L'export JSON gagne `absences`, `awayOk`, `awayAction` et `origin` (`formatVersion` inchangé : 1).

### Incrément 6 : confort et sauvegarde (0.6.0)

- **Vue mois** (US-16) : bascule **Semaine / Mois** sous l'accueil. Grille du lundi au dimanche, en semaines complètes ; les jours des mois voisins sont estompés (date gris clair, gommettes en transparence). 3 gommettes par jour au plus, puis « +N ». Mêmes codes que la semaine (statuts, contours, fantômes, hachures d'absence). Toucher un jour ouvre son détail (fixer un jour, modifier la tâche). « ‹ › » changent de mois, « Aujourd'hui » revient au mois du jour. La liste « À faire aujourd'hui » reste sous le calendrier.
- **Message d'accueil** (US-17) : « Bonjour Camille, » suivi d'un message tiré d'une liste fixe de 14 messages positifs. Le message ne dépend que de la date (stable dans la journée) et n'est jamais le même deux jours de suite ; tous les messages passent une fois par cycle de 14 jours.
- **Réglages** (menu ☰ › Réglages) : prénom affiché dans l'accueil (30 caractères au plus) ; vide = « Bonjour, ».
- **Choisir sa gommette** (US-07) : dans le formulaire de tâche (création et modification), « Changer » ouvre les 64 gommettes forme × couleur ; celles déjà prises par une autre tâche active sont estompées et inactives. Si les 64 sont prises, toutes sont permises (doublon signalé, comme l'attribution automatique). Sans choix, la gommette est attribuée automatiquement comme avant.
- **Bouton +** (US-18) : propose **Nouvelle tâche** ou **Nouvelle absence**, pré-remplies sur la période affichée. Tâche : aujourd'hui si la semaine ou le mois affiché le contient, sinon son premier jour (jamais dans le passé depuis 0.6.1). Absence : même début (jamais dans le passé), jusqu'au dimanche depuis la vue semaine, un seul jour depuis la vue mois. « Nouvelle absence » ouvre l'écran Absences sur le formulaire pré-rempli.
- **Restaurer** (US-35) : menu ☰ › Réglages › Sauvegarde › **Importer une sauvegarde**. Le fichier est vérifié entièrement avant toute modification ; un fichier invalide (pas du JSON, pas une sauvegarde Hokori, version plus récente, valeur inconnue, occurrence sans tâche…) est refusé avec la raison, sans rien changer. Un fichier valide affiche son contenu (N tâches, N absences) et **remplace toutes les données** après confirmation. Les exports des versions précédentes (0.2.0 et suivantes) sont acceptés. Après l'import, les statuts sont remis au jour courant (décalages, manquées, conflits échus) et le rappel du jour est recalculé.
- Pas de changement de schéma de base (reste v4) ni du format d'export (`formatVersion` 1).

### Correctif 0.6.1 : pas de tâche dans le passé

- **Sélecteurs de date** : depuis la 0.10.0, les jours passés du mois sont en gris clair mais touchables (début d'un créneau en cours) ; une date seule passée est refusée.
- **Règle** (`TaskRules.validateNotPast`, vérifiée aussi à l'enregistrement) : une date fixe doit être aujourd'hui ou plus tard ; un créneau ne doit pas être déjà terminé. Le créneau en cours reste permis (ex. la semaine proposée par défaut, du lundi déjà passé au dimanche). Message d'erreur sous le formulaire, bouton « Enregistrer » inactif.
- **Modification d'une tâche ancienne** : ses dates d'origine, même passées, restent acceptées telles quelles (on peut la renommer ou changer sa récurrence sans toucher à sa date) ; toute autre date passée est refusée. Dans le sélecteur, la date d'origine reste sélectionnable.
- **Valeurs proposées** : le bouton + depuis une semaine ou un mois passé propose aujourd'hui ; passer de « Créneau » à « Date fixe » ne reprend pas le lundi passé mais aujourd'hui ; passer en créneau depuis une date d'origine passée propose la semaine en cours.
- Inchangé : le jour fixé dans un créneau (US-15) et les absences refusaient déjà le passé. L'import d'une sauvegarde n'est pas concerné (il restaure l'historique tel quel).

### 0.6.2 : prendre de l'avance (US-36)

- **Marquer faite en avance** : toucher un jour du calendrier (semaine ou mois) ouvre sa fenêtre ; à côté de « Fixer ce jour » et « Modifier la tâche », un bouton **Marquer faite** coche l'occurrence, avec « Annuler » quelques secondes.
- Règles (choix du 11 déc.) : **seule la prochaine occurrence à faire** d'une tâche se coche, et **7 jours à l'avance au plus** (premier jour pour un créneau). Un créneau en retard passe avant : tant qu'il est à faire, la fois suivante ne se coche pas. Les occurrences annulées ou manquées ne comptent pas. Une occurrence déjà due (aujourd'hui, en retard) se coche aussi depuis cette fenêtre.
- Cochée en avance, l'occurrence est verte sur son jour prévu, sort du « À faire aujourd'hui » et du rappel, n'est ni décalée ni manquée ; un **conflit d'absence en attente** sur elle disparaît.
- **Corriger une erreur** : seulement avec « Annuler », proposé quelques secondes juste après avoir coché (décision du 11 déc. : pas de bouton « Remettre à faire »). L'occurrence redevient à faire et les absences lui sont réappliquées : un conflit revient s'il y a lieu.
- Fixer le jour d'un créneau ne change pas. Pas de changement de schéma de base (reste v4) ni du format d'export.

### Incrément 7 : ergonomie (0.7.0)

- **US-37 Ordre d'affichage** : dans chaque jour du calendrier (semaine, mois, fenêtre du jour) et dans « À faire aujourd'hui », les tâches **en retard** (créneau en retard, date décalée) d'abord, puis **à faire**, puis **faites**, puis manquées et annulées ; à rang égal, ordre de création.
- **US-38 La journée commence à 4 h** (`core` `AppDay`) : entre 0 h et 3 h 59, l'app est encore la veille pour tout (liste du jour, calendrier, cocher, retards, décalages, manquées, prise d'avance, rappel quotidien). Une alarme du réveil avant 4 h est ignorée pour le rappel (9 h 30). Scénarios de test détaillés : [docs/scenarios-frontiere-4h.md](docs/scenarios-frontiere-4h.md).
- **US-39 Heure de réalisation** : l'heure à laquelle une tâche est cochée (`done_at`, déjà présent en base et dans l'export) est maintenant l'heure **de l'app** (simulable). Rien n'est affiché pour l'instant ; elle servira à adapter les rappels.
- **US-40 Plus de notification de conflit** : un conflit naît toujours dans l'app (bandeau et écran « Conflits à arbitrer » inchangés) ; le canal « Absences » est supprimé.
- **US-41 Hachures d'absence** : la lettre du jour n'est plus hachurée ; les hachures descendent jusqu'en bas du bloc semaine, quel que soit le nombre de gommettes des autres jours.
- **US-42 Absences repliées pendant la saisie** : dès que le formulaire est utilisé (nom, dates, modification, bouton +), la liste des absences se replie en une ligne ; elle revient à l'enregistrement ou à l'annulation (nouveau bouton « Annuler la saisie »). Depuis la 0.8.1 : par le menu, l'écran montre un bouton **Nouvelle absence** qui ouvre le formulaire (et revient après Ajouter ou Annuler) ; depuis le bouton + de l'accueil, le formulaire est ouvert, curseur dans le nom ; Annuler ferme le clavier.
- **US-43 Glisser sur le calendrier** : vers la gauche, semaine (ou mois) suivante ; vers la droite, précédente. Seulement sur la zone calendrier ; un toucher reste un toucher de jour.
- **US-44 Notifications par tâche** : le rappel du jour devient un résumé (« 3 tâches aujourd'hui ») plus une notification par tâche, groupées. Boutons **Fait**, **Décaler** (date flexible du jour seulement, si un décalage est encore permis : 2 au plus, jamais sur l'occurrence suivante ni dans une absence ; il compte dans la limite) et **Déjà faite** (tâche décalée). La notification de décalage est celle de la tâche.
- **US-45 Légende des absences** : sous le calendrier, les absences de la période affichée avec leurs hachures ; bouton **Masquer**, et l'app s'en souvient.
- **0.7.1** : sur l'écran Absences, le formulaire « Nouvelle absence » est **tout en haut**, au-dessus de l'explication et de la liste, pour rester visible clavier ouvert ; une modification lancée depuis la liste remonte au formulaire.
- Outils de test : l'**heure** de l'app se règle (voir plus bas). Pas de changement de schéma de base (reste v4) ni du format d'export.

### Incrément 8 : catégories (0.8.0)

Besoin : vérifier d'un coup d'œil qu'aucune tâche n'est oubliée (ex. ménage pièce par pièce). Change le cahier des charges initial, qui excluait les catégories (décision du 16 déc.).

- **US-46 Gérer les catégories** : menu › **Catégories** : créer, renommer, changer la forme, supprimer. Chaque catégorie affiche son nombre de tâches.
- **US-47 Nom et forme** : une catégorie a un nom (30 caractères au plus, **pas de doublon**, sans tenir compte de la casse, des accents ni des espaces en trop) et une forme de gommette. Forme proposée : la première qu'aucune autre catégorie n'utilise ; au-delà de 8 catégories, la moins utilisée.
- **US-48 Catégorie facultative dans le formulaire** : « Aucune », une catégorie existante, ou une nouvelle catégorie créée sans quitter le formulaire avec le bouton **+** placé au début (aussitôt choisie). Depuis la 0.8.1, les puces tiennent sur 2 lignes au plus et défilent vers la droite.
- **US-49 Forme de la catégorie** : une tâche prend la forme de sa catégorie (couleur gardée si le couple est libre, sinon une couleur libre de cette forme). Choisir une autre gommette reste possible : la forme est alors « changée à la main ». Changer la forme d'une catégorie met à jour ses tâches, **sauf** celles changées à la main.
- **US-50 Mes tâches par catégorie** : sections par catégorie (ordre alphabétique, avec le nombre de tâches) puis « Sans catégorie », et filtre par catégorie (Toutes catégories, chaque catégorie, Sans catégorie). Sans aucune catégorie, l'écran est inchangé.
- **US-51 Supprimer une catégorie** : ses tâches passent « Sans catégorie » et gardent leur gommette.
- **US-52 Export / import** : clés `categories` (racine), `categoryId` et `shapeCustom` (tâche). Un ancien export (sans catégories, version 1) reste importable. Format en **version 2** depuis la 0.8.1 : une app plus ancienne refuse le fichier au lieu de perdre les catégories sans prévenir.
- Menu ☰ uniformisé sans « Mes » (décision du 16 déc.) : Tâches, Catégories, Absences, Sauvegarde, Réglages (Conflits à arbitrer en tête s'il y en a). Le titre de l'écran reste « Mes tâches ».
- Base **v5** (migration v4 → v5 : table `category`, colonnes `task.category_id` et `task.shape_custom` ; les tâches existantes sont « Sans catégorie »).

### Incrément 9 : Motivation A (0.9.0)

Issu de la recherche sur la motivation : du retour positif, centré sur les tâches, jamais de reproche.

- **US-53 Écran Statistiques** : menu › **Statistiques**. Chiffre héros (tâches faites depuis le début), compteurs **cette semaine / ce mois-ci / cette année**. Une tâche compte le jour où elle a été faite (journée de l'app, qui commence à 4 h), y compris cochée en avance ; sans heure connue (ancienne sauvegarde), la date de l'occurrence. Les tâches supprimées restent comptées.
- **US-54 Barres des 8 dernières semaines** : tâches faites seulement, hauteur relative à la meilleure semaine, semaine vide neutre. **A/B** : variante A, la part de la semaine passée en absence est hachurée au pied de la colonne (légende « Jours d'absence ») ; variante B, les absences ne sont pas montrées. Bascule dans les Outils de test, A par défaut.
- **US-55 Par catégorie et top 3** : tâches faites par catégorie actuelle de la tâche (avec sa forme ; « Sans catégorie » en dernier à égalité ; section masquée sans catégorie) ; les 3 tâches actives les plus faites, avec leur gommette.
- **US-56 Moment préféré** : matin (4 h–12 h), midi (12 h–14 h), après-midi (14 h–18 h) ou soir (18 h–4 h), d'après l'heure de réalisation enregistrée depuis la 0.7.0. Affiché à partir de 20 tâches faites avec heure ; avant, « Encore N tâches faites… ». À égalité, le plus tôt.
- **US-57 Message d'accueil selon le jour** : par priorité, retour d'absence (les 3 jours qui suivent la fin d'une absence), retard (créneau dépassé ou date flexible décalée à faire aujourd'hui), 1er du mois, lundi ; sinon la liste habituelle. 20 messages validés le 16 déc., tirés comme avant : stables dans la journée, jamais le même deux jours de suite dans une famille.
- **US-58 Message après une tâche faite** : la confirmation (swipe ou fenêtre du jour) devient « « Balai » faite. » suivi d'un des 6 messages « tâche faite », à la suite.
- **US-59 Hachures droites resserrées** : horizontales et verticales espacées de 5 dp, l'écart réel des diagonales (7 dp / √2), pour une densité égale dans les 4 directions.
- **US-60 Pointillés de la vue mois** : points ronds gris clair au lieu de tirets noirs ou de la couleur de la tâche (créneau en retard : gommette pleine + points ; fantôme : points seuls). La vue semaine est inchangée.
- Outils de test : bascule A/B, **Générer un historique** (60 tâches faites sur 10 semaines). Pas de changement de base (v5) ni d'export.

### Incrément 10 : formulaire date / créneau (0.10.0)

D'après les maquettes validées le 17 déc. (variante A).

- **US-61 Date ou créneau au calendrier** : le calendrier est dans le formulaire. Touchez **1 jour** pour une date fixe, **2 jours** pour un créneau (premier et dernier, dans n'importe quel ordre) ; un 3ᵉ toucher recommence, retoucher la date seule la désélectionne, lien **Effacer**. La 1ʳᵉ date reste choisie quand on change de mois. Jours passés en gris clair : ceux du mois en cours restent touchables pour commencer un **créneau en cours** (règle gardée le 17 déc.), mais une **date seule passée est refusée** (message, Enregistrer gris) ; mois précédents fermés, sauf la date d'origine d'une tâche modifiée. Aujourd'hui cerclé. Mensuel à partir du 29 : « Le 31 du mois (ou le dernier jour) ». Une nouvelle tâche s'ouvre **sans date** (décision du 17 déc.) : Répétition et Faisable hors domicile grisés, Date ferme masquée (affichée seulement pour une date fixe), Enregistrer gris. Le bouton + ouvre le calendrier sur le mois de la période affichée. Résumé : « Date fixe : jeudi 24 décembre », « Créneau : du lundi 21 au mercredi 30 déc. · 10 jours ».
- **US-62 Répétition en onglets** : Aucune / Semaines / Mois. Semaines : compteur « Chaque semaine » à « Toutes les 52 semaines ». Mois : « Le 24 du mois » ou « Le 4e jeudi ». Un rythme impossible pour la longueur du créneau est expliqué et bloque l'enregistrement (« − » bloqué au minimum de semaines).
- **US-63 3 prochaines occurrences** : lien « Afficher les 3 prochaines occurrences » sous le résumé, avec une répétition (sans tenir compte des absences).
- **US-64 Absences dans le calendrier** : jours hachurés et légende « Absence prévue (26–29 déc.) » (devenue une astuce en 0.11.0). Une date fixe dans une absence, ou un créneau entièrement dans des absences, coche **Faisable hors domicile** d'office ; l'interrupteur est verrouillé et un toucher affiche « Impossible de décocher… ».
- **Choix de la PR 20 tranchés** : une tâche compte pour son **jour prévu** dans les statistiques (date fixe : cochée en avance, elle compte pour le jour à venir ; **créneau : jour où il a été fait**) ; accueil par priorité **retour d'absence › 1er du mois › lundi › retard**, « Bon retour » à la **1re ouverture après l'absence** (toute cette journée) ; petit mot après une tâche **tiré au hasard**, sans le nom de la tâche ; « Moins de poussière, plus de fierté ? » et « Vous en faites déjà beaucoup, ça compte. » et « Pas besoin de perfection, juste de régularité. » remplacent trois anciens messages (genrés ou avec « bravo ») ; **points ronds gris clair aussi en vue semaine** (et dans la liste du jour).
- Statistiques : variante A gardée (absences hachurées), bascule A/B retirée. Absences : le texte « hachures / » à côté de la croix est retiré, l'échantillon reste.
- Outils de test : **Générer un historique** crée 100 tâches (≈ 70 faites dont certaines après 1 ou 2 décalages, ≈ 25 manquées, 5 en retard aujourd'hui). Base inchangée (v5), export inchangé.

### Incrément 11 : badges (0.11.0)

D'après les maquettes, décisions et textes validés le 17 déc.

- **BAD-01 Moteur** (`core` `BadgeEngine`, `BadgeCatalog`) : 50 badges (12 « Chaque année » S01–S12, 30 surprises R01–R30, 8 Héritage H01–H08). Jour **prévu** pour les périodes, heure réelle pour R09/R13/R14, jour réel pour R02 ; journée « tout est fait » = au moins 1 tâche prévue ce jour, toutes faites ; semaine pleine lundi–dimanche ; « avant 9 h » = 4 h–9 h, « après 20 h » = 20 h–4 h. Un badge gagné ne se perd jamais.
- **BAD-02 Tirage** : 12 surprises tirées à la 1re ouverture de l'année parmi celles **gagnables sur une année complète** avec les tâches actives, quel que soit le temps restant (série 2026 normale) ; moins s'il n'y en a pas assez ; à partir de septembre, une surprise devenue impossible est remplacée sans bruit.
- **BAD-03 Stockage et sauvegarde** : base v6 (tables `badge`, `badge_draw`), export **format 3** (badges, tirages, date de début = création de la plus ancienne tâche). Une sauvegarde plus ancienne s'importe : badges recalculés.
- **BAD-04 Galerie** (menu › Badges, après Statistiques), **BAD-05 Fiche**, **BAD-06 Popin** juste après la coche ou à l'ouverture suivante, **BAD-07 Animations** (visuels WebP rendus des SVG validés par `tools/badges/`, coupées si « supprimer les animations »), **BAD-08 Outils de test** : débloquer, effacer, refaire le tirage.
- **FORM-01** : toucher hors du champ « Nom » ferme le clavier. **FORM-02** : zone sous le calendrier : astuce (une autre à chaque ouverture), hachures expliquées si le mois a une absence, erreur de date en rouge avec la date fautive cerclée.

### Incrément 12 : éclat et personnalisations (0.12.0)

D'après les choix et la maquette validés le 17 déc.

- **ECL-01 Paliers** (`core` `Eclat`) : palier calculé sur les badges gagnés cumulés (toutes années + Héritage) : 2 / 5 / 8 / 12 / 16 / 20 badges → paliers 1 à 6. Le palier retenu **ne redescend jamais** (seul « Effacer tous les badges » des Outils de test le remet à zéro).
- **ECL-02** palier 1 : gommette cochée en style sticker (liseré blanc, ombre, inclinée) devant « Bonjour », rond rose par défaut. **ECL-03** palier 2 : bande d'en-tête teintée pleine largeur jusqu'en haut de l'écran (accueil seulement), lavande par défaut. **ECL-04** palier 3 : collines pastel en bas de l'accueil ; palier 4 : fond chaud #FCF8EF partout. **ECL-05** palier 5 : pastels plus saturés sur toutes les gommettes (badges inchangés).
- **ECL-06** palier 3 : choisir la gommette de l'accueil (8 formes × 8 couleurs) ; **ECL-07** palier 6 : choisir la teinte de l'en-tête. Dans **Réglages › Éclat**, qui affiche aussi le niveau (« Éclat N · N badges ») ; rien n'est dit des paliers suivants.
- **ECL-08 Annonce, une seule fois** : « Hokori s'illumine un peu. » (+ « Nouveau : vous pouvez choisir … ») dans la popin de badge ; bandeau sur l'accueil seulement sans popin (mise à jour, import, palier forcé) ; plusieurs paliers d'un coup = une seule annonce. Puis petite animation (~1,5 s, une fois) de ce qui arrive : gommette qui « plop » avec une étincelle, bande qui apparaît puis reflet, collines qui montent du bas l'une après l'autre, couleurs en fondu ; coupée si « supprimer les animations ».
- **ECL-09 Interrupteur « Éclat »** (allumé par défaut) : éteint = design d'origine, choix gardés, rallumé sans nouvelle annonce.
- **ECL-10 Outils de test** : forcer le palier 0 à 6, revenir au calcul normal.
- **Sauvegarde** déplacée du menu vers **Réglages** (ligne « Sauvegarde » vers l'écran existant). Export **format 4** : prénom, interrupteur, gommette, teinte et palier le plus haut ; à l'import, le palier retenu est le plus haut des deux ; une sauvegarde plus ancienne (sans réglages) garde les réglages du téléphone.

### Incrément 13, PR 1 : finitions et fond (0.13.0)

D'après les retours sur la 0.12.0 et la maquette validée le 17 déc.

- **FIN-01** : la bande teintée de l'en-tête descend jusqu'au milieu du sélecteur Semaine / Mois (mesuré à l'écran, bandeaux compris).
- **FIN-02** : collines de 180 dp.
- **FIN-03** : prénom de 20 caractères au plus avec compteur ; bouton disquette (« Enregistrer le prénom ») sur la ligne du champ ; « Prénom enregistré. » remplace le texte d'aide jusqu'à la frappe suivante.
- **ECL-11** : au palier 5, choix du fond du bas de l'accueil (Collines / Gommettes) dans Réglages › Éclat ; exporté (format 5), collines par défaut et pour les sauvegardes plus anciennes.
- **ECL-12** : fond animé très légèrement en continu à partir du palier 5 (collines en houle 40 s / 55 s ; gommettes qui montent de 5 dp et tournent de 6° en 7 à 13 s), immobile si « supprimer les animations ». Le niveau affiché reste « Éclat 4 ».

### Incrément 13, PR 2 : créneaux (0.13.1)

Variante « badge Xj » choisie le 17 déc. (C1 à C4).

- **CRE-01** : un créneau à faire sans jour fixé n'a qu'une gommette, sur aujourd'hui, avec le badge des jours restants (aujourd'hui compris) en vue semaine.
- **CRE-02** : vue mois, même règle, gommette seule sans badge.
- **CRE-03** : créneau fait : une seule gommette verte, le jour où il a été fait (ramené dans le créneau s'il a été fait avant ou après).
- **CRE-04** : créneau à venir : gommette sur son 1er jour, badge de sa durée.
- **CRE-05** : créneau « domicile uniquement » pendant une absence : gommette sur le 1er jour libre à partir d'aujourd'hui ; le badge compte les jours restants, absence comprise.
- Inchangés : jour fixé, créneau en retard, créneau manqué ou annulé, « À faire aujourd'hui », dialogue du jour (le créneau y figure sur chacun de ses jours, pour fixer un jour).

### Incrément 13, PR 3 : rattraper une tâche manquée (0.13.2)

Choix M1 à M6 du 17 déc. (proposition retenue).

- **RAT-01 Rattraper depuis le dialogue du jour** : sur une manquée encore rattrapable, détail « Rattrapable jusqu'au JJ mois » et bouton « Je l'ai faite » (aucune autre occurrence ne l'a) ; toucher : faite maintenant, gommette verte, détail « Rattrapée le JJ mois à HH h MM » ; snackbar « Rattrapée : ça compte aussi. » avec « Annuler » (redevient manquée, même délai) ; les occurrences suivantes ne bougent pas.
- **RAT-02 Délai** : du jour où l'occurrence devient manquée (date fixe : le lendemain de sa date ; créneau : début de l'occurrence suivante ; choix « Manquée » d'une absence : le jour du choix) jusqu'au 7e jour suivant inclus, en journée Hokori ; au-delà, plus de bouton, sans message. Jour enregistré même si l'app n'a pas été ouverte ce jour-là.
- **RAT-03 Stats et badges** : compte au jour et à l'heure du rattrapage ; évalue les badges (popin) ; ne boucle pas une journée, une semaine ou un mois passés.
- **RAT-04 Sauvegarde** : base v7 (`missed_on`, `caught_up`), export format 6 ; import des formats 1 à 6 (sans marqueur : rien de rattrapé).

### Code visuel des gommettes

| Gommette | Signification |
|---|---|
| Pleine, couleur pastel de la tâche | À faire |
| Verte / rouge / grise | Faite / manquée / annulée |
| Contour noir plein | Jour fixé dans un créneau |
| Pleine + contour en points gris clair (sur aujourd'hui) | Créneau en retard |
| Contour en points gris clair, sans remplissage | Fantôme : jour quitté par une date flexible décalée |
| Jour hachuré | Absence (direction des hachures propre à chaque absence) |

### Ensuite

Incrément 12 : éclat et personnalisations.



## Installer sur le téléphone

**Version publiée** (recommandé) : GitHub › **Releases** › dernière version › `Hokori-X.Y.Z-debug.apk`. Le workflow **Release** la publie automatiquement à chaque nouvelle version arrivée sur `main` (notes tirées du [CHANGELOG](CHANGELOG.md)). La télécharger depuis le téléphone, l'ouvrir et autoriser l'installation depuis cette source si Android le demande.

**Version d'une branche en cours** :
1. GitHub › onglet **Actions** › workflow **Android** › dernier run vert de la branche voulue.
2. En bas de la page, artefact **taskmanager-debug-apk** : le télécharger et le dézipper.
3. Copier `app-debug.apk` sur le téléphone et l'installer.
4. Une nouvelle version s'installe **par-dessus** la précédente : les données sont conservées (migrations de base testées). Ne pas désinstaller avant, sinon les données sont perdues (pensez à Réglages › Sauvegarde › Exporter).

**Avec Android Studio ou le SDK** (JDK 17 + SDK Android 36) : brancher le téléphone en débogage USB, puis `./gradlew :app:installDebug`.

## Construire

```bash
./gradlew :app:assembleDebug           # APK dans app/build/outputs/apk/debug/
./gradlew -PcoreOnly=true :core:test   # moteur seul, sans SDK Android
```

## Architecture

| Module | Rôle |
|---|---|
| `core` | Moteur de règles en Kotlin pur : gommettes, occurrences, récurrences, semaine, retards et décalages (`DelayEngine`), heure du rappel (`ReminderPolicy`), absences et conflits (`AbsenceEngine`, `AbsenceCalendar`), sélection de plage (`RangeSelection`), grille du mois, message du jour, choix de gommette et bouton + (`MonthGrid`, `Greetings`, `StickerPicker`, `QuickAdd`), catégories (`CategoryRules`). Horloge injectable (`FixedClock` dans les tests). Aucune dépendance Android. |
| `app` | Interface Jetpack Compose (Material 3), ViewModels, base Room versionnée (v5 ; schémas exportés dans `app/schemas`, une migration testée par version). Notifications et alarmes dans `notify` (`DailyReminder`, `Notifier`, récepteurs). Injection manuelle. |

Les occurrences sont matérialisées en base sur un an glissant, prolongé à chaque ouverture de l'app : statuts, jours fixés et décalages sont stockés par occurrence. La mise à jour des statuts (`TaskRepository.refreshDay`) tourne à chaque ouverture, au changement de jour de l'app à 4 h (app ouverte, vérifié chaque minute) et à chaque passage du rappel quotidien (app fermée), qui décale donc aussi les dates flexibles en arrière-plan. Pas de changement de schéma de base dans l'incrément 4 (reste v3) ; l'état du rappel est dans les préférences de l'app.

Absences (incrément 5) : une occurrence adaptée à une absence (annulée, réduite, déplacée, manquée par choix) garde son état d'origine (`origin_*`) et l'action appliquée (`away_action`) ; un conflit en attente est marqué `PENDING`. Ajouter, modifier ou supprimer une absence défait puis recalcule seulement les occurrences futures non faites qu'elle touche (`TaskRepository.reconcile`). Les règles elles-mêmes sont pures (`AbsenceEngine.evaluate`) ; les options et le choix par défaut d'un conflit sont recalculés à l'affichage.

## Tests et régression

| Niveau | Où | Lancement local |
|---|---|---|
| Unitaires moteur | `core/src/test` | `./gradlew :core:test` |
| Unitaires app (Robolectric, JVM, base Room en mémoire) | `app/src/test` | `./gradlew :app:testDebugUnitTest` |
| Système (application complète sur émulateur ou téléphone, horloge de test) | `app/src/androidTest` | `./gradlew :app:connectedDebugAndroidTest` |

Intégration continue (GitHub Actions) :
- **Android**, à chaque push et PR : tests unitaires, APK de debug, tests système sur API 34. Le résumé des tests s'affiche sur la page du run.
- **Régression**, chaque lundi 6 h sur `main` ou à la demande (Actions › Régression › Run workflow) : **toute** la suite (unitaires + système) sur API 26, 30 et 34 (liste modifiable au lancement). Les rapports HTML sont en artefacts.

**Règle de régression** : la campagne lance l'intégralité des dossiers de tests ; chaque test ajouté à un incrément y entre donc automatiquement, sans liste à maintenir. À chaque incrément, on met à jour en plus :
- [docs/campagne-regression.md](docs/campagne-regression.md) : périmètre, vérifications manuelles sur téléphone réel (M1…), historique des versions ;
- les tables de traçabilité ci-dessous ;
- un test de migration de base si le schéma change.

## Outils de test (APK debug uniquement)

Menu temporaire pour tester à la main ce qui dépend du temps, sans attendre. Il n'existe que dans l'APK **debug** (code dans `app/src/debug`) ; l'APK release ne le contient pas (vérifié à chaque build par la CI, étape « Menu de test présent en debug, absent de la release »).

**Ouvrir** : appui long sur l'icône Hokori › **Outils de test** (ou `adb shell am start -n com.idoz.taskmanager/.debugtools.DebugToolsActivity`).

| Bloc | Boutons | Effet |
|---|---|---|
| Date et heure simulées | −1 jour, +1 jour, +7 jours, −1 h, +1 h, +15 min ; Aller à la prochaine 23 h 00 / 1 h 00 / 3 h 59 / 4 h 00 / 9 h 29 ou heure libre (HH:MM) ; Date réelle | Décale la date et l'heure vues par toute l'app (accueil, règles, notifications, alarmes reçues app fermée), puis applique les règles comme à l'ouverture de l'app à ce moment : décalages notifiés, manquées, rappel recalculé. Affiche l'heure de l'app et la **journée de l'app** (avant 4 h : encore la veille). L'heure simulée continue d'avancer avec l'heure réelle. « Aller à » ne va jamais dans le passé. |
| Alarme du réveil | Réveil réel, Aucune alarme, Réveil à 7 h 00, Réveil dans 2 min | Remplace la prochaine alarme lue par l'app (US-24). « Dans 2 min » réarme le rappel du jour : la vraie alarme Android le déclenche environ 2 min plus tard, s'il y a une tâche à faire. |
| Rappel quotidien | Envoyer le rappel maintenant, Réarmer le rappel du jour | Affiche le dernier jour traité et le prochain passage. « Envoyer » montre tout de suite la notification du jour sans toucher à la programmation. |
| Notification de décalage | Renvoyer les notifications de décalage | Renvoie la notification (Fait, Décaler si permis, Déjà faite) de chaque date flexible décalée encore à faire aujourd'hui. |
| Statistiques | Générer un historique | Ajoute 100 tâches sur les 10 dernières semaines (0.10.0) : ≈ 70 faites (heures variées, plus souvent le soir ; environ 1 sur 3 après 1 ou 2 décalages, avec fantômes), ≈ 25 manquées, 5 en retard aujourd'hui. Réparties sur 4 tâches « (test) » rangées dans vos catégories existantes, à supprimer ensuite depuis Tâches. Seules les faites comptent dans les statistiques. |
| Éclat | Palier 0 à 6, Revenir au calcul normal | Affiche le palier forcé ; force le rendu d'un palier (annonce et animation comprises) sans toucher aux badges. « Effacer tous les badges » remet aussi l'éclat à zéro. |
| — | Tout remettre au réel, Ouvrir Hokori | Date et alarme réelles. |

Précautions :
- Le menu agit sur **vos vraies données** : avancer la date peut décaler ou marquer manquées vos tâches, et « Date réelle » ne l'annule pas. Exportez avant (Réglages › Sauvegarde) ou utilisez des tâches de test.
- Les réglages sont conservés jusqu'à « Tout remettre au réel », même après fermeture de l'app.
- Ne pas forcer l'arrêt de l'app (Paramètres › Forcer l'arrêt) avant une alarme : Android annule alors ses alarmes.

Tests : `core` `SimulatedTimeTest` (calculs du temps simulé), `app` `DebugToolsTest` (Robolectric, `app/src/testDebug`), `DebugToolsSystemTest` (émulateur). Ils entrent dans la campagne de régression comme les autres. Vérifications manuelles : D1 à D9 de la [campagne](docs/campagne-regression.md#4-outils-de-test-apk-debug).

## Traçabilité tests ↔ user stories

### Tests système (émulateur)

| Test | User stories |
|---|---|
| `DemoScenarioTest.demo_creer_voir_cocher_annuler` | US-01, US-02, US-11, US-12, US-13 |
| `DemoScenarioTest.accueil_vide_affiche_la_semaine_et_un_message_neutre` | US-11, US-13 |
| `DemoScenarioTest.retour_sans_enregistrer_ne_cree_rien` | US-01 |
| `DemoScenarioTest.tache_d_un_autre_jour_visible_dans_sa_semaine_seulement` | US-11, US-13 |
| `Increment2ScenarioTest.demo_creneau_hebdomadaire_puis_jour_fixe` | US-03, US-04, US-14, US-15 |
| `Increment2ScenarioTest.date_fixe_mensuelle_visible_le_mois_suivant` | US-03 |
| `Increment2ScenarioTest.modifier_une_tache_sans_toucher_au_passe` | US-08, US-09 |
| `Increment2ScenarioTest.supprimer_une_tache_garde_l_historique` | US-08, US-10 |
| `Increment2ScenarioTest.mes_taches_recherche_et_filtres` | US-08 |
| `Increment2ScenarioTest.exporter_mes_donnees_en_json` | US-34 |
| `Increment3ScenarioTest.demo_flexible_decalee_deux_fois_puis_rouge_ferme_rouge_le_lendemain` | US-05, US-11, US-19, US-20, US-21 |
| `Increment3ScenarioTest.date_ferme_proposee_seulement_pour_une_date_fixe` | US-05 |
| `Increment3ScenarioTest.creneau_en_retard_sur_aujourd_hui_puis_fait_d_un_swipe` | US-11, US-12, US-22 |
| `Increment3ScenarioTest.creneau_en_retard_manque_au_debut_de_l_occurrence_suivante` | US-19, US-22 |
| `Increment3ScenarioTest.rattrapage_apres_plusieurs_jours_sans_ouvrir_l_app` | US-19, US-20 |
| `Increment3ScenarioTest.nouvelle_tache_depuis_mes_taches` | US-01, US-08 (bouton « + Nouvelle tâche ») |
| `Increment4ScenarioTest.demo_rappel_un_jour_avec_tache_aucun_un_jour_sans` | US-23 |
| `Increment4ScenarioTest.rappel_a_l_heure_de_l_alarme_du_reveil` | US-24 |
| `Increment4ScenarioTest.une_vraie_alarme_declenche_le_rappel` | US-23 (alarme Android réelle → notification) |
| `Increment4ScenarioTest.le_rappel_est_reprogramme_au_redemarrage_et_aux_changements_d_alarme` | US-23, US-24 |
| `Increment4ScenarioTest.demo_decalage_notifie_puis_deja_faite` | US-20, US-25 |
| `Increment4ScenarioTest.cocher_dans_l_app_retire_la_notification_de_decalage` | US-12, US-25 |
| `Increment4ScenarioTest.appui_sur_le_rappel_ouvre_la_liste_du_jour` | US-11, US-23 |
| `Increment5ScenarioTest.demo_absence_de_10_jours_balai_gris_mensuelle_a_arbitrer` | US-26, US-27, US-29, US-31, US-33 (liste du jour), sélecteur de plage |
| `Increment5ScenarioTest.creneau_choisi_sur_le_calendrier_et_faisable_hors_domicile` | US-04, US-06, sélecteur de plage |
| `Increment5ScenarioTest.conflit_date_ferme_option_grisee_expliquee_puis_manquee` | US-30, US-31 |
| `Increment5ScenarioTest.supprimer_l_absence_remet_les_taches` | US-26, US-29 |
| `Increment6ScenarioTest.demo_vue_mois_jours_voisins_estompes_et_navigation` | US-16 |
| `Increment6ScenarioTest.bonjour_avec_le_prenom_saisi_dans_les_reglages_et_message_du_jour` | US-17 |
| `Increment6ScenarioTest.choisir_sa_gommette_parmi_les_couples_libres` | US-07 |
| `Increment6ScenarioTest.bouton_plus_pre_rempli_sur_la_semaine_affichee_tache_puis_absence` | US-18, US-26, US-27 |
| `Increment6ScenarioTest.restaurer_une_sauvegarde_apres_confirmation` | US-35 |
| `Increment6ScenarioTest.fichier_invalide_refuse_sans_rien_changer` | US-35 |
| `AheadScenarioTest.prise_d_avance_marquer_faite_depuis_la_fenetre_du_jour_sans_remettre_a_faire` | US-36, US-13 |
| `AheadScenarioTest.prise_d_avance_prochaine_fois_seulement_et_7_jours_au_plus` | US-36 |
| `AheadScenarioTest.prise_d_avance_bandeau_annuler` | US-36 |
| `AheadScenarioTest.prise_d_avance_le_jour_venu_la_tache_n_est_plus_a_faire` | US-36, US-11, US-20 |
| `Increment7ScenarioTest.demo_glisser_sur_le_calendrier_change_de_semaine_puis_de_mois` | US-43, US-16 |
| `Increment7ScenarioTest.calendrier_et_liste_du_jour_a_faire_avant_faites` | US-37 |
| `Increment7ScenarioTest.hachures_sous_la_lettre_du_jour_jusqu_en_bas_de_la_semaine` | US-41, US-27 |
| `Increment7ScenarioTest.legende_des_absences_masquee_et_memorisee` | US-45 |
| `Increment7ScenarioTest.absences_repliees_pendant_la_saisie_puis_redepliees` | US-42, US-26 |
| `Increment7ScenarioTest.absences_formulaire_en_haut_de_l_ecran` | US-42 (0.7.1), US-26 |
| `Increment7ScenarioTest.absences_par_le_menu_un_bouton_ouvre_le_formulaire_annuler_ferme_le_clavier` | US-42, US-26 (0.8.1) |
| `Increment7ScenarioTest.absences_depuis_le_bouton_plus_le_curseur_est_dans_le_nom` | US-18, US-26 (0.8.1) |
| `Increment7ScenarioTest.demo_a_1_h_du_matin_on_coche_encore_la_veille_puis_4_h_change_de_jour` | US-38, US-12, US-20 |
| `Increment7ScenarioTest.notification_par_tache_bouton_fait_et_bouton_decaler` | US-44, US-23 |
| `DebugToolsSystemTest.demo_plus_un_jour_decalage_notifie_puis_deja_faite` (mis à jour : boutons de la notification) | US-25, US-44 |
| `Increment8ScenarioTest.demo_creer_des_categories_les_affecter_puis_verifier_mes_taches` | US-46, US-47, US-48, US-49, US-50 |
| `Increment8ScenarioTest.changer_la_forme_d_une_categorie_sauf_taches_changees_a_la_main` | US-46, US-49 |
| `Increment8ScenarioTest.nom_en_double_refuse` | US-47 |
| `Increment8ScenarioTest.supprimer_une_categorie_ses_taches_passent_sans_categorie` | US-51 |
| `Increment8ScenarioTest.formulaire_bouton_plus_au_debut_et_puces_sur_deux_lignes` | US-48 (correctif 0.8.1) |
| `Increment9ScenarioTest.statistiques_compteurs_top_et_moment_a_venir` | US-53, US-55, US-56 |
| `Increment9ScenarioTest.statistiques_vides_sans_reproche` | US-53 |
| `Increment9ScenarioTest.absences_hachurees_dans_les_barres` | US-54 (variante A) |
| `Increment9ScenarioTest.accueil_en_retard_puis_message_apres_une_tache_faite` | US-57, US-58 |
| `DemoScenarioTest`, `AheadScenarioTest` (mis à jour : la confirmation se termine par un message) | US-58 |
| `DatabaseSchemaTest` (migrations v1 → v2, v2 → v3, v3 → v4 et v4 → v5 avec données) | T-01, US-06, incrément 8 |
| `AppIdentitySystemTest` (nom « Hokori » et icône dans le lanceur) | — (identité de l'app) |
| `PastDateScenarioTest.date_fixe_les_jours_passes_sont_grises_dans_le_calendrier` | US-01, US-61 (correctif 0.6.1, calendrier 0.10.0) |
| `PastDateScenarioTest.creneau_choisi_sur_le_calendrier_puis_enregistre` | US-04, US-61 |
| `PastDateScenarioTest.bouton_plus_depuis_une_semaine_passee_ouvre_le_mois_du_jour_sans_date` | US-18, US-61 |
| `PastDateScenarioTest.modifier_une_tache_ancienne_sans_changer_sa_date` | US-09 (correctif 0.6.1) |
| `Increment10ScenarioTest.sans_date_grise_puis_creneau_de_10_jours_toutes_les_2_semaines` | US-61, US-62, US-63 |
| `Increment10ScenarioTest.retoucher_effacer_et_creneau_sur_deux_mois` | US-61 |
| `Increment10ScenarioTest.jour_d_absence_hors_domicile_coche_d_office_et_verrouille` | US-64, US-06 |
| `Increment10ScenarioTest.accueil_bon_retour_a_la_premiere_ouverture_apres_l_absence` | US-57 (choix PR 20 n° 5) |
| `Increment11ScenarioTest.galerie_vide_sans_heritage` | BAD-04 |
| `Increment11ScenarioTest.popin_a_l_ouverture_puis_galerie_et_fiche` | BAD-06, BAD-04, BAD-05 |
| `Increment11ScenarioTest.popin_fermee_ne_revient_pas` | BAD-06 |
| `Increment11ScenarioTest.popin_plus_n_puis_heritage_dans_la_galerie` | BAD-06, BAD-04, BAD-08 |
| `Increment11ScenarioTest.formulaire_astuce_puis_erreur_de_date` | FORM-02 |
| `Increment11ScenarioTest.formulaire_astuce_sur_les_absences` | FORM-02 |
| `Increment11ScenarioTest.formulaire_toucher_le_calendrier_ferme_le_clavier` | FORM-01 |
| `DatabaseSchemaTest.migration_5_6_badges_vides_et_occurrences_intactes` | BAD-03 |
| `Increment12ScenarioTest.palier_0_design_d_origine` | ECL-01 |
| `Increment12ScenarioTest.bandeau_puis_choix_de_la_gommette` | ECL-08, ECL-06, ECL-02, ECL-03, ECL-04 |
| `Increment12ScenarioTest.palier_6_teinte_de_l_en_tete` | ECL-07, ECL-08 |
| `Increment12ScenarioTest.interrupteur_eclat` | ECL-09 |
| `Increment12ScenarioTest.annonce_dans_la_popin_de_badge` | ECL-08, ECL-01 |
| `Increment12ScenarioTest.sauvegarde_dans_les_reglages` | Sauvegarde dans Réglages |
| `Increment13ScenarioTest.prenom_20_caracteres_et_bouton_disquette` | FIN-03 |
| `Increment13ScenarioTest.palier_4_pas_de_choix_du_fond` | ECL-11 |
| `Increment13ScenarioTest.palier_5_fond_gommettes` | ECL-11 |
| `Increment13ScenarioTest.creneau_une_gommette_badge_et_absence` | CRE-05, CRE-01, CRE-02 |
| `Increment13ScenarioTest.rattraper_une_manquee_puis_annuler` | RAT-01 |
| `Increment13ScenarioTest.plus_de_rattrapage_apres_7_jours` | RAT-02 |
| `DatabaseSchemaTest.migration_6_7_rattrapage_vide_et_occurrences_intactes` | RAT-04 |
| `Increment2ScenarioTest.demo_creneau_hebdomadaire_puis_jour_fixe` (mis à jour) | CRE-01, CRE-04, US-15 |
| `Increment3ScenarioTest.creneau_en_retard_sur_aujourd_hui_puis_fait_d_un_swipe` (mis à jour) | CRE-03, US-22 |

### Tests unitaires (incrément 1)

| Classe | User stories |
|---|---|
| `core` `StickerAllocatorTest` | US-02 |
| `core` `TaskRulesTest` | US-01 (nom obligatoire), T-02 (occurrences) |
| `core` `PlannerTest` | US-11, US-12, US-13 |
| `app` `TaskRepositoryTest` | US-01, US-02, US-11, US-12 |
| `app` `CreateTaskViewModelTest` | US-01, US-02 |
| `app` `HomeViewModelTest` | US-11, US-12, US-13 |
| `app` `AppIdentityTest` | — (identité de l'app) |

### Tests unitaires (incrément 2)

| Classe | User stories |
|---|---|
| `core` `RecurrenceTest` | US-03, US-04 (calcul des occurrences, 31 du mois, 5ᵉ jour de semaine, validation) |
| `core` `RescheduleTest` | US-09 (passé conservé, futur recalculé) |
| `core` `SlotPlannerTest` | US-14, US-15 |
| `app` `RecurringTaskRepositoryTest` | US-03, US-04, US-08, US-09, US-10, US-15, US-34 |
| `app` `TaskFormViewModelTest` | US-03, US-04, US-09, US-10 |
| `app` `TaskListViewModelTest` | US-08 |
| `app` `BackupViewModelTest` | US-34 |

### Tests unitaires (incrément 3)

| Classe | User stories |
|---|---|
| `core` `DelayEngineTest` | US-05, US-19 (rattrapage = passages quotidiens), US-20, US-21, US-22 |
| `core` `LatePlannerTest` | US-11, US-20 (fantômes), US-22 (retard sur aujourd'hui, contour) |
| `core` `SlotPlannerTest` (mis à jour) | US-22 : un créneau terminé non fait reste dans la liste du jour |
| `app` `DelayRepositoryTest` | US-05, US-19, US-20, US-21, US-22, US-10 (retards effacés), US-34 (clés `firm`, `shifts`) |
| `app` `TaskFormViewModelTest` | US-05 |
| `app` `HomeViewModelTest` | US-19 (changement de jour), US-20, US-22 |

### Tests unitaires (incrément 4)

| Classe | User stories |
|---|---|
| `core` `ReminderPolicyTest` | US-23 (une fois par jour, rattrapage le jour même), US-24 (alarme du jour, sinon 9 h 30) |
| `core` `ShiftNoticeTest` | US-25 (décalages à notifier, « Déjà faite » à la date d'origine) |
| `app` `NotificationRepositoryTest` | US-23 (liste du rappel), US-25 (avis de décalage, « Déjà faite », avis retiré en cochant) |
| `app` `DailyReminderTest` | US-23, US-24, US-25 (vrais gestionnaires de notifications et d'alarmes simulés par Robolectric) |
| `app` `NotificationTextsTest` | US-23, US-25 (textes) |

### Tests unitaires (incrément 5)

| Classe | User stories |
|---|---|
| `core` `AbsenceEngineTest` | US-06, US-28, US-29, US-30, US-31 (options grisées, choix par défaut), US-32 (échéance) |
| `core` `AbsenceCalendarTest` | US-26 (validation, liste 30 jours / plus tard), US-27 (rotation des hachures), US-33 (premier jour) |
| `core` `AbsencePlannerTest` | US-28 (gommettes masquées les jours d'absence), US-29 (créneau annulé), US-33 (liste du jour), US-20 (pas de décalage dans une absence) |
| `core` `RangeSelectionTest` | US-04, US-26 (sélecteur de plage) |
| `app` `AbsenceRepositoryTest` | US-06, US-10, US-20, US-26, US-28 à US-33, US-34 (clés d'export) |
| `app` `AbsencesViewModelTest` | US-06, US-26, US-31, sélecteur de plage |
| `app` `AbsenceNotificationTest` | US-33 (premier jour, silence pendant l'absence, notification de conflits) |

### Tests unitaires (incrément 6)

| Classe | User stories |
|---|---|
| `core` `ComfortTest` | US-16 (grille du mois), US-17 (jamais deux fois de suite le même message), US-07 (couples libres, doublon si tout est pris), US-18 (dates proposées) |
| `app` `ImportRepositoryTest` | US-35 (export → import identique, remplacement, statuts remis au jour, ancienne version acceptée, fichiers invalides refusés sans rien changer), US-07 (gommette choisie, prise refusée) |
| `app` `ComfortViewModelTest` | US-16 (bascule et navigation), US-17 (prénom, message du jour, réglage), US-18 (tâche et absence pré-remplies), US-07 (sélecteur), US-35 (lecture, confirmation, annulation, refus) |

Tests système existants mis à jour : le bouton + ouvre désormais un menu (« Ajouter » › « Nouvelle tâche »).

### Tests unitaires (correctif 0.6.1 : pas de tâche dans le passé)

| Classe | User stories |
|---|---|
| `core` `PastDateRulesTest` | US-01, US-04 (date fixe passée, créneau terminé, créneau en cours permis), US-09 (dates d'origine acceptées, autre date passée refusée), US-18 (jamais de date passée proposée) |
| `core` `ComfortTest` (mis à jour) | US-18 : depuis une semaine passée, aujourd'hui est proposé |
| `app` `PastDateFormViewModelTest` | US-01, US-04 (enregistrement bloqué), US-09 (tâche ancienne renommée sans toucher à sa date, autre date passée refusée), US-18 (formulaire pré-rempli) |

### Tests unitaires (prise d'avance, US-36)

| Classe | User stories |
|---|---|
| `core` `AheadRulesTest` | US-36 (prochaine seulement, 7 jours au plus, retard prioritaire, annulées et manquées ignorées, dernière faite en avance seule annulable) |
| `app` `AheadRepositoryTest` | US-36 (prochaine seulement, 7 jours au plus, annulation juste après), US-11, US-20, US-22 (ni dans le jour, ni décalée, ni en retard), US-31 (conflit effacé puis rétabli) |

### Tests unitaires (incrément 7, ergonomie)

| Classe | User stories |
|---|---|
| `core` `AppDayTest` | US-38 (avant 4 h = veille, 4 h pile = nouveau jour, semaine, mois et année, horloge de test) |
| `core` `ReminderPolicyTest` (6 cas ajoutés) | US-38, US-23, US-24 (rappel à 1 h, 3 h 59, 4 h ; rattrapage de la veille avant 4 h seulement ; réveil avant 4 h ignoré) |
| `core` `SimulatedTimeTest` (cas ajoutés) | Outils de test : décalage en minutes, « aller à la prochaine HH:MM » |
| `core` `ErgonomieTest` | US-37 (ordre retard › à faire › faites › autres), US-44 (Décaler : flexible du jour, limite de 2, occurrence suivante, absence, refus ferme / créneau) |
| `app` `DayBoundaryRepositoryTest` | US-38 (cocher à 1 h, flexible décalée à 4 h pas à 3 h 59, ferme manquée à 4 h, créneau en retard à 4 h, dimanche 1 h), US-39 (heure de réalisation = heure de l'app), US-44 (Décaler en base) |
| `app` `TaskNotificationsTest` | US-44 (résumé + une notification par tâche, boutons selon la tâche, Fait, Décaler, Fait à 1 h, décalage à 4 h), US-40 (aucune notification de conflit, canal supprimé), US-38 (rappel la nuit) |
| `app` `ErgonomieViewModelTest` | US-37 (ordre dans le calendrier), US-38 (accueil à 1 h puis 4 h, semaine du lundi 1 h), US-45 (légende de la période, état mémorisé), US-42 (repliée pendant la saisie, modification, bouton +, annulation, erreur) |
| `app` `AbsenceNotificationTest` (mis à jour) | US-40 : un conflit ne notifie plus |
| `app` `DebugToolsTest` (cas ajoutés) | US-38 via les outils : aller à 1 h, 3 h 59 puis 4 h, ± 1 h, ancien réglage relu, libellés |

### Tests unitaires (incrément 8, catégories)

| Classe | User stories |
|---|---|
| `core` `ChipRowsTest` | US-48 (0.8.1 : une ligne jusqu'à 3 puces, sinon 2 lignes) |
| `core` `CategoryRulesTest` | US-47 (nom vide, trop long, doublon insensible à la casse et aux accents, forme proposée, au-delà de 8), US-49 (couleur gardée, couleur libre de la forme, doublon), US-50 (sections, ordre, « Sans catégorie ») |
| `app` `CategoryRepositoryTest` | US-46, US-47 (créer, renommer, doublons), US-48, US-49 (forme de la catégorie, forme changée à la main, propagation, changement de catégorie), US-51 (suppression), US-52 (export, import, ancien export, refus) |
| `app` `CategoryViewModelTest` | US-48 (choix et création depuis le formulaire, modification), US-49, US-50 (groupes et filtres, catégorie filtrée supprimée), US-46, US-47 (écran de gestion) |

### Tests unitaires (incrément 9, Motivation A)

| Classe | User stories |
|---|---|
| `core` `StatsTest` | US-53 (compteurs, frontière de 4 h, sans heure, cochée en avance, vide), US-54 (8 semaines, jours d'absence jusqu'à aujourd'hui), US-55 (catégories, catégorie supprimée, top 3 actif, égalités, nom actuel), US-56 (tranches horaires, seuil de 20, égalité) |
| `core` `HistorySampleTest` | Outils de test (0.9.0 : 60 tâches ; 100 depuis la 0.10.0, voir ci-dessous) |
| `core` `EncouragementsTest` | US-57 (26 messages sans doublon ni « manqué » ni « bravo », priorités retour d'absence › retard › 1er du mois › lundi, 3 jours après l'absence, retard détecté), US-58 (messages à la suite) |
| `app` `MotivationTest` | US-53 à US-56 en base (cocher, annuler, tâche supprimée, catégories, heure de l'app, absences A/B, historique fictif), US-57 (accueil ordinaire, retard, lundi, retour d'absence), US-58 |

### Tests unitaires (incrément 10, formulaire date / créneau)

| Classe | User stories |
|---|---|
| `core` `TaskFormTest` | US-61 (1, 2, 3 touchers, ordre des bornes, désélection, deux mois, jours passés), US-62 (onglets ↔ récurrence, minimum de semaines, 28 jours pour le mois), US-63 (3 prochaines occurrences), US-64 (date fixe ou créneau entier dans une absence, absences accolées) |
| `app` `TaskFormIncrement10Test` | US-61 (sans date, Effacer, changement de mois), US-62/63 (4e jeudi enregistré), US-64 (coché d'office, verrou et message, créneau partiel), textes du formulaire |
| `app` `TaskFormViewModelTest`, `CreateTaskViewModelTest`, `PastDateFormViewModelTest`, `CategoryViewModelTest`, `ComfortViewModelTest` | US-01 à US-10, US-18, US-48 adaptés au calendrier (formulaire neuf sans date, jours passés ignorés, compteur de semaines 1 à 52) |
| `core` `StatsTest` (inc.10) | US-53 : jour prévu (date fixe, cochée en avance, faite en retard, créneau : jour où il a été fait) |
| `core` `HistorySampleTest` (inc.10) | Outils de test : 100 tâches, 70 faites (dont décalées), 25 manquées, 5 en retard aujourd'hui |
| `core` `EncouragementsTest` (inc.10) | US-57 : priorité retour › 1er du mois › lundi › retard, retour à la 1re ouverture et toute la journée, mise en place ; US-58 : tirage au hasard sans répétition ; 2 messages reformulés |
| `app` `MotivationTest` (inc.10) | Variante A, historique à 100 tâches en base, retour d'absence 6 jours après, lundi avant retard, petit mot au hasard |
| `app` `DebugToolsTest` (inc.10) | « Générer un historique » : 100 tâches, 4 tâches « (test) », retards du jour |

### Tests unitaires (incrément 11, badges)

| Classe | User stories |
|---|---|
| `core` `BadgeEngineTest` | BAD-01 (catalogue, chaque critère gagné / pas encore, règle des 75 %, jour prévu, frontière 4 h, 31 déc. / 1er janv., absences neutres, date de gain), BAD-02 (tirage, atteignabilité, moins de 12, remplacement à partir de septembre) |
| `core` `BadgeAnimationTest` | BAD-07 (courbes, clés, paliers, remplissage avant / après, durée) |
| `app` `BadgeRepositoryTest` | BAD-01/03 (gagné, vu, jamais retiré), BAD-04 (galerie), BAD-08 (outils), BAD-03 (export format 3, import avec et sans badges, code inconnu refusé) |
| `app` `TaskFormIncrement10Test` (inc.11) | FORM-02 : texte de l'astuce sur les absences |

### Tests unitaires (incrément 12, éclat)

| Classe | User stories |
|---|---|
| `core` `EclatTest` | ECL-01 (seuils, ne redescend jamais), ECL-02 à ECL-07 (rendu par palier, niveau), ECL-08 (annonce, personnalisations, arrivées à animer), ECL-09/10 (éteint, palier forcé) |
| `app` `increment12.EclatTest` | ECL-01 (palier retenu, remise à zéro), ECL-06/07 (choix pris en compte une fois débloqués), ECL-08 (annonce et animation une seule fois), ECL-09, ECL-10, ECL-05 (écarts de couleur des pastels saturés), sauvegarde format 4 (aller-retour, ancienne sauvegarde, valeurs refusées) |
| `core` `EclatTest` (inc.13) | ECL-11, ECL-12 (choix et animation du fond au palier 5, niveau inchangé, annonce) |
| `core` `CatchUpTest` | RAT-02 (jour de manque, bornes du délai), RAT-01 (seule une manquée), RAT-03 (stats au jour du rattrapage, badges : cumuls oui, journée passée non) |
| `app` `increment13.CatchUpRepositoryTest` | RAT-01 (rattraper, annuler, refus), RAT-02 (jour de manque enregistré, app ouverte plus tard, délai dépassé), RAT-04 (format 6, ancienne sauvegarde) |
| `core` `SlotBadgeTest` | CRE-01 à CRE-05, cas inchangés (jour fixé, retard, manqué, date fixe) |
| `app` `increment13.Increment13Test` | FIN-03 (prénom coupé à 20), ECL-11 (fond par défaut, gardé, appliqué au palier 5), ECL-12 (niveau), sauvegarde format 5 (fond, format 4 sans fond, fond inconnu refusé), CRE-03 (jour de réalisation lu avec l'occurrence) |
