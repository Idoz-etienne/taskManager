# Fonctionnalités de Hokori, incrément par incrément

Détail de ce qui a été livré à chaque version (le résumé est dans le [README](../README.md), l'historique dans le [CHANGELOG](../CHANGELOG.md)).


## Incrément 1 : squelette (0.1.0)

- Créer une tâche à date fixe (nom obligatoire), avec une gommette forme × couleur attribuée automatiquement.
- Voir la semaine (lundi → dimanche) avec les gommettes sous chaque jour, naviguer d'une semaine à l'autre.
- Liste « À faire aujourd'hui » ; un swipe vers la droite marque la tâche faite (gommette verte), « Annuler » pendant quelques secondes.

## Incrément 2 : récurrence et créneaux (0.2.0)

- **Récurrence** (US-03) : aucune, chaque semaine, toutes les N semaines (2 à 52), chaque mois à la même date (le 31 → dernier jour des mois courts), chaque mois le Nᵉ jour de semaine (un 5ᵉ devient « le dernier »).
- **Créneau** (US-04) : période début → fin, combinable avec la récurrence ; par défaut la semaine lundi → dimanche. Un créneau ne peut pas être plus long que l'écart entre deux occurrences.
- **Affichage d'un créneau** (US-14) : gommette sur chaque jour de la période, « Il vous reste X j » dans la liste du jour (aujourd'hui compris).
- **Jour fixé** (US-15) : toucher un jour de la semaine › « Fixer ce jour » ; la gommette ne reste que ce jour-là, avec un contour noir. Valable pour cette période seulement ; « Retirer le jour fixé » l'annule. Avant le jour fixé, la tâche n'apparaît pas dans « À faire aujourd'hui ».
- **Mes tâches** (US-08) : menu ☰ › Tâches, recherche (sans tenir compte des accents) et filtres Toutes / Créneaux / Dates fixes / Sans répétition.
- **Modifier** (US-09) : le nom change partout ; la planification ne change que les occurrences à venir non faites (une période en cours déjà faite n'est pas recréée).
- **Supprimer** (US-10) : les occurrences à venir disparaissent, l'historique reste, la gommette redevient libre.
- **Exporter** (US-34) : menu ☰ › Réglages › Sauvegarde › Exporter (depuis la 0.12.0), fichier JSON versionné (`formatVersion`) enregistré via le sélecteur de fichiers Android.

## Incrément 3 : retard et décalage (0.3.0)

- **Date ferme / flexible** (US-05) : interrupteur « Date ferme » dans le formulaire, visible seulement pour une date fixe ; flexible par défaut (les tâches existantes le deviennent à la mise à jour).
- **Mise à jour quotidienne** (US-19) : à chaque ouverture de l'app et au passage de minuit (vérifié chaque minute pendant que l'app est ouverte). Après plusieurs jours sans ouvrir l'app, le rattrapage donne le même résultat que des passages quotidiens.
- **Décalage automatique** (US-20) : une date flexible non faite glisse au lendemain, 2 fois au plus, puis est manquée le jour suivant la 2ᵉ date décalée. Chaque jour quitté garde une gommette **fantôme** (contour pointillé, sans remplissage). Un décalage qui atteindrait l'occurrence suivante n'a pas lieu : l'occurrence est manquée. Dans « À faire aujourd'hui » : « Décalée du … » (« · dernier jour » au 2ᵉ décalage).
- **Date ferme manquée** (US-21) : rouge dès le lendemain, sans décalage.
- **Créneau en retard** (US-22) : après sa période, gommette pleine + contour pointillé, affichée sur aujourd'hui seulement (le pointillé remplace le contour noir d'un jour fixé), en tête de « À faire aujourd'hui ». Manqué au début de l'occurrence suivante ; un créneau ponctuel est manqué 7 jours après sa fin. Un créneau n'est jamais décalé.
- **Liste du jour** (US-11) : retards et dates décalées en tête de liste ; un swipe les marque faits (gommette verte sur la date actuelle ou la période du créneau).
- Supprimer une tâche efface aussi ses occurrences en retard.
- **Mes tâches** : bouton « + Nouvelle tâche » en haut de l'écran (second point d'entrée vers la création, retour à la liste après l'enregistrement).
- Base v3 (migration v2 → v3) ; l'export JSON gagne les clés `firm` et `shifts` (format inchangé : `formatVersion` 1).

## Incrément 4 : notifications (0.4.0)

- **Rappel quotidien** (US-23) : une notification par jour au plus, seulement s'il y a au moins une tâche dans « À faire aujourd'hui » (tâches du jour, dates décalées, créneaux en retard) : « 2 tâches aujourd'hui · Balai, Lessive ». Rien les jours sans tâche ; le rappel de la veille est retiré. Un appui ouvre l'accueil sur la semaine du jour et sa liste, quel que soit l'écran ouvert.
- **Heure du rappel** (US-24) : celle de l'alarme du réveil si une alarme est programmée ce jour-là, sinon **9 h 30**. Android ne donne que la *prochaine* alarme (`AlarmManager.getNextAlarmClock`) : l'app recalcule à chaque changement d'alarme. Une appli réveil qui ne déclare pas ses alarmes à Android n'est pas vue (rappel à 9 h 30).
- **Robustesse** : rappel reprogrammé au redémarrage du téléphone, à la mise à jour de l'app, au changement d'heure ou de fuseau et à chaque ouverture de l'app. Un rappel manqué (téléphone éteint à l'heure prévue) est envoyé au redémarrage s'il est encore le même jour. Alarme exacte, autorisée en veille (Doze).
- **Notification de décalage** (US-25) : quand une date flexible glisse au lendemain, « « Arroser » décalée · Pas faite le mardi 15 décembre : reportée à aujourd'hui (mercredi 16 décembre). » (« Dernier report possible » au 2ᵉ décalage). Canal discret (sans son). Envoyée au passage du rappel ou à l'ouverture de l'app, selon ce qui vient en premier ; un rattrapage de plusieurs jours n'envoie que l'état final, et rien si l'occurrence est déjà manquée.
- **« Déjà faite »** : bouton de la notification de décalage ; l'occurrence est faite **à sa date d'origine** (le fantôme redevient une gommette verte, plus de décalage). Marche aussi si l'occurrence est entre-temps devenue manquée. Cocher la tâche dans l'app retire la notification.
- **Notifications coupées** : bandeau « Notifications coupées : pas de rappel du jour » sur l'accueil, bouton « Activer » (demande Android 13+, sinon réglages de l'app). Aucune demande n'est faite au démarrage.
- Permissions ajoutées : notifications, démarrage du téléphone, alarmes exactes (`USE_EXACT_ALARM`, accordée d'office ; réservée par Google Play aux applis réveil/agenda, sans objet pour une app installée hors Play Store).

## Incrément 5 : absences (0.5.0)

- **Faisable hors domicile** (US-06) : interrupteur dans le formulaire de tâche, « non » par défaut (les tâches existantes le restent à la mise à jour). Une tâche faisable hors domicile n'est jamais touchée par une absence.
- **Absences** (US-26) : menu ☰ › Absences. Nom (facultatif, « Absence » par défaut) et dates choisies sur le calendrier. Liste des absences en cours et des 30 prochains jours, « Plus tard : N absences » pour les suivantes, jamais les absences passées. Toucher une absence pour la modifier, ✕ pour la supprimer.
- **Hachures** (US-27) : les jours d'absence sont hachurés dans la semaine ; directions en rotation dans l'ordre de création (/ puis \ puis _ puis |), rappelées dans la liste des absences et dans le détail du jour.
- **Créneau en partie couvert** (US-28) : réduit aux jours libres (ex. lun.–mer., absent lun. et mar. → mercredi) ; ses gommettes disparaissent des jours d'absence. Si son jour fixé tombe dans l'absence : conflit « jour libre avant / après ».
- **Règle générale** (US-29), tâches « domicile uniquement » : si l'occurrence suivante commence au plus 7 jours après la fin de l'absence, l'occurrence est **annulée** (gommette grise ; un créneau annulé n'a qu'une gommette, sur son premier jour). Sinon : conflit « avant / après l'absence », sans suppression. Ex. : balai hebdomadaire annulé, tâche mensuelle à arbitrer.
- **Dates précises** (US-30) : date flexible ponctuelle → avant / après ; date ferme (récurrente ou non) → avant / après / annulée / manquée.
- **Conflits à arbitrer** (US-31) : écran ouvert automatiquement quand une nouvelle absence en crée ; sinon bandeau « N conflits à arbitrer » sur l'accueil, badge sur ☰, entrée de menu et lien sur l'absence. Un choix pré-coché par conflit, « Valider tous les choix » applique tout. Une option impossible est grisée ; la toucher explique pourquoi (ex. « Après » qui atteindrait l'occurrence suivante). Les conflits sont aussi détectés à la création ou à la modification d'une tâche.
- **Choix par défaut automatique** (US-32) : un conflit non tranché reçoit son choix pré-coché à la date de l'occurrence (ou à la date « avant », si c'est elle le choix par défaut), avec rattrapage si l'app n'a pas été ouverte.
- **Modifier ou supprimer une absence** : les occurrences qu'elle touchait reviennent à leur état d'origine, puis les absences restantes leur sont réappliquées ; les conflits encore pertinents sont reproposés. Les décisions liées aux autres absences ne bougent pas.
- **Notifications** (US-33) : pendant une absence, le rappel du jour ne parle que des tâches faisables hors domicile (aucun rappel s'il n'y en a pas). ~~Le premier jour, « Bonne absence ! » remplaçait le rappel~~ : supprimée en 1.1.0, le rappel habituel part aussi ce jour-là. ~~Notification « N conflits à arbitrer »~~ : supprimée en 0.7.0 (US-40).
- **Décalage et absence** : une date flexible « domicile uniquement » n'est jamais décalée dans une absence ; elle est manquée.
- **Sélecteur de plage** (demande du 10 déc.) : pour un créneau comme pour une absence, calendrier mensuel où l'on touche le premier jour puis le dernier ; la plage est surlignée. Pour un créneau, la plage définit la 1ʳᵉ occurrence, la récurrence la répète.
- Pendant une absence, la liste du jour ne garde que les tâches faisables hors domicile ; on ne peut pas fixer un jour d'absence dans un créneau « domicile uniquement ».
- Base v4 (migration v3 → v4 : table `absence`, colonnes `away_ok`, `away_action`, état d'origine des occurrences adaptées). L'export JSON gagne `absences`, `awayOk`, `awayAction` et `origin` (`formatVersion` inchangé : 1).

## Incrément 6 : confort et sauvegarde (0.6.0)

- **Vue mois** (US-16) : bascule **Semaine / Mois** sous l'accueil. Grille du lundi au dimanche, en semaines complètes ; les jours des mois voisins sont estompés (date gris clair, gommettes en transparence). 3 gommettes par jour au plus, puis « +N ». Mêmes codes que la semaine (statuts, contours, fantômes, hachures d'absence). Toucher un jour ouvre son détail (fixer un jour, modifier la tâche). « ‹ › » changent de mois, « Aujourd'hui » revient au mois du jour. La liste « À faire aujourd'hui » reste sous le calendrier.
- **Message d'accueil** (US-17) : « Bonjour Camille, » suivi d'un message tiré d'une liste fixe de 14 messages positifs. Le message ne dépend que de la date (stable dans la journée) et n'est jamais le même deux jours de suite ; tous les messages passent une fois par cycle de 14 jours.
- **Réglages** (menu ☰ › Réglages) : prénom affiché dans l'accueil (30 caractères au plus) ; vide = « Bonjour, ».
- **Choisir sa gommette** (US-07) : dans le formulaire de tâche (création et modification), « Changer » ouvre les 64 gommettes forme × couleur ; celles déjà prises par une autre tâche active sont estompées et inactives. Si les 64 sont prises, toutes sont permises (doublon signalé, comme l'attribution automatique). Sans choix, la gommette est attribuée automatiquement comme avant.
- **Bouton +** (US-18) : propose **Nouvelle tâche** ou **Nouvelle absence**, pré-remplies sur la période affichée. Tâche : aujourd'hui si la semaine ou le mois affiché le contient, sinon son premier jour (jamais dans le passé depuis 0.6.1). Absence : même début (jamais dans le passé), jusqu'au dimanche depuis la vue semaine, un seul jour depuis la vue mois. « Nouvelle absence » ouvre l'écran Absences sur le formulaire pré-rempli.
- **Restaurer** (US-35) : menu ☰ › Réglages › Sauvegarde › **Importer une sauvegarde**. Le fichier est vérifié entièrement avant toute modification ; un fichier invalide (pas du JSON, pas une sauvegarde Hokori, version plus récente, valeur inconnue, occurrence sans tâche…) est refusé avec la raison, sans rien changer. Un fichier valide affiche son contenu (N tâches, N absences) et **remplace toutes les données** après confirmation. Les exports des versions précédentes (0.2.0 et suivantes) sont acceptés. Après l'import, les statuts sont remis au jour courant (décalages, manquées, conflits échus) et le rappel du jour est recalculé.
- Pas de changement de schéma de base (reste v4) ni du format d'export (`formatVersion` 1).

## Correctif 0.6.1 : pas de tâche dans le passé

- **Sélecteurs de date** : depuis la 0.10.0, les jours passés du mois sont en gris clair mais touchables (début d'un créneau en cours) ; une date seule passée est refusée.
- **Règle** (`TaskRules.validateNotPast`, vérifiée aussi à l'enregistrement) : une date fixe doit être aujourd'hui ou plus tard ; un créneau ne doit pas être déjà terminé. Le créneau en cours reste permis (ex. la semaine proposée par défaut, du lundi déjà passé au dimanche). Message d'erreur sous le formulaire, bouton « Enregistrer » inactif.
- **Modification d'une tâche ancienne** : ses dates d'origine, même passées, restent acceptées telles quelles (on peut la renommer ou changer sa récurrence sans toucher à sa date) ; toute autre date passée est refusée. Dans le sélecteur, la date d'origine reste sélectionnable.
- **Valeurs proposées** : le bouton + depuis une semaine ou un mois passé propose aujourd'hui ; passer de « Créneau » à « Date fixe » ne reprend pas le lundi passé mais aujourd'hui ; passer en créneau depuis une date d'origine passée propose la semaine en cours.
- Inchangé : le jour fixé dans un créneau (US-15) et les absences refusaient déjà le passé. L'import d'une sauvegarde n'est pas concerné (il restaure l'historique tel quel).

## 0.6.2 : prendre de l'avance (US-36)

- **Marquer faite en avance** : toucher un jour du calendrier (semaine ou mois) ouvre sa fenêtre ; à côté de « Fixer ce jour » et « Modifier la tâche », un bouton **Marquer faite** coche l'occurrence, avec « Annuler » quelques secondes.
- Règles (choix du 11 déc.) : **seule la prochaine occurrence à faire** d'une tâche se coche, et **7 jours à l'avance au plus** (premier jour pour un créneau). Un créneau en retard passe avant : tant qu'il est à faire, la fois suivante ne se coche pas. Les occurrences annulées ou manquées ne comptent pas. Une occurrence déjà due (aujourd'hui, en retard) se coche aussi depuis cette fenêtre.
- Cochée en avance, l'occurrence est verte sur son jour prévu, sort du « À faire aujourd'hui » et du rappel, n'est ni décalée ni manquée ; un **conflit d'absence en attente** sur elle disparaît.
- **Corriger une erreur** : seulement avec « Annuler », proposé quelques secondes juste après avoir coché (décision du 11 déc. : pas de bouton « Remettre à faire »). L'occurrence redevient à faire et les absences lui sont réappliquées : un conflit revient s'il y a lieu.
- Fixer le jour d'un créneau ne change pas. Pas de changement de schéma de base (reste v4) ni du format d'export.

## Incrément 7 : ergonomie (0.7.0)

- **US-37 Ordre d'affichage** : dans chaque jour du calendrier (semaine, mois, fenêtre du jour) et dans « À faire aujourd'hui », les tâches **en retard** (créneau en retard, date décalée) d'abord, puis **à faire**, puis **faites**, puis manquées et annulées ; à rang égal, ordre de création.
- **US-38 La journée commence à 4 h** (`core` `AppDay`) : entre 0 h et 3 h 59, l'app est encore la veille pour tout (liste du jour, calendrier, cocher, retards, décalages, manquées, prise d'avance, rappel quotidien). Une alarme du réveil avant 4 h est ignorée pour le rappel (9 h 30). Scénarios de test détaillés : [docs/scenarios-frontiere-4h.md](scenarios-frontiere-4h.md).
- **US-39 Heure de réalisation** : l'heure à laquelle une tâche est cochée (`done_at`, déjà présent en base et dans l'export) est maintenant l'heure **de l'app** (simulable). Rien n'est affiché pour l'instant ; elle servira à adapter les rappels.
- **US-40 Plus de notification de conflit** : un conflit naît toujours dans l'app (bandeau et écran « Conflits à arbitrer » inchangés) ; le canal « Absences » est supprimé.
- **US-41 Hachures d'absence** : la lettre du jour n'est plus hachurée ; les hachures descendent jusqu'en bas du bloc semaine, quel que soit le nombre de gommettes des autres jours.
- **US-42 Absences repliées pendant la saisie** : dès que le formulaire est utilisé (nom, dates, modification, bouton +), la liste des absences se replie en une ligne ; elle revient à l'enregistrement ou à l'annulation (nouveau bouton « Annuler la saisie »). Depuis la 0.8.1 : par le menu, l'écran montre un bouton **Nouvelle absence** qui ouvre le formulaire (et revient après Ajouter ou Annuler) ; depuis le bouton + de l'accueil, le formulaire est ouvert, curseur dans le nom ; Annuler ferme le clavier.
- **US-43 Glisser sur le calendrier** : vers la gauche, semaine (ou mois) suivante ; vers la droite, précédente. Seulement sur la zone calendrier ; un toucher reste un toucher de jour.
- **US-44 Notifications par tâche** : le rappel du jour devient un résumé (« 3 tâches aujourd'hui ») plus une notification par tâche, groupées. Boutons **Fait**, **Décaler** (date flexible du jour seulement, si un décalage est encore permis : 2 au plus, jamais sur l'occurrence suivante ni dans une absence ; il compte dans la limite) et **Déjà faite** (tâche décalée). La notification de décalage est celle de la tâche.
- **US-45 Légende des absences** : sous le calendrier, les absences de la période affichée avec leurs hachures ; bouton **Masquer**, et l'app s'en souvient.
- **0.7.1** : sur l'écran Absences, le formulaire « Nouvelle absence » est **tout en haut**, au-dessus de l'explication et de la liste, pour rester visible clavier ouvert ; une modification lancée depuis la liste remonte au formulaire.
- Outils de test : l'**heure** de l'app se règle (voir plus bas). Pas de changement de schéma de base (reste v4) ni du format d'export.

## Incrément 8 : catégories (0.8.0)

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

## Incrément 9 : Motivation A (0.9.0)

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

## Incrément 10 : formulaire date / créneau (0.10.0)

D'après les maquettes validées le 17 déc. (variante A).

- **US-61 Date ou créneau au calendrier** : le calendrier est dans le formulaire. Touchez **1 jour** pour une date fixe, **2 jours** pour un créneau (premier et dernier, dans n'importe quel ordre) ; un 3ᵉ toucher recommence, retoucher la date seule la désélectionne, lien **Effacer**. La 1ʳᵉ date reste choisie quand on change de mois. Jours passés en gris clair : ceux du mois en cours restent touchables pour commencer un **créneau en cours** (règle gardée le 17 déc.), mais une **date seule passée est refusée** (message, Enregistrer gris) ; mois précédents fermés, sauf la date d'origine d'une tâche modifiée. Aujourd'hui cerclé. Mensuel à partir du 29 : « Le 31 du mois (ou le dernier jour) ». Une nouvelle tâche s'ouvre **sans date** (décision du 17 déc.) : Répétition et Faisable hors domicile grisés, Date ferme masquée (affichée seulement pour une date fixe), Enregistrer gris. Le bouton + ouvre le calendrier sur le mois de la période affichée. Résumé : « Date fixe : jeudi 24 décembre », « Créneau : du lundi 21 au mercredi 30 déc. · 10 jours ».
- **US-62 Répétition en onglets** : Aucune / Semaines / Mois. Semaines : compteur « Chaque semaine » à « Toutes les 52 semaines ». Mois : « Le 24 du mois » ou « Le 4e jeudi ». Un rythme impossible pour la longueur du créneau est expliqué et bloque l'enregistrement (« − » bloqué au minimum de semaines).
- **US-63 3 prochaines occurrences** : lien « Afficher les 3 prochaines occurrences » sous le résumé, avec une répétition (sans tenir compte des absences).
- **US-64 Absences dans le calendrier** : jours hachurés et légende « Absence prévue (26–29 déc.) » (devenue une astuce en 0.11.0). Une date fixe dans une absence, ou un créneau entièrement dans des absences, coche **Faisable hors domicile** d'office ; l'interrupteur est verrouillé et un toucher affiche « Impossible de décocher… ».
- **Choix de la PR 20 tranchés** : une tâche compte pour son **jour prévu** dans les statistiques (date fixe : cochée en avance, elle compte pour le jour à venir ; **créneau : jour où il a été fait**) ; accueil par priorité **retour d'absence › 1er du mois › lundi › retard**, « Bon retour » à la **1re ouverture après l'absence** (toute cette journée) ; petit mot après une tâche **tiré au hasard**, sans le nom de la tâche ; « Moins de poussière, plus de fierté ? » et « Vous en faites déjà beaucoup, ça compte. » et « Pas besoin de perfection, juste de régularité. » remplacent trois anciens messages (genrés ou avec « bravo ») ; **points ronds gris clair aussi en vue semaine** (et dans la liste du jour).
- Statistiques : variante A gardée (absences hachurées), bascule A/B retirée. Absences : le texte « hachures / » à côté de la croix est retiré, l'échantillon reste.
- Outils de test : **Générer un historique** crée 100 tâches (≈ 70 faites dont certaines après 1 ou 2 décalages, ≈ 25 manquées, 5 en retard aujourd'hui). Base inchangée (v5), export inchangé.

## Incrément 11 : badges (0.11.0)

D'après les maquettes, décisions et textes validés le 17 déc.

- **BAD-01 Moteur** (`core` `BadgeEngine`, `BadgeCatalog`) : 50 badges (12 « Chaque année » S01–S12, 30 surprises R01–R30, 8 Héritage H01–H08). Jour **prévu** pour les périodes, heure réelle pour R09/R13/R14, jour réel pour R02 ; journée « tout est fait » = au moins 1 tâche prévue ce jour, toutes faites ; semaine pleine lundi–dimanche ; « avant 9 h » = 4 h–9 h, « après 20 h » = 20 h–4 h. Un badge gagné ne se perd jamais.
- **BAD-02 Tirage** : 12 surprises tirées à la 1re ouverture de l'année parmi celles **gagnables sur une année complète** avec les tâches actives, quel que soit le temps restant (série 2026 normale) ; moins s'il n'y en a pas assez ; à partir de septembre, une surprise devenue impossible est remplacée sans bruit.
- **BAD-03 Stockage et sauvegarde** : base v6 (tables `badge`, `badge_draw`), export **format 3** (badges, tirages, date de début = création de la plus ancienne tâche). Une sauvegarde plus ancienne s'importe : badges recalculés.
- **BAD-04 Galerie** (menu › Badges, après Statistiques), **BAD-05 Fiche**, **BAD-06 Popin** juste après la coche ou à l'ouverture suivante, **BAD-07 Animations** (visuels WebP rendus des SVG validés par `tools/badges/`, coupées si « supprimer les animations »), **BAD-08 Outils de test** : débloquer, effacer, refaire le tirage.
- **FORM-01** : toucher hors du champ « Nom » ferme le clavier. **FORM-02** : zone sous le calendrier : astuce (une autre à chaque ouverture), hachures expliquées si le mois a une absence, erreur de date en rouge avec la date fautive cerclée.

## Incrément 12 : éclat et personnalisations (0.12.0)

D'après les choix et la maquette validés le 17 déc.

- **ECL-01 Paliers** (`core` `Eclat`) : palier calculé sur les badges gagnés cumulés (toutes années + Héritage) : 2 / 5 / 8 / 12 / 16 / 20 badges → paliers 1 à 6. Le palier retenu **ne redescend jamais** (seul « Effacer tous les badges » des Outils de test le remet à zéro).
- **ECL-02** palier 1 : gommette cochée en style sticker (liseré blanc, ombre, inclinée) devant « Bonjour », rond rose par défaut. **ECL-03** palier 2 : bande d'en-tête teintée pleine largeur jusqu'en haut de l'écran (accueil seulement), lavande par défaut. **ECL-04** palier 3 : collines pastel en bas de l'accueil ; palier 4 : fond chaud #FCF8EF partout. **ECL-05** palier 5 : pastels plus saturés sur toutes les gommettes (badges inchangés).
- **ECL-06** palier 3 : choisir la gommette de l'accueil (8 formes × 8 couleurs) ; **ECL-07** palier 6 : choisir la teinte de l'en-tête. Dans **Réglages › Éclat**, qui affiche aussi le niveau (« Éclat N · N badges ») ; rien n'est dit des paliers suivants.
- **ECL-08 Annonce, une seule fois** : « Hokori s'illumine un peu. » (+ « Nouveau : vous pouvez choisir … ») dans la popin de badge ; bandeau sur l'accueil seulement sans popin (mise à jour, import, palier forcé) ; plusieurs paliers d'un coup = une seule annonce. Puis petite animation (~1,5 s, une fois) de ce qui arrive : gommette qui « plop » avec une étincelle, bande qui apparaît puis reflet, collines qui montent du bas l'une après l'autre, couleurs en fondu ; coupée si « supprimer les animations ».
- **ECL-09 Interrupteur « Éclat »** (allumé par défaut) : éteint = design d'origine, choix gardés, rallumé sans nouvelle annonce.
- **ECL-10 Outils de test** : forcer le palier 0 à 6, revenir au calcul normal.
- **Sauvegarde** déplacée du menu vers **Réglages** (ligne « Sauvegarde » vers l'écran existant). Export **format 4** : prénom, interrupteur, gommette, teinte et palier le plus haut ; à l'import, le palier retenu est le plus haut des deux ; une sauvegarde plus ancienne (sans réglages) garde les réglages du téléphone.

## Incrément 13, PR 1 : finitions et fond (0.13.0)

D'après les retours sur la 0.12.0 et la maquette validée le 17 déc.

- **FIN-01** : la bande teintée de l'en-tête descend jusqu'au milieu du sélecteur Semaine / Mois (mesuré à l'écran, bandeaux compris).
- **FIN-02** : collines de 180 dp.
- **FIN-03** : prénom de 20 caractères au plus avec compteur ; bouton disquette (« Enregistrer le prénom ») sur la ligne du champ ; « Prénom enregistré. » remplace le texte d'aide jusqu'à la frappe suivante.
- **ECL-11** : au palier 5, choix du fond du bas de l'accueil (Collines / Gommettes) dans Réglages › Éclat ; exporté (format 5), collines par défaut et pour les sauvegardes plus anciennes.
- **ECL-12** : fond animé très légèrement en continu à partir du palier 5 (collines en houle 40 s / 55 s ; gommettes qui montent de 5 dp et tournent de 6° en 7 à 13 s), immobile si « supprimer les animations ». Le niveau affiché reste « Éclat 4 ».

## Incrément 13, PR 2 : créneaux (0.13.1)

Variante « badge Xj » choisie le 17 déc. (C1 à C4).

- **CRE-01** : un créneau à faire sans jour fixé n'a qu'une gommette, sur aujourd'hui, avec le badge des jours restants (aujourd'hui compris) en vue semaine.
- **CRE-02** : vue mois, même règle, gommette seule sans badge.
- **CRE-03** : créneau fait : une seule gommette verte, le jour où il a été fait (ramené dans le créneau s'il a été fait avant ou après).
- **CRE-04** : créneau à venir : gommette sur son 1er jour, badge de sa durée.
- **CRE-05** : créneau « domicile uniquement » pendant une absence : gommette sur le 1er jour libre à partir d'aujourd'hui ; le badge compte les jours restants, absence comprise.
- Inchangés : jour fixé, créneau en retard, créneau manqué ou annulé, « À faire aujourd'hui », dialogue du jour (le créneau y figure sur chacun de ses jours, pour fixer un jour).

## Incrément 13, PR 3 : rattraper une tâche manquée (0.13.2)

Choix M1 à M6 du 17 déc. (proposition retenue).

- **RAT-01 Rattraper depuis le dialogue du jour** : sur une manquée encore rattrapable, détail « Rattrapable jusqu'au JJ mois » et bouton « Je l'ai faite » (aucune autre occurrence ne l'a) ; toucher : faite maintenant, gommette verte, détail « Rattrapée le JJ mois à HH h MM » ; snackbar « Rattrapée : ça compte aussi. » avec « Annuler » (redevient manquée, même délai) ; les occurrences suivantes ne bougent pas.
- **RAT-02 Délai** : du jour où l'occurrence devient manquée (date fixe : le lendemain de sa date ; créneau : début de l'occurrence suivante ; choix « Manquée » d'une absence : le jour du choix) jusqu'au 7e jour suivant inclus, en journée Hokori ; au-delà, plus de bouton, sans message. Jour enregistré même si l'app n'a pas été ouverte ce jour-là.
- **RAT-03 Stats et badges** : compte au jour et à l'heure du rattrapage ; évalue les badges (popin) ; ne boucle pas une journée, une semaine ou un mois passés.
- **RAT-04 Sauvegarde** : base v7 (`missed_on`, `caught_up`), export format 6 ; import des formats 1 à 6 (sans marqueur : rien de rattrapé).

## 0.13.3 : sauvegarde Android maîtrisée

- La sauvegarde Android (Google et transfert vers un nouveau téléphone) garde la base (tâches, historique, absences, badges) et les réglages (prénom, éclat), mais plus l'état du rappel du jour (recalculé à l'ouverture) ni les réglages des outils de test. Règles dans `res/xml/data_extraction_rules.xml` (Android 12+) et `res/xml/backup_rules.xml` (Android 11 et moins).

## 0.13.4 : badges plus rapides avec un long historique

- Test de charge (T3) : 5 ans d'historique, environ 10 000 occurrences. Mesures sur la machine de CI : statistiques ≈ 5 ms ; calcul des badges après une coche 250 ms avant, ≈ 50 ms après ; 1re évaluation (tirage, remplacements, dates de gain) 900 ms avant, ≈ 450 ms après.
- Cause : chaque badge triait de nouveau tout l'historique, et le critère R01 (« reprendre après un oubli ») parcourait tous les oublis pour chaque tâche faite. Le moteur partage maintenant un seul historique trié par calcul ; R01 cherche par dichotomie. Les badges gagnés ne changent pas.
- Pas mesuré dans le cloud : la lecture de la base (≈ 10 000 lignes à chaque coche) et le fond animé (batterie), qui demandent un vrai téléphone.

## 0.13.5 : mise à jour sans désinstaller

- Clé de debug fixe dans le dépôt (`keystore/debug.keystore`) : toutes les APK debug ont la même signature, une version s'installe par-dessus la précédente. Jusqu'à la 0.13.4, chaque Release était signée par la clé aléatoire du runner de CI.
- CI : job « Mise à jour par-dessus la dernière Release » sur émulateur. Tant que la dernière Release date d'avant la clé fixe (≤ 0.13.4), il avertit et vérifie une installation neuve ; ensuite, une signature différente le fait échouer.

## Incrément 14 (lot C, maquettes validées le 18 déc.)

### 0.14.0 : icône de notification et hachures

- Icône de notification : carré à bords arrondis avec une coche évidée (`ic_notification.xml`, maquette « C ») ; remplacée en 0.14.5 par le rond coché.
- Vue Semaine : 2 dp de marge de chaque côté d'un jour, soit 4 dp entre deux jours hachurés voisins.

### 0.14.1 : calendriers uniformisés

- `ui/components/MonthCalendar` : grille commune au formulaire de tâche (`TaskDateCalendar`, qui garde sa zone d'aide) et au choix des dates d'une absence (`DateRangeDialog`). L'ancien `RangeCalendar` est supprimé.
- Carrés à coins arrondis de 12 dp (jour choisi, aujourd'hui, masque des hachures, jour fautif) ; bande de plage arrondie au lundi et au dimanche.
- Glisser horizontal (seuil 48 dp, comme l'accueil) : gauche = mois suivant, droite = précédent si permis.
- Absence : les absences en cours et à venir sont hachurées, sauf celle qu'on modifie.

### 0.14.2 : dialogue du jour compact

- `ui/home/DayActions.kt` : `DayActionSlots` (3 places fixes Fixer | Modifier | Faite, 56 × 48 dp, 6 dp d'écart, place vide gardée) et boutons à icône tracée (calendrier, crayon, coche) avec libellé court ; la description complète (« Marquer faite », « Fixer ce jour »…) sert à TalkBack et aux tests.
- « Faite » = bouton foncé ; il porte « Marquer faite » ou « Je l'ai faite » (rattrapage). « Retirer le jour fixé » remplace « Fixer » quand le jour est fixé.

### 0.14.4 : noms longs dans le dialogue du jour

- Retour de la 0.14.3 sur téléphone : les 3 boutons sur la ligne laissaient ~120 px au nom, coupé lettre par lettre. Variante A choisie le 18 déc. : nom et détail sur toute la largeur, `DayActionSlots` dessous, aligné à droite (colonnes inchangées).

### 0.14.3 : réglages des notifications

- `core` : `ReminderMode` (Morning, BeforeMoment, Fixed) passé à `ReminderPolicy.timeFor`/`decide` (défaut : Morning, comportement d'origine) ; `Stats.recentMoment` = moment préféré sur les 56 derniers jours.
- `app` : `UserSettings` (reminder_on, reminder_when, reminder_fixed_seconds, shift_notices_on) ; `DailyReminder` reçoit `enabled` et `mode` (rappel éteint : jour marqué traité sans notification, le passage suivant reste programmé) ; `Notifier` reçoit `shiftNotices` ; `ui/settings/NotificationSettings.kt` (bloc des Réglages, sélecteur d'heure Android `TimePickerDialog` 24 h) ; `notificationsBannerText` (règle du bandeau).
- Changer un réglage recalcule le prochain rappel ; si l'heure du nouveau mode est déjà passée et qu'un passage était prévu aujourd'hui, le rappel du jour part tout de suite (une seule fois par jour).

### 0.14.5 : icône de notification « rond coché »

- `ic_notification.xml` : disque plein avec la coche évidée (maquette « A » de l'inc.14), choisi le 21 déc. : le carré coché ressemblait trop à l'icône de mise à jour du système.

## 1.0.0 : première version signée (lot B, B11)

- `app/build.gradle.kts` : `signingConfigs.release` créé seulement si `HOKORI_KEYSTORE_FILE` est défini (CI : secret `HOKORI_KEYSTORE_BASE64` décodé) ; release `isMinifyEnabled` + `isShrinkResources` (R8, `-dontobfuscate` dans `proguard-rules.pro` pour des traces lisibles) ; debug `applicationIdSuffix = ".debug"`, nom « Hokori-debug » (`src/debug/res/values/debug_app_name.xml`), raccourci Outils de test vers le paquet `.debug`.
- `release.yml` publie `Hokori-X.Y.Z.apk` (release signée) et `Hokori-X.Y.Z-debug.apk`, et échoue si la release n'est pas signée ou l'est avec la clé de debug.
- `update_test.sh` : paquets précédent/nouveau en paramètres (changement de paquet = nouvelle app à côté, avertissement), variante non débogable sans inspection de la base ; le job installe aussi l'APK release signé (par-dessus la Release précédente quand elle en a un).

## 1.0.1 : raccourcis de l'icône (lot B, B12)

- `res/xml/shortcuts.xml` (raccourcis statiques, `meta-data` de MainActivity) : actions `OPEN_TASKS`, `NEW_TASK`, `NEW_ABSENCE` ; la variante debug remplace le fichier (paquet `.debug`, et « Outils de test » en 4e).
- `MainActivity.handle` mémorise l'action ; un `LaunchedEffect` repart de l'accueil puis ouvre l'écran (pile : Retour ramène à l'accueil). Nouvelle absence : `shortcutAbsenceSpan` (aujourd'hui → dimanche).

## 1.1.0 : finitions (créneaux dans le dialogue du jour, plus de « Bonne absence ! »)

- `core` `Planner.appearsOn` : créneau fait → seulement le jour fait ramené dans le créneau (coché en avance : 1er jour) ; manqué → seulement son dernier jour (avant le filtre des jours d'absence, pour ne jamais disparaître). Jour fixé, annulé, en retard, à faire : inchangés. `slotStickerDay` : manqué → dernier jour (une gommette rouge dans la grille). Maquette validée le 22 déc.
- `DailyReminder.sync` envoie toujours `showReminder` ; supprimés : `Notifier.showAbsenceStart`, `NotificationTexts.absenceStart`, `TaskRepository.absenceStartingToday`, `AbsenceCalendar.startingOn`.

## 1.2.0 : « Modifier la tâche » en blocs (PR 1 sur 2)

- `ui/create/EditTaskBlocks.kt` : blocs repliés (`BlockCard` : titre, valeur, chevron, état « ouvert / replié » pour TalkBack), un seul ouvert (`EditBlock`, `rememberSaveable`). Le nom en erreur garde son bloc ouvert ; une erreur de date ouvre le bloc « Date » quand aucun autre n'est ouvert. Maquette validée le 22 déc. (https://claude.ai/artifact/K7B9LWg2tkwtNcA6VTqTWL).
- `CreateTaskScreen` : le champ du nom et la section date deviennent des contenus partagés entre la création (inchangée) et les blocs. `RepetitionField(showLabel)`.
- Pas encore de sauvegarde automatique : « Enregistrer » reste (PR 2).

## 1.3.0 : « Modifier la tâche », sauvegarde automatique (PR 2 sur 2)

- `CreateTaskViewModel` : `committed` (dernières valeurs enregistrées, `EditSnapshot`), `changed(SavedWhat)` après chaque réglage ; la date attend `dateSaveDelayMs` (1,5 s) sans nouveau toucher ; `commitName` (perte du focus, Terminé, bloc « Nom » refermé, Retour) ; `flush` en quittant ; `undo` remet l'instantané d'avant et l'enregistre ; un `Mutex` garde l'ordre des écritures. Rien n'est écrit sans date, avec une erreur de planification ou un nom invalide.
- `CreateTaskScreen` : en modification, plus d'« Enregistrer » ; phrase « Chaque changement est enregistré tout de suite. » ; barre `UndoBar` 5 s ; `BackHandler` qui enregistre ce qui attend.
- Écart avec la maquette : un nom « déjà pris » n'est pas refusé, car Hokori n'a pas de règle de nom unique pour les tâches (la création accepte deux tâches du même nom).

## 1.3.1 : badges R05 et S12 (point F6 du 22 déc.)

- `core` `BadgeEngine` : R05 compte `alreadyDone` (« Déjà faite » ou coche d'un jour passé) et n'est plus réservé aux dates flexibles au tirage ; S12 par saison astronomique (`season` : 20 mars, 21 juin, 22 septembre, 21 décembre). Textes des critères mis à jour dans `BadgeCatalog`.
- `TaskRepository.markDone(fromPastDay)` écrit `already_done` ; `HomeViewModel.markDone(fromDay)` le passe quand le jour du dialogue est avant aujourd'hui.
- Restent du point F6 : S11 inchangé, pas de limite des badges horaires, point « tâches rattrapées » à préparer (Q6).

## 1.4.0 : F5 tâche saisonnière ou en pause, données (PR 1 sur 2)

- `core` `Activity` : saison (`seasonMonths`, mois entiers ; null = toute l'année ; masque de bits en base) et pause (`resumeOn`, premier jour actif, obligatoire). `allows(start)` : une période n'existe que si elle commence dans la saison et à partir de la reprise. `OccurrenceEngine.initialSpans` / `extensionSpans` / `reschedule` prennent l'activité (un créneau en cours en pause est supprimé, jamais manqué). Maquette validée le 22 déc. (https://claude.ai/artifact/8abnQTWaeAbGJQcVy617hk).
- `app` : base v8 (`task.season_months`, `task.resume_on`, `MIGRATION_7_8`), `TaskRepository.createTask/updateTask(activity)`, `extendHorizon` suit l'activité ; sauvegarde format 7. Badges : rien à changer, l'année théorique du tirage part des occurrences à venir, donc une pause ne compte pas.

## 1.5.0 : F5 tâche saisonnière ou en pause, écrans (PR 2 sur 2)

- Bloc « Activité » (`ActivityField`) en modification d'une tâche récurrente : onglets Toute l'année / Saison / En pause, 12 mois à toucher, date de reprise par le sélecteur de date Android (à partir de demain). Saison sans mois ou pause sans date : bloc en rouge, rien d'enregistré. `CreateTaskViewModel` : `activityMode`, `seasonMonths`, `resumeOn`, `SavedWhat.ACTIVITY`.
- Mes tâches : `ActivityFormat.list` / `dormant` (estompée à 55 %, à sa place, décision du 22 déc.). Textes en Kotlin dans `ui/ActivityFormat.kt`, comme `Format.kt`.
- Pas de saison ni de pause à la création (la maquette ne montre que la modification).

## 1.6.0 : F3 historique d'une tâche

- `core` `TaskHistory.of(taskId, records, today)` : total, année en cours, moment habituel (`Stats.favoriteMoment`, seuil 20), 12 mois glissants (jour retenu par les statistiques, `DoneRecord.plannedDay`), réalisations de la plus récente à la plus ancienne avec les repères « en avance » (faite avant son jour prévu ou fixé, hors rattrapage) et « rattrapée ». Maquette lot D validée le 22 déc. (https://claude.ai/artifact/8abnQTWaeAbGJQcVy617hk).
- `app` : `TaskRepository.observeTaskHistory(id)` (null pour une tâche supprimée), écran `ui/history/HistoryScreen` ouvert par `HistoryButton` (horloge dessinée, décision du 22 déc. : bouton en haut à droite de « Modifier la tâche » au lieu du lien sous le nom). Le nom et la date en attente sont enregistrés avant d'ouvrir l'historique.

## 1.7.0 : F8 thème sombre

- `ui/theme` `Palette` (claire / sombre) fournie par `LocalPalette`, lue par `palette` dans tous les écrans ; maquette validée le 18 déc. (https://claude.ai/artifact/XRencCEET2mieJBrndZr9W) : fond #171B24, cartes #232835, texte #ECEEF3, secondaire #A3AABA, boutons #C9CDD8, gris annulé #5E6475 ; bande 16 % et collines 12–20 % du pastel ; hachures en blanc translucide ; pastels, statuts et badges inchangés.
- `UserSettings.appearance` (`Appearance` : SYSTEM par défaut, LIGHT, DARK), non exporté ; `MainActivity` choisit le thème et le style des barres système. Livré en plusieurs PR (palette + accueil, formulaire, autres écrans + réglage), l'app restant claire jusqu'à la dernière.

## 1.8.0 : surprise R31 « Jamais trop tard »

- Point « tâches rattrapées » tranché le 22 déc. (https://claude.ai/artifact/KhNgfHT6MRduACAtZJQFFE) : règles du rattrapage inchangées (7 jours, compté au jour du rattrapage, créneau sur son dernier jour, rien dans le rappel) ; une nouvelle surprise, 5 rattrapées dans l'année civile.
- `core` : `BadgeCatalog` R31 (texte en clin d'œil à Retour vers le futur, choisi par l'utilisateur) ; `BadgeEngine` compte les réalisations `caughtUp` de la série. Tirage : seulement si une tâche a déjà été rattrapée (un rattrapage ne se prévoit pas, comme les absences de R29) ; remplacement de septembre : atteignable s'il reste environ un mois par rattrapage manquant.
- Visuel validé le 22 déc. (objets sans visage, voiture générique et non une vraie DeLorean) : sources dans le dossier badges du projet (`generer_surprises.py`, `prototype_animation_surprises.js`), assets régénérés par `tools/badges`.

## 1.9.0 : « Tout est fait pour aujourd'hui »

- Première pièce des paliers 7 à 16 de l'éclat (maquette https://claude.ai/artifact/9HKhuNHwcQFFNDBSsZwuFz) : le message est pour tous, son animation viendra au palier 8.
- `core` : `DayDone.isAllDone` (règle S08 des badges, plus : un créneau en retard ou à son dernier jour retient le message).
- `app` : `TaskRepository.observeDoneOn` (faites entre 4 h et 4 h, rattrapages et prises d'avance compris) ; `HomeUiState.allDone` et `doneToday` ; `AllDoneCard`, `DoneTodayRow`.

## 1.10.0 : étincelles à la coche (éclat, palier 7)

- `core` : `Eclat.MAX_PALIER` suit le dernier palier codé (7 ici) ; un palier n'est annoncé que s'il montre quelque chose.
- `app` : `Sparks.kt` ; un calque par-dessus l'accueil, car la ligne cochée peut disparaître avant la fin. Depuis la fenêtre du jour, elles partent de la gommette du calendrier (`sparkAnchor`).

## 1.11.0 : écran Détail (éclat, palier 7)

- `core` : `Detail.kt` ; une occurrence manquée compte à sa date (dernier jour d'un créneau), une faite au même jour que dans les Statistiques.
- `app` : `DetailScreen`, `DetailViewModel` ; le lien ne dépend que du palier atteint, pas de l'interrupteur « Éclat ».

## 1.12.0 : animation de fin de journée (éclat, palier 8)

- `core` : `EclatFinale` ; `app` : `Finale.kt`. Le jour joué est retenu dans les réglages (non exporté) ; l'animation attend 0,9 s, la fermeture d'une popin de badge et l'arrivée d'un nouvel éclat.

## 1.13.0 : éclat, paliers 9 à 12

- `core` : `SparkChoice` (forme, gommette, couleur). `app` : motif dessiné dans `headerBand`, `Palette.tint(…, vivid)`, `rememberStickerSheen`. Le décor sombre des paliers 9 et 10 est déduit des couleurs claires, sans maquette.

## 1.14.0 : éclat, paliers 14 et 15

- `core` : `Eclat.SILENT_PALIERS`. `app` : `EclatDecor` enveloppe les écrans dans `MainActivity` ; la bande défile avec le contenu depuis la 1.15.1. Le palier 16 n'est pas défini.

## 1.14.1 : retours de test (tâches, mode sombre)

- `app` : `DarkModeSection` (Réglages) et `paletteBetween` (Theme.kt) : trois groupes de couleurs animés l'un après l'autre, 0,6 s au total. `EditTaskBlocks` : catégorie en deuxième bloc.
- Éclat : `SwipeToDoneRow` dessine elle-même ses étincelles, au rythme du glissement, et ne coche qu'une fois la ligne au bout (ou si l'accueil est quitté en route). `rememberFinale` ne note la fin de journée comme vue qu'à la fin de l'animation. `EclatDecor` couvre aussi le formulaire de tâche.
- Outils de test : changer de jour ou « Rejouer la fin de journée » oublie que l'animation a été vue.

## 1.14.2 : retours de test sur l'éclat

- `app` : `OpaqueControls.kt` (couleurs pleines des champs, boutons et puces), `Modifier.overDecor` (blocs de la création au palier 15), bande d'en-tête dessinée derrière la liste de l'accueil (`headerBand`).

## 1.15.0 : coche, soleil et vagues

- Coche en glissant : « Tâche terminée ! », puis squelette et étincelles (palier 7), la carte « Tout est fait » attend leur fin.
- Fin de journée : soleil d'un bord à l'autre (3,6 s), vagues jusqu'à mi-écran (5,5 s).
- Vagues du bas : deux tons de la couleur de l'en-tête.

## 1.15.1 : l'en-tête défile avec le contenu

- Bande d'en-tête : défile avec le contenu sur l'accueil (`LazyListState.bandBottom`) et les écrans du palier 15 (`rememberDecorScroll`) ; fond du bas fixe.

## 1.15.2 : le même en-tête sur tous les écrans

- En-tête commun à tous les écrans sauf l'accueil : « Retour », titre, lien d'ajout ; Catégories défile en entier.
- `app` : `ScreenHeader` et `ScreenPage` (`ui/components/ScreenPage.kt`) ; la bande du palier 15 prend la hauteur mesurée de l'en-tête (`rememberDecorHeader`).

## 1.16.0 : l'absence a sa page

- La page d'une absence remplace le formulaire replié de Mes absences (US-26, US-42) et la fenêtre du calendrier.
- Modification enregistrée au fil de l'eau : le nom à la fermeture du clavier, les dates dès le deuxième jour touché, ou après 1,5 seconde pour un seul jour. « Annuler » pendant 5 secondes.
- Le clavier reste fermé à l'ouverture, y compris depuis le bouton +.

## 1.17.0 : la catégorie a sa page

- La page d'une catégorie remplace la fenêtre de l'incrément 8 (US-46, US-48), y compris depuis le formulaire de tâche.
- Modification enregistrée au fil de l'eau : la forme au toucher, le nom à la fermeture du clavier. « Annuler » pendant 5 secondes.
- Essayer plusieurs formes ne change pas les couleurs pour de bon : elles repartent toujours de celles de l'ouverture de la page.

## 1.18.0 : passe d'ergonomie

- Toucher une tâche de « À faire aujourd'hui » l'ouvre ; une tâche déjà faite n'est pas touchable.
- « Retour » pendant une création (tâche, absence, catégorie) pose la même question.
- La fenêtre de date de la pause est remplacée par le calendrier commun, absences hachurées comprises.
- Le prénom s'enregistre à la frappe.
