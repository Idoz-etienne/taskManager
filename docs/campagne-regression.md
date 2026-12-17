# Campagne de régression

Mise à jour : 0.9.0 (incrément 9 « Motivation A » : statistiques, messages bienveillants, hachures et pointillés).

## 1. Partie automatique

Workflow GitHub **Régression** (Actions › Régression › Run workflow ; automatique le lundi 6 h sur `main`) :

| Lot | Contenu | Où |
|---|---|---|
| Tests unitaires moteur | Règles de gommettes, semaine, récurrences, créneaux, modification, retards et décalages, heure du rappel, « Déjà faite », absences et conflits, sélection de plage, grille du mois, message du jour, choix de gommette, bouton +, pas de date passée, prise d'avance, journée qui commence à 4 h, ordre d'affichage, Décaler, catégories, statistiques, messages bienveillants | `core/src/test` |
| Tests unitaires app | Dépôt Room, ViewModels, export et import JSON, notifications et alarmes, réglages (Robolectric) | `app/src/test` |
| Tests système | Scénarios bout en bout sur émulateur API 26, 30 et 34, dont notifications réelles et une vraie alarme Android | `app/src/androidTest` |
| Migration de base | Base v1 avec données → v2, v2 → v3, v3 → v4, v4 → v5, puis utilisation normale | `DatabaseSchemaTest` |

Critère de sortie : 0 échec sur les trois versions d'Android. La correspondance test ↔ user story est dans le README.

## 2. Partie manuelle (téléphone réel)

À dérouler avant de garder une version au quotidien. Ces points ne sont pas couverts ou seulement simulés en automatique.

| # | Vérification | US | Pourquoi manuel |
|---|---|---|---|
| M1 | Installer la nouvelle version **par-dessus** l'ancienne : les tâches existantes sont toujours là | T-01 | Vraie mise à jour d'APK (l'automate teste la migration, pas l'installation) |
| M2 | Créer « Balai », créneau lun.–dim., chaque semaine : gommette sur les 7 jours, « Il vous reste X j » | US-04, US-14 | Rendu visuel |
| M3 | Toucher mercredi › Fixer ce jour : une seule gommette, **contour noir** ; semaine suivante inchangée | US-15 | Rendu du contour |
| M4 | Tâche « le 31 de chaque mois » : visible le 28 février / le 30 avril | US-03 | Contrôle visuel du cas limite |
| M5 | Modifier une tâche faite la semaine dernière : l'historique reste vert | US-09 | Lecture humaine |
| M6 | Supprimer une tâche : elle disparaît de « Mes tâches » ; la gommette est réattribuée à la tâche suivante créée | US-10 | — |
| M7 | Sauvegarde › Exporter vers **Téléchargements** puis vers **Google Drive** : fichier ouvrable, lisible, avec `formatVersion` | US-34 | Le sélecteur de fichiers système est simulé dans les tests |
| M8 | Rotation de l'écran pendant la saisie d'une tâche et pendant une modification : rien n'est perdu ni dupliqué | — | Robustesse |
| M9 | Créer une tâche flexible pour aujourd'hui sans la faire ; le lendemain, ouvrir l'app : elle est dans « À faire aujourd'hui » (« Décalée du … »), **fantôme pointillé** sur la veille | US-20 | Vrai passage de minuit, rendu du pointillé |
| M10 | Même chose avec une **date ferme** : rouge le lendemain | US-21 | Vrai passage de minuit |
| M11 | Laisser l'app **ouverte** au passage de minuit (écran allumé) : la liste du jour change d'elle-même dans la minute | US-19 | Horloge réelle |
| M12 | Créneau lun.–mer. non fait : le jeudi, gommette pleine **contour pointillé** sur jeudi seulement, en tête de liste ; un swipe la rend verte sur lun.–mer. | US-22 | Rendu visuel |
| M13 | Installer 0.3.0 par-dessus 0.2.0 avec des tâches : elles sont toutes en date flexible, rien n'a bougé | T-01, US-05 | Vraie mise à jour d'APK |
| M14 | Installer 0.4.0 : bandeau « Notifications coupées » (Android 13+) › Activer › Autoriser : le bandeau disparaît | US-23 | Boîte de dialogue système |
| M15 | Sans alarme de réveil, une tâche prévue demain : notification à **9 h 30**, téléphone verrouillé depuis la veille | US-23 | Vraie veille (Doze), vraie heure |
| M16 | Réveil réglé demain 7 h 10 dans l'appli Horloge : la notification arrive à **7 h 10** (avec la sonnerie) | US-24 | Appli réveil réelle (certaines ne déclarent pas leurs alarmes) |
| M17 | Jour sans tâche : **aucune** notification | US-23 | Vraie journée |
| M18 | Redémarrer le téléphone la veille : le rappel arrive quand même le lendemain | US-23 | Vrai redémarrage |
| M19 | Tâche flexible non faite : le lendemain, notification « décalée » ; **Déjà faite** depuis le volet : gommette verte sur la veille, plus de fantôme | US-25 | Volet de notifications réel |
| M20 | Toucher le rappel alors que l'app est sur « Mes tâches » : ouverture sur l'accueil, liste du jour | US-23 | Volet de notifications réel |
| M21 | Installer 0.5.0 par-dessus 0.4.0 avec des tâches : toutes « domicile uniquement », rien n'a bougé | T-01, US-06 | Vraie mise à jour d'APK |
| M22 | Déclarer deux absences : hachures lisibles et de directions différentes dans la semaine, rappelées dans la liste | US-27 | Rendu visuel |
| M23 | Sélecteur de plage (créneau puis absence) : 1er jour puis dernier jour, plage surlignée ; changer de mois | US-04, US-26 | Ergonomie tactile |
| M24 | Absence sur un créneau hebdomadaire et une tâche mensuelle : gommette grise ; écran des conflits ouvert, « Après » pré-coché ; toucher une option grisée explique pourquoi | US-29, US-31 | Lecture humaine |
| M25 | Laisser un conflit sans réponse jusqu'à la date de l'occurrence : le choix pré-coché est appliqué, le bandeau disparaît | US-32 | Vrai passage des jours |
| M26 | Premier jour d'une absence : notification « Bonne absence ! » à l'heure du rappel ; les jours suivants, aucune notification (sauf tâche faisable hors domicile) | US-33 | Vraie journée, volet réel |
| M27 | Notification « N conflits à arbitrer » : un appui ouvre l'écran des conflits | US-33 | Volet de notifications réel |
| M28 | Vue mois sur le téléphone : grille lisible, jours voisins estompés, hachures et gommettes distinguables (3 + « +N ») | US-16 | Rendu visuel |
| M29 | Réglages › prénom : « Bonjour …, » ; le lendemain, le message a changé | US-17 | Vrai changement de jour |
| M30 | Choisir une gommette : les gommettes prises sont bien reconnaissables ; elle apparaît partout (semaine, mois, liste) | US-07 | Rendu visuel |
| M31 | Bouton + depuis la semaine suivante et depuis un autre mois : dates proposées correctes | US-18 | Ergonomie |
| M32 | Exporter vers **Google Drive**, désinstaller, réinstaller, **Importer** depuis Drive : tâches, historique et absences retrouvés | US-34, US-35 | Vrai sélecteur de fichiers, vrai changement de téléphone |
| M33 | Importer un fichier qui n'est pas une sauvegarde (photo, texte) : refusé, données intactes | US-35 | Vrai sélecteur de fichiers |
| M34 | Nouvelle tâche : dans le calendrier du formulaire (0.10.0), les jours passés du mois sont en gris clair : une date seule passée affiche un message et bloque Enregistrer, un 2ᵉ jour à venir en fait un créneau en cours enregistrable ; « Mois précédent » est inactif sur le mois en cours ; une tâche ancienne se modifie (nom, récurrence) sans erreur | US-01, US-04, US-09, US-61 | Rendu visuel |
| M35 | Toucher le jour d'une tâche hebdomadaire prévue dans 3 jours › **Marquer faite** : gommette verte ; la fois suivante (dans 10 jours) n'offre pas le bouton ; « Annuler » juste après la remet à faire ; rouvrir le jour : aucun bouton pour la décocher | US-36 | Geste et rendu |
| M36 | Cocher en avance une tâche prévue demain ; le lendemain : pas de rappel pour elle, rien dans « À faire aujourd'hui » | US-36, US-23 | Vrai passage de 4 h, vraie notification |
| M37 | **Frontière de 4 h** : dérouler les scénarios H1 à H22 de [scenarios-frontiere-4h.md](scenarios-frontiere-4h.md) avec les Outils de test, et au moins une fois en vrai : cocher une tâche du jour vers 1 h du matin | US-38 | Vraie nuit, vrai réveil |
| M38 | Rappel du jour avec 3 tâches (flexible, ferme, créneau) : un résumé et 3 notifications groupées ; **Fait** et **Décaler** depuis le volet et depuis l'écran verrouillé ; Décaler absent pour la date ferme et le créneau | US-44 | Rendu du groupe selon la surcouche Android du téléphone, écran verrouillé |
| M39 | Glisser sur le calendrier (semaine puis mois) : change de période ; glisser sur la liste du jour : coche seulement ; défiler verticalement : pas de changement de semaine | US-43 | Geste réel, sensibilité |
| M40 | Semaine avec une absence et un jour chargé (3 gommettes) : hachures sous la lettre du jour, jusqu'en bas du bloc ; légende sous le calendrier, Masquer, fermer et rouvrir l'app : toujours masquée | US-41, US-45 | Rendu visuel |
| M41 | Absences (menu › Absences) : le formulaire « Nouvelle absence » est en haut de l'écran (0.7.1) ; commencer à saisir une absence avec 2 absences existantes : la liste se replie, nom, dates et bouton Ajouter visibles clavier ouvert ; modifier une absence de la liste remonte au formulaire ; Ajouter ou Annuler : la liste revient | US-42 | Clavier réel, petite hauteur d'écran |
| M42 | Créer une absence qui crée un conflit : aucune notification ; l'écran des conflits s'ouvre et le bandeau reste sur l'accueil | US-40, US-31 | Vraies notifications |
| M43 | **Mise à jour 0.7.0 → 0.8.0 sur le téléphone** (sans désinstaller) : toutes les tâches, l'historique et les absences sont là, toutes « Sans catégorie », gommettes inchangées | incrément 8 (migration v5) | Vraie base de l'utilisateur |
| M44 | Créer 3 catégories (Cuisine, Salon, Salle de bain), y ranger ses tâches, dont une avec le bouton **+** au début des catégories du formulaire (clavier ouvert sur le nom) (puis 6 catégories : 2 lignes, défilement vers la droite) : formes lisibles dans les puces et la liste ; Mes tâches montre les sections puis « Sans catégorie » ; filtrer sur chaque catégorie | US-46 à US-50 | Rendu, ergonomie des puces qui défilent |
| M45 | Changer la forme d'une catégorie : ses gommettes changent partout (semaine, mois, liste du jour, notifications), sauf la tâche dont on avait changé la gommette à la main ; supprimer la catégorie : tâches « Sans catégorie », gommettes inchangées | US-49, US-51 | Rendu sur tous les écrans |
| M46 | Exporter puis importer : catégories et rangement retrouvés | US-52 | Vrai sélecteur de fichiers |
| M47 | Menu ☰ : Tâches, Catégories, Absences, Sauvegarde, Réglages (Conflits à arbitrer en tête s'il y en a) ; chaque entrée ouvre le bon écran | incrément 8 (libellés) | Lecture du menu |
| M48 | Absences par le menu : un bouton « Nouvelle absence », pas de formulaire ; le toucher ouvre le formulaire ; « Annuler la saisie » le referme et **ferme le clavier**. Par le + de l'accueil › Nouvelle absence : formulaire ouvert, **clavier ouvert sur le nom** | US-26, US-42, US-18 (0.8.1) | Vrai clavier |
| M49 | Outils de test › **Générer un historique**, puis menu › **Statistiques** : total, semaine, mois, année cohérents avec le calendrier ; barres sur 8 semaines ; catégories ; top 3 ; moment préféré. Cocher une tâche puis **Annuler** : les compteurs suivent. Depuis la 0.10.0, une tâche compte pour son **jour prévu** : cochée en avance pour la semaine suivante, elle n'entre pas dans « cette semaine » ; une date flexible faite en retard compte pour son jour (décalé) ; un créneau compte pour le jour où il a été fait | US-53 à US-56 | Lecture humaine, vraie heure |
| M50 | Avec une absence dans les 8 dernières semaines : les jours d'absence sont hachurés au pied des colonnes (variante A gardée le 17 déc. ; plus de bascule dans les Outils) | US-54 | Rendu visuel |
| M51 | Messages d'accueil (0.10.0) : priorité retour d'absence › 1er du mois › lundi › retard. Un lundi avec une tâche en retard : message du lundi. Fin d'absence puis **1re ouverture** plusieurs jours après : « Bon retour… » toute la journée, plus le lendemain. Jamais de reproche. Cocher plusieurs tâches : petit mot tiré au hasard, jamais deux fois de suite le même, sans le nom de la tâche | US-57, US-58 | Lecture du ton |
| M52 | Deux absences hachurées horizontalement et verticalement à côté d'une diagonale : même densité apparente, en semaine et en mois | US-59 | Rendu visuel |
| M53 | Vue mois **et vue semaine** (0.10.0), et liste du jour : créneau en retard (plein + points) et fantôme (points seuls) bien distincts, points ronds gris clair | US-60 | Rendu visuel à toutes les tailles |
| M54 | **Formulaire 0.10.0** : nouvelle tâche ouverte **sans date** (Répétition et Faisable hors domicile grisés, Date ferme masquée, Enregistrer gris) ; toucher 1 jour = date fixe (Date ferme apparaît), 2ᵉ jour = créneau (bande), 3ᵉ = nouvelle sélection ; retoucher la date seule la désélectionne ; « Effacer » ; changer de mois garde le 1er jour (créneau sur deux mois) ; bouton + depuis une autre période : calendrier sur son mois, sans date | US-61, US-18 | Geste réel, lisibilité du calendrier |
| M55 | Répétition : onglets Aucune / Semaines / Mois ; compteur « Chaque semaine » → « Toutes les N semaines » ; Mois : « Le 24 du mois » / « Le 4e jeudi » ; créneau de 10 jours en Semaines : explication, « − » bloqué à 2, Enregistrer gris tant que le rythme est impossible ; créneau de plus de 28 jours en Mois : explication | US-62 | Ergonomie |
| M56 | Lien « Afficher les 3 prochaines occurrences » (seulement avec une répétition) : dates justes pour une date fixe, des plages pour un créneau ; « Masquer » | US-63 | Lecture |
| M57 | Avec une absence : hachures et astuce « Les jours hachurés sont vos absences prévues (…) » (0.11.0) dans le calendrier du formulaire ; toucher un jour d'absence : « Faisable hors domicile » coché d'office, toucher l'interrupteur : message « Impossible de décocher… » ; créneau à moitié dans l'absence : pas coché d'office | US-64 | Rendu, compréhension |
| M58 | Modifier une tâche (date fixe, créneau, mensuelle 4e jeudi) : formulaire pré-rempli (jours, onglet, compteur, mode mensuel) ; tâche ancienne : sa date passée reste visible et permise | US-09, US-61 | Données réelles |
| M59 | **Badges 0.11.0** : 1re ouverture après la mise à jour avec un historique : popin « N NOUVEAUX BADGES » (S01, S02… déjà mérités) ; « Fermer » : elle ne revient pas ; menu › **Badges** (après Statistiques) : « N badges sur 24 » (ou moins de surprises si peu de tâches), silhouettes grises sans nom, pas de section Héritage tant qu'aucun badge Héritage | BAD-01, BAD-02, BAD-04, BAD-06 | Données réelles |
| M60 | Cocher la tâche qui fait gagner un badge : popin juste après (1 badge : grand + texte ; 2 : côte à côte ; 3–4 : grille ; 5+ : 3 badges + « +N » vers la galerie) ; toucher un badge : sa fiche par-dessus ; « Annuler » du bandeau après fermeture : le badge reste | BAD-06 | Enchaînement popin / bandeau |
| M61 | Coche depuis la notification (« Fait ») sans ouvrir l'app : popin à l'ouverture suivante | BAD-06 | Notification réelle |
| M62 | Fiche : grand badge animé à l'ouverture, nom, texte, « Comment : … », « Gagné le … », chip « Chaque année · 2026 » / « Surprise · 2026 » / « Héritage », « Rejouer l'animation », ✕ et toucher du voile ferment ; toucher une silhouette ne fait rien | BAD-05 | Rendu |
| M63 | Animations : gris → fond en cercle → élément ; Héritage : étoiles une à une ; plusieurs badges : l'un après l'autre ; Paramètres › Accessibilité › **Supprimer les animations** : badge final directement | BAD-07 | Rendu, fluidité |
| M64 | Sauvegarde : exporter (format 3), importer sur un téléphone vide : badges présents, pas de popin ; importer une sauvegarde 0.10.0 : badges recalculés, popin | BAD-03 | Fichier réel |
| M65 | **Formulaire 0.11.0** : nom en cours de saisie, toucher le calendrier / une catégorie / un onglet de répétition : clavier fermé, nom gardé ; zone sous le calendrier : astuce (change à chaque ouverture), hachures expliquées si le mois a une absence, date passée : message rouge à la place et date cerclée de rouge | FORM-01, FORM-02 | Geste réel, clavier |
| M66 | **Éclat 0.12.0** : mise à jour avec déjà ≥ 2 badges : bandeau « Hokori s'illumine un peu. » sur l'accueil (une seule fois, ✕ le ferme, « Choisir » ouvre les Réglages si une personnalisation est débloquée), puis animation de ce qui arrive ; ne revient pas à la réouverture | ECL-01, ECL-08 | Données réelles |
| M67 | Outils › Éclat › **Palier 1 à 6** l'un après l'autre : gommette cochée devant « Bonjour » (1), bande teintée jusqu'en haut de l'écran derrière la barre d'état (2), collines en bas sans cacher la dernière tâche ni le bouton + (3), fond chaud sur tous les écrans y c. popin et fiche des badges (4), gommettes plus vives dans semaine, mois, liste, Tâches, Catégories, formulaire, et 8 couleurs toujours bien distinctes du vert « fait » et du rouge « manquée » (5), choix de la teinte (6) | ECL-02 à ECL-05, ECL-07, ECL-10 | Rendu, écran réel |
| M68 | Cocher la tâche qui fait gagner le badge du palier : popin avec la ligne « Hokori s'illumine un peu. » ; « Fermer » : animation ~1,5 s (gommette qui « plop » + étincelle, bande + reflet, collines qui montent du bas, couleurs en fondu) jouée une fois, pas de bandeau ; avec **Supprimer les animations** : rendu final directement | ECL-08 | Rendu, fluidité, geste réel |
| M69 | Réglages › Éclat : choisir forme et couleur de la gommette, puis la teinte ; **éteindre** : design d'origine partout (accueil, fond, gommettes) ; **rallumer** : choix revenus, pas d'annonce ni d'animation | ECL-06, ECL-07, ECL-09 | Données réelles |
| M70 | Réglages › **Sauvegarde** : exporter (format 4, prénom et éclat) ; importer sur un téléphone à un palier plus bas : prénom, gommette, teinte repris, palier le plus haut gardé ; importer une sauvegarde 0.11.0 : réglages du téléphone gardés, palier jamais baissé | ECL-01 | Fichier réel |
| M71 | Menu ☰ : plus de « Sauvegarde » ; Réglages › Sauvegarde ouvre l'écran ; « ‹ Retour » revient aux Réglages puis à l'accueil | Sauvegarde | Navigation |
| M72 | **0.13.0** Palier 2 et plus : la bande teintée descend jusqu'au milieu du sélecteur Semaine / Mois, sans bandeau, avec le bandeau d'éclat, avec le bandeau de retour d'absence ; rotation de l'écran | FIN-01 | Rendu, écran réel |
| M73 | Réglages › prénom : 25 caractères tapés → 20 gardés, compteur « 20/20 » ; disquette : « Prénom enregistré. » à la place de l'aide, « Bonjour … » à jour ; nouvelle frappe : l'aide revient ; clavier « Terminé » enregistre aussi | FIN-03 | Clavier réel |
| M74 | Palier 5 (Outils) : Réglages › « Fond du bas de l'accueil », aperçus Collines / Gommettes ; Gommettes : l'accueil change ; le fond bouge à peine et en continu (collines ~40–55 s, gommettes 7–13 s), sans gêner la lecture ni la batterie ; **Supprimer les animations** : immobile ; palier 4 : pas de choix, collines 180 dp | ECL-11, ECL-12, FIN-02 | Rendu, fluidité |
| M75 | **0.13.1 Créneaux** : semaine avec 2 créneaux, un jour fixé, un créneau en retard et une absence au milieu : une seule gommette par créneau à faire, sur aujourd'hui avec « Xj » (absence : 1er jour libre, jours d'absence comptés) ; semaine suivante : sur le 1er jour, badge de la durée ; badge lisible sans chevaucher la gommette voisine (4 gommettes un même jour) ; mois : gommettes seules ; cocher un créneau : une gommette verte ce jour-là seulement ; toucher un autre jour du créneau : « Fixer ce jour » | CRE-01 à CRE-05 | Rendu, écran réel |

## 3. Historique

| Version | Incrément | Ajouts à la campagne |
|---|---|---|
| 0.1.0 | 1 | Création, semaine, swipe, identité Hokori |
| 0.2.0 | 2 | Récurrence, créneaux, jour fixé, Mes tâches, modification, suppression, export ; migration v1 → v2 |
| 0.3.0 | 3 | Date ferme / flexible, décalage et fantômes, manquées, créneau en retard, rattrapage ; migration v2 → v3 ; M9–M13 |
| 0.4.0 | 4 | Rappel quotidien (9 h 30 ou alarme du réveil), reprogrammation (redémarrage, changement d'alarme), notification de décalage et « Déjà faite », bandeau notifications coupées ; M14–M20 |
| 0.5.0 | 5 | Absences (hachures, liste, modification, suppression), faisable hors domicile, règles d'absence et conflits à arbitrer, choix par défaut à l'échéance, notifications d'absence, sélecteur de plage sur calendrier ; migration v3 → v4 ; M21–M27 |
| 0.6.0 | 6 | Vue mois, message d'accueil et réglage du prénom, choix de gommette, bouton + pré-rempli (tâche ou absence), import d'une sauvegarde ; pas de migration ; M28–M33 |
| 0.6.1 | correctif | Pas de tâche dans le passé (sélecteurs, validation, bouton +, modification d'une tâche ancienne) : `PastDateRulesTest`, `PastDateFormViewModelTest`, `PastDateScenarioTest` ; M34 |
| 0.6.2 | après MVP | Prise d'avance depuis la fenêtre du jour (US-36) : `AheadRulesTest`, `AheadRepositoryTest`, `AheadScenarioTest` ; M35–M36 |
| 0.7.0 | 7 (ergonomie) | Journée à 4 h, ordre d'affichage, heure de réalisation, plus de notification de conflit, hachures, absences repliées, glisser sur le calendrier, notifications par tâche (Fait / Décaler), légende masquable ; heure réglable dans les Outils de test : `AppDayTest`, `ErgonomieTest`, `DayBoundaryRepositoryTest`, `TaskNotificationsTest`, `ErgonomieViewModelTest`, `Increment7ScenarioTest` ; test système de la notification de conflit retiré ; M37–M42, D6 ; pas de migration |
| 0.7.1 | correctif | Formulaire « Nouvelle absence » en haut de l'écran Absences : `Increment7ScenarioTest.absences_formulaire_en_haut_de_l_ecran` ; M41 mis à jour ; pas de migration |
| 0.8.0 | 8 (catégories) | Catégories (gestion, formulaire, forme, Mes tâches groupé et filtré, export/import) : `CategoryRulesTest`, `CategoryRepositoryTest`, `CategoryViewModelTest`, `Increment8ScenarioTest` ; migration v4 → v5 ; menu sans « Mes » ; M43–M47 |
| 0.8.1 | correctif | Formulaire : bouton + au début, catégories sur 2 lignes au plus défilant vers la droite : `ChipRowsTest`, `Increment8ScenarioTest.formulaire_bouton_plus_au_debut_et_puces_sur_deux_lignes` ; écran Absences (bouton par le menu, focus depuis le +, clavier fermé à l'annulation) : 2 scénarios dans `Increment7ScenarioTest` ; focus du nom de catégorie ; M44 mis à jour, M48 |
| 0.9.0 | 9 (Motivation A) | Écran Statistiques, A/B des absences, messages bienveillants, hachures droites resserrées, pointillés de la vue mois ; Outils : A/B et historique fictif : `StatsTest`, `HistorySampleTest`, `EncouragementsTest`, `MotivationTest`, `Increment9ScenarioTest` ; confirmations de `DemoScenarioTest` et `AheadScenarioTest` lues en partie ; M49–M53, D7–D8 ; pas de migration |
| 0.10.0 | 10 (formulaire) | Formulaire date/créneau au calendrier, répétition en onglets, 3 prochaines occurrences, hors domicile d'office ; choix PR 20 (jour prévu, accueil, hasard, 2 messages, points gris partout) ; A/B retiré ; historique à 100 tâches : `TaskFormTest`, `TaskFormIncrement10Test`, `Increment10ScenarioTest`, `StatsTest`, `HistorySampleTest`, `EncouragementsTest`, `MotivationTest`, `DebugToolsTest` mis à jour ; scénarios système existants passés au calendrier intégré (`FormSteps`) ; M34, M49–M51, M53 mis à jour, M54–M58, D7 mis à jour, D8 retiré ; pas de migration |
| 0.11.0 | 11 (badges) | Moteur des 50 badges, tirage, galerie, fiche, popin, animations, sauvegarde v3, outils de test badges ; formulaire : clavier et zone d'aide : `BadgeEngineTest`, `BadgeAnimationTest`, `BadgeRepositoryTest`, `Increment11ScenarioTest`, `DatabaseSchemaTest` (migration v5 → v6), `TaskFormIncrement10Test` et `Increment10ScenarioTest` mis à jour ; popin coupée dans les scénarios précédents (`app.badgePopins = false`) ; M57 mis à jour, M59–M65, D8 |
| 0.12.0 | 12 (éclat) | Paliers d'éclat, gommette de l'accueil, bande d'en-tête, collines, fond chaud, pastels saturés, personnalisations, annonce et animation, interrupteur, sauvegarde v4 (prénom, éclat), Sauvegarde dans Réglages, outils « forcer le palier » : `core` `EclatTest`, `app` `increment12.EclatTest`, `Increment12ScenarioTest` ; formatVersion 4 dans les tests d'export, chemin Réglages › Sauvegarde dans `Increment2ScenarioTest` et `Increment6ScenarioTest` ; règle `NotificationsAllowed` remet l'éclat à zéro ; M66–M71, D9 ; pas de migration |
| 0.13.0 | 13, PR 1 (finitions, fond) | Bande jusqu'au sélecteur, collines 180 dp, prénom 20 car. + disquette, fond collines/gommettes animé au palier 5, sauvegarde v5 : `core` `EclatTest`, `app` `increment13.Increment13Test`, `Increment13ScenarioTest` ; formatVersion 5 dans les tests d'export, annonce du palier 6 dans `Increment12ScenarioTest`, bouton disquette dans `Increment6ScenarioTest` ; M72–M74 ; pas de migration |
| 0.13.1 | 13, PR 2 (créneaux) | Une gommette par créneau, badge « Xj » : `core` `SlotBadgeTest`, `Increment13Test` (jour de réalisation), `Increment13ScenarioTest.creneau_une_gommette_badge_et_absence` ; décomptes de gommettes mis à jour dans `Increment2ScenarioTest`, `Increment3ScenarioTest`, `Increment5ScenarioTest`, `Increment6ScenarioTest` ; M75 ; pas de migration |

## 4. Outils de test (APK debug)

Le menu « Outils de test » (appui long sur l'icône Hokori, APK debug seulement, voir le README) sert à dérouler plus vite les vérifications M9–M20 et M37 sans attendre 4 h ni 9 h 30. Ses propres tests automatiques (`SimulatedTimeTest`, `DebugToolsTest`, `DebugToolsSystemTest`) font partie de la partie automatique ; la CI vérifie aussi qu'il est absent de l'APK release.

| # | Vérification |
|---|---|
| D1 | Appui long sur l'icône Hokori : raccourci « Outils de test » ; une seule icône Hokori dans le tiroir d'applications |
| D2 | Créer une date flexible pour aujourd'hui, Outils › **+1 jour** : notification « décalée » ; Ouvrir Hokori : la tâche est dans la liste du jour avec un fantôme sur la veille ; **Déjà faite** depuis le volet : verte sur la veille |
| D3 | Avec une tâche du jour : **Réveil dans 2 min**, écran verrouillé : le rappel arrive environ 2 min plus tard |
| D4 | **Envoyer le rappel maintenant** sans tâche : message « Aucune tâche », pas de notification ; avec une tâche : notification « 1 tâche aujourd'hui » |
| D5 | **Tout remettre au réel** : la date de l'app redevient la vraie date ; l'APK release (`assembleRelease`) n'a pas le raccourci |
| D6 | **Aller à 1 h 00** : « Journée de l'app » = la veille de la date affichée, avec « (avant 4 h : encore la veille) » ; **Aller à** avec une heure tapée (ex. 02:30) ; heure illisible : message d'erreur ; **+1 h** / **−1 h** ; après **3 h 59**, attendre 1 à 2 min : la journée passe seule au lendemain |
| D7 | **Générer un historique** (0.10.0) : message « 100 tâches ajoutées … : ~70 faites, ~25 manquées, 5 en retard aujourd'hui » ; 4 tâches « (test) » dans Tâches ; sur les 10 dernières semaines, gommettes vertes (certaines avec fantômes), rouges, et 5 tâches en retard aujourd'hui ; Statistiques : seules les faites comptent ; supprimer les 4 tâches : elles quittent le top 3 mais restent dans le total |
| D8 | **Badges** (0.11.0) : **Débloquer tous les badges** puis Ouvrir Hokori : popin « +N », galerie pleine avec Héritage ; **Refaire le tirage des surprises** : message avec la liste des codes ; **Effacer tous les badges** : galerie vide, les badges mérités reviennent (popin) à l'ouverture suivante |
| D9 | **Éclat** (0.12.0) : **Palier 3** puis Ouvrir Hokori : bandeau, gommette, bande, collines, animation ; **Revenir au calcul normal** : le palier redevient celui des badges, jamais plus bas que le plus haut atteint ; **Effacer tous les badges** : éclat remis à zéro (design d'origine) |
