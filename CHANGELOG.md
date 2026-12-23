# Changelog

Toutes les versions de Hokori. Chaque version fusionnée sur `main` est publiée en GitHub Release (APK debug, avec le menu Outils de test), avec ces notes.

## [1.18.0] – passe d'ergonomie

**Nouveau**
- **Accueil** : toucher une tâche à faire aujourd'hui ouvre « Modifier la tâche ». Glisser la coche toujours.
- **Nouvelle tâche** : si vous avez commencé à saisir, « Retour » demande avant de tout perdre.
- **Mettre en pause** : la date de reprise se choisit sur un calendrier dans la page, sans fenêtre ni « Valider ».
- **Prénom** : plus de bouton disquette, il est enregistré à chaque lettre.
- **Détail** : le lien du haut s'appelle « ‹ Retour », comme partout.

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 11).

## [1.17.0] – la catégorie a sa page

**Nouveau**
- **Mes catégories** (nouveau titre) : la création et la modification s'ouvrent dans leur page, sans fenêtre par-dessus.
- **Modifier une catégorie** : la forme et le nom sont enregistrés tout de suite, avec « Annuler » pendant 5 secondes. Revenir à la forme d'origine rend leurs gommettes d'origine aux tâches.
- **Supprimer une catégorie** : lien rouge en bas de sa page, avec confirmation.
- **Retour** : si vous avez commencé à saisir une catégorie, l'app demande avant de la perdre.
- **Depuis le formulaire de tâche** : « + » ouvre la même page ; au retour, la catégorie créée est choisie et votre saisie est gardée.
- **Clavier** : il reste fermé à l'ouverture, comme dans les autres formulaires.
- **Annuler** : en quittant une tâche puis en en rouvrant une aussitôt, la barre « Annuler » de la première ne peut plus s'afficher sur la seconde.

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 11).

## [1.16.0] – l'absence a sa page

**Nouveau**
- **Mes absences** : « + Nouvelle absence » est un lien dans l'en-tête. La création et la modification s'ouvrent dans leur page, calendrier compris, sans fenêtre par-dessus.
- **Modifier une absence** : chaque changement est enregistré tout de suite, avec « Annuler » pendant 5 secondes, comme pour une tâche.
- **Supprimer une absence** : lien rouge en bas de sa page, avec confirmation ; il n'y a plus de croix dans la liste.
- **Retour** : si vous avez commencé à saisir une absence, l'app demande avant de la perdre.
- **Bouton + et raccourci** : la page « Nouvelle absence » s'ouvre directement, puis revient à l'accueil.
- **Conflits** : ceux créés en modifiant une absence s'ouvrent quand vous quittez la page.

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 11).

## [1.15.2] – le même en-tête sur tous les écrans

**Nouveau**
- **En-tête** : « Retour », le titre et le début du contenu sont à la même hauteur sur les 11 écrans, avec ou sans éclat. L'accueil garde le sien.
- **Palier 15** : aucun texte n'est plus à cheval sur la limite de la couleur, même avec de très grands caractères.
- **Téléphone étroit** : un titre à côté d'un lien d'ajout rapetisse au lieu de se couper sur deux lignes.
- **Catégories** : la page défile en entier, titre compris, comme les autres. Mes tâches garde la recherche et les filtres en place.
- **Historique d'une tâche** : le titre est « Historique », le nom de la tâche est dessous.

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 11).

## [1.15.1] – l'en-tête défile avec le contenu

**Nouveau**
- **Accueil** : la couleur de l'en-tête défile de nouveau avec le contenu ; seul le décor du bas reste fixe (annule la bande fixe de la 1.14.2).
- **Autres écrans (palier 15)**, formulaire de tâche compris : même règle. Dans Mes tâches et Catégories, le titre ne défile pas : sa couleur reste avec lui.

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 11).

## [1.15.0] – coche, soleil et vagues

**Nouveau**
- **Cocher en glissant** : « Tâche terminée ! » pendant le glissement. À partir du palier 7, le squelette de la tâche reste ensuite affiché le temps des étincelles, plus grandes.
- **Fin de journée, soleil** : il traverse l'écran d'un bord à l'autre.
- **Fin de journée, vagues** : elles montent jusqu'au milieu de l'écran, toujours en mouvement, puis se calment.
- **Vagues** : deux tons de la couleur de l'en-tête, en clair comme en sombre, et une forme régulière.

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 11).

## [1.14.2] – retours de test sur l'éclat

**Nouveau**
- **Décor (palier 15)** : il reste toujours derrière. Champs, boutons et puces ont un fond plein sur tous les écrans, et les réglages d'une nouvelle tâche sont posés sur des blocs.
- **Accueil** : la couleur de l'en-tête ne bouge plus quand on fait défiler, comme le décor du bas.
- « Collines » s'appelle « Vagues » dans Réglages. Votre choix est gardé.

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 11).

## [1.14.1] – retours de test (tâches, mode sombre)

**Nouveau**
- **Réglages › Mode sombre** : un interrupteur jour/nuit remplace « Apparence », juste au-dessus d'Éclat. Il suit votre téléphone tant que vous n'y avez pas touché ; ensuite, « Prendre en compte le paramètre système » permet d'y revenir. Votre choix actuel est gardé.
- Au changement de mode, le fond change d'abord, puis les textes, puis les blocs.
- **Modifier la tâche** : la catégorie passe juste après le nom, comme à la création.
- **Mes tâches** : le filtre « Ponctuelles » s'appelle « Sans répétition ».
- Légende des absences : le contour a la couleur des hachures.
- **Palier 15** : la bande et le fond du bas habillent aussi le formulaire de tâche (création et modification).

**Corrigé**
- **Étincelles (palier 7)** : elles accompagnent la ligne pendant qu'elle glisse et finissent avec elle. La tâche est cochée quand la ligne arrive au bout.
- **Fin de journée (palier 8)** : une animation interrompue (popin de badge qui s'ouvre, accueil quitté) n'est plus comptée comme vue ; elle se rejoue au retour sur l'accueil.
- Outils de test : changer de jour permet de revoir la fin de journée, même pour un jour déjà simulé ; nouveau bouton « Rejouer la fin de journée ».
- Hokori-debug : le raccourci « Outils de test » (appui long sur l'icône) s'ouvre de nouveau. Il visait encore l'ancien nom de paquet.

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 11).

## [1.14.0] – éclat, paliers 14 et 15

**Nouveau**
- **Palier 14** (63 badges, « Éclat 9 ») : la semaine et le mois sont posés sur un dégradé, de la teinte de l'en-tête vers le fond.
- **Palier 15** (68 badges, « Éclat 10 ») : la bande teintée et le fond du bas habillent aussi les autres écrans (sauf le formulaire de tâche). Annonce : « Hokori a trouvé tout son éclat. ».
- Le palier 13 (57 badges) est franchi sans rien annoncer : son contenu est reporté.

**Base** : inchangée (v8). **Sauvegarde** : format 11 (le palier exporté peut aller jusqu'à 15). Les anciennes sauvegardes restent importables.

## [1.13.0] – éclat, paliers 9 à 12

**Nouveau**
- **Palier 9** (35 badges, « Éclat 6 ») : petites gommettes ton sur ton dans la bande de l'en-tête ; elles flottent doucement, comme le fond du bas.
- **Palier 10** (40 badges, « Éclat 7 ») : décor plus soutenu (bande, collines, gommettes du fond). Les tâches et leurs couleurs ne changent pas.
- **Palier 11** (45 badges) : forme et couleur des étincelles à choisir dans Réglages, avec aperçu.
- **Palier 12** (51 badges, « Éclat 8 ») : un reflet traverse la gommette de l'accueil à l'ouverture, puis toutes les 45 secondes.
- Correction : l'annonce d'un palier dans la popin de badge était presque illisible en thème sombre.

**Base** : inchangée (v8). **Sauvegarde** : format 10 (étincelles choisies). Les anciennes sauvegardes restent importables.

## [1.12.0] – animation de fin de journée (éclat, palier 8)

**Nouveau**
- **Palier 8 de l'éclat** (30 badges) : quand tout est fait pour aujourd'hui, une petite animation de 2 secondes sur l'accueil. À choisir dans Réglages : pluie de gommettes (par défaut), collines, petit soleil ou aucune. Une fois par jour, dès la dernière tâche cochée ou à la prochaine ouverture de l'accueil ; changer de choix permet de la revoir le jour même. Rien si les animations du téléphone sont coupées.

**Base** : inchangée (v8). **Sauvegarde** : format 9 (choix de l'animation). Les anciennes sauvegardes restent importables.

## [1.11.0] – écran Détail (éclat, palier 7)

**Nouveau**
- **Écran Détail**, dès le palier 7 : lien discret « Voir le détail » tout en bas des Statistiques. Par semaine, mois ou année : tâches faites, rattrapées, manquées et annulées, jours d'absence, pastilles par tâche, bâtons par heure, catégories selon le moment de la journée. Aucun pourcentage.

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 8).

## [1.10.0] – étincelles à la coche (éclat, palier 7)

**Nouveau**
- **Palier 7 de l'éclat** (25 badges, « Éclat 5 ») : cinq petites étincelles dorées jaillissent autour de la gommette quand vous cochez une tâche, d'un geste ou depuis la fenêtre du jour. Moins d'une seconde ; rien si les animations du téléphone sont coupées.

**Corrigé**
- « Modifier la tâche » : toucher « Annuler » pendant qu'un changement s'enregistre ne fait plus réapparaître la barre « Annuler ».

**Base** : inchangée (v8). **Sauvegarde** : format 8 (le palier exporté peut dépasser 6 ; une version plus ancienne refuse le fichier). Les anciennes sauvegardes restent importables.

## [1.9.0] – « Tout est fait pour aujourd'hui »

**Nouveau**
- Quand tout ce qui était prévu aujourd'hui est fait, une carte **« Tout est fait pour aujourd'hui. Profitez de la suite de votre journée. »** remplace la liste du jour. Dessous, **« Fait aujourd'hui »** rappelle les tâches faites, avec l'heure. Pour tous, avec ou sans éclat.
- Même règle que les badges « journée complète » : au moins une tâche prévue ce jour-là (date fixe, ou jour fixé d'un créneau), toutes faites. Un créneau qui a encore du temps ne retient pas le message et reste proposé sous « Créneaux en cours » ; un créneau en retard ou à son dernier jour le retient.

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 7).

## [1.8.0] – surprise « Jamais trop tard »

**Nouveau**
- Nouvelle surprise **« Jamais trop tard »** (R31) : 5 tâches rattrapées dans l'année. Texte : « Un petit retour vers le passé, et vous voilà de retour vers le futur. » Visuel : une voiture temporelle argentée et un éclair.
- Elle n'entre dans le tirage du 1er janvier que si vous avez déjà rattrapé au moins une tâche. Une rattrapée compte au jour du rattrapage, comme partout.
- La réserve des surprises passe de 30 à 31 ; 12 sont toujours tirées chaque année. Pour 2026, le tirage est déjà fait : la nouvelle surprise peut arriver à partir de 2027 (ou par le remplacement de septembre).

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 7).

## [1.7.0] – thème sombre (F8)

**Nouveau**
- **Réglages › Apparence** : « Comme le téléphone » (par défaut), « Clair » ou « Sombre ». Tous les écrans ont une version sombre : fond bleu nuit, cartes un peu plus claires, texte clair.
- Les gommettes, les badges, le vert « fait » et le rouge « manqué » gardent leurs couleurs ; la gommette de l'accueil a un liseré sombre ; la bande d'en-tête et les collines de l'éclat sont assombries ; les hachures d'absence passent en blanc translucide.

**Non exporté** : l'apparence n'est pas dans la sauvegarde JSON (comme les réglages de notification). **Base** : inchangée (v8). **Sauvegarde** : inchangée (format 7).

## [1.6.0] – historique d'une tâche (F3)

**Nouveau**
- **Modifier la tâche › Historique** (bouton avec une horloge, en haut à droite) : le nombre de fois où la tâche a été faite en tout et dans l'année, votre moment habituel (dès 20 réalisations avec l'heure), une barre par mois sur les 12 derniers mois et les dernières fois (jour, heure, repères « en avance » et « rattrapée »), puis « Tout afficher ».
- 100 % positif, comme les statistiques : jamais de manquées, de séries ni de %. Une tâche supprimée n'a plus d'historique visible (les statistiques globales la gardent).

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 7).

## [1.5.0] – tâche saisonnière ou en pause (F5)

**Nouveau**
- **Modifier la tâche › Activité** (tâche récurrente) : « Toute l'année », « Saison » (touchez les mois, ex. d'avril à septembre, chaque année) ou « En pause » jusqu'à une date de reprise, obligatoire. Hors saison ou en pause : rien sur l'accueil, pas de rappel, rien de manqué. Enregistré tout de suite, avec « Annuler ».
- **Mes tâches** : une tâche en pause ou hors saison reste à sa place, estompée, avec « En pause · reprend le 4 janvier » ou « Saison avr.–sept. · reprend le 1er avril ».

**Base** : inchangée (v8). **Sauvegarde** : inchangée (format 7).

## [1.4.0] – tâche saisonnière ou en pause : les données (F5, PR 1 sur 2)

**Nouveau (sans écran pour l'instant)**
- Une tâche récurrente peut avoir une **saison** (mois entiers, chaque année) et une **pause** jusqu'à une date de reprise. Hors saison ou en pause, aucune occurrence : rien sur l'accueil, pas de rappel, rien de manqué. Un créneau en cours mis en pause disparaît sans être manqué ; les tâches faites restent.
- Les écrans (bloc « Activité » de « Modifier la tâche », Mes tâches) arrivent dans la version suivante.

**Base** : v8 (saison et jour de reprise de la tâche ; tâches existantes toute l'année). **Sauvegarde** : format 7 (`seasonMonths`, `resumeOn`) ; les sauvegardes plus anciennes s'importent toujours.

## [1.3.1] – badges : « Déjà fait ! » et « Quatre saisons »

**Changé** (point badges du 22 déc.)
- **Déjà fait !** (R05) : cocher une tâche depuis un jour passé du calendrier compte aussi, comme « Déjà faite » dans la notification. Le badge peut donc être tiré même sans date flexible.
- **Quatre saisons** (S12) : les vraies saisons (printemps au 20 mars, été au 21 juin, automne au 22 septembre, hiver au 21 décembre) au lieu des trimestres.
- Un badge déjà gagné reste gagné.

**Base** : inchangée (v7, la colonne `already_done` sert aussi à la coche d'un jour passé). **Sauvegarde** : inchangée (format 6).

## [1.3.0] – « Modifier la tâche » : sauvegarde automatique

**Changé**
- **Modifier la tâche** : plus de bouton « Enregistrer ». Chaque changement est enregistré tout de suite, avec une barre « … enregistrée · Annuler » pendant 5 secondes. Le nom est enregistré quand le clavier se ferme ; un nom vide est refusé et l'ancien reste. La date est enregistrée un instant après le dernier toucher (le temps de choisir le 2e jour d'un créneau). Un réglage impossible n'est pas enregistré.
- Plusieurs changements du même réglage à la suite (ex. + + sur les semaines) : « Annuler » revient avant le premier.

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

## [1.2.0] – « Modifier la tâche » en blocs

**Changé**
- **Modifier la tâche** : chaque réglage est un bloc replié qui montre sa valeur actuelle (Nom, Date, Répétition, Si elle n'est pas faite, Hors domicile, Catégorie, Gommette). Un toucher ouvre le bloc, un seul à la fois. « Hors domicile » reste un interrupteur ; « Gommette » ouvre directement le choix. « Si elle n'est pas faite » n'existe que pour une date fixe.
- On enregistre encore avec « Enregistrer » ; la sauvegarde automatique avec « Annuler » arrive dans la version suivante.
- **Nouvelle tâche** : formulaire inchangé.

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

## [1.1.0] – finitions : créneaux dans le dialogue du jour, plus de « Bonne absence ! »

**Changé**
- **Dialogue du jour, créneaux** : un créneau à faire reste sur chaque jour de sa période ; **fait**, il n'apparaît plus que le jour où il a été fait (coché en avance : son premier jour) ; **manqué**, seulement sur son dernier jour.
- **Semaine et mois** : un créneau manqué n'a plus qu'une gommette rouge, sur son dernier jour.
- **Absences** : plus de notification « Bonne absence ! » le premier jour ; le rappel habituel part comme les autres jours (tâches faisables hors domicile seulement, rien s'il n'y en a pas).

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

## [1.0.1] – raccourcis de l'icône (lot B, B12)

**Nouveau**
- **Appui long sur l'icône Hokori** : Mes tâches, Nouvelle tâche, Nouvelle absence (d'aujourd'hui au dimanche, comme le bouton + sur la semaine). Retour ramène à l'accueil. Le bouton + ne change pas.
- Dans « Hokori-debug », « Outils de test » s'ajoute en 4e raccourci.

**Interne** : textes des écrans dans `res/values/strings.xml` (lot B, B4 à B9), sans changement visible.

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

## [1.0.0] – première version signée (lot B, B11)

**Nouveau**
- **APK release** `Hokori-1.0.0.apk` : la vraie app, réduite par R8 et signée avec une clé de release secrète. Les prochaines versions s'installeront par-dessus.
- **APK debug** `Hokori-1.0.0-debug.apk` : devient une app à part, **« Hokori-debug »** (paquet `com.idoz.taskmanager.debug`), avec les Outils de test et ses propres données. Elle s'installe à côté de la vraie.

**Passage à la 1.0.0 (une dernière fois)** : dans l'ancienne Hokori, Réglages › Sauvegarde › Exporter ; désinstaller l'ancienne Hokori ; installer `Hokori-1.0.0.apk` ; importer le fichier. (La clé de release étant différente de la clé de debug, Android refuse l'installation par-dessus.)

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

**À tester avec soin** : M85 (passage à la 1.0.0, les deux apps côte à côte, rappel et notifications dans la release).

## [0.14.5] – icône de notification « rond coché »

**Modifié**
- **Icône de la barre de notification** : rond plein avec une coche évidée, à la place du carré coché de la 0.14.0, qui ressemblait trop à l'icône de mise à jour du téléphone.

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

**À tester avec soin** : M81 (icône ronde, barre d'état et volet, thème clair et sombre).

## [0.14.4] – finitions de l'incrément 14 « noms longs dans le dialogue du jour »

**Corrigé**
- **Dialogue du jour** : un nom de tâche long se coupait lettre par lettre, coincé à gauche des boutons. Le nom et son détail prennent maintenant toute la largeur, et les boutons Fixer | Modifier | Faite passent dessous, alignés à droite (mêmes colonnes fixes, place vide gardée).

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

**À tester avec soin** : M83 (avec un nom long).

## [0.14.3] – incrément 14, PR 4 « réglages des notifications »

**Nouveau**
- **Réglages › Rappel du jour** (au-dessus de Sauvegarde) : interrupteur (allumé par défaut) ; éteint, « Quand ? » est grisé et aucun rappel n'est envoyé, ni « Bonne absence ! ».
- **Quand ?** :
  - **Le matin** (par défaut, comme avant) : à l'heure du réveil du jour, sinon 9 h 30.
  - **Avant mon moment habituel** : 30 minutes avant le moment où vous cochez le plus sur les 8 dernières semaines (midi 11 h 30, après-midi 13 h 30, soir 17 h 30) ; le matin, ou avec moins de 20 tâches faites : comme « Le matin », avec la phrase « Pas encore assez de tâches pour connaître votre moment ».
  - **À heure fixe** : l'heure se choisit avec le sélecteur d'heure d'Android (pas de « : » à taper) ; avant 4 h, refusée avec un message.
- **Tâches décalées** : interrupteur pour les notifications de décalage (allumé par défaut).

**Modifié**
- Bandeau « Notifications coupées » de l'accueil : seulement si Android bloque les notifications alors qu'un réglage de Hokori en attend. Rappel éteint par vous : pas de bandeau pour le rappel ; s'il ne reste que « Tâches décalées » : « Notifications coupées : pas d'avis de décalage. ».

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6) ; ces réglages ne sont pas dans l'export (la sauvegarde Android les garde).

**À tester avec soin** : M84 (vrai rappel à heure fixe et avant le moment habituel, rappel éteint, décalages éteints, bandeau).

## [0.14.2] – incrément 14, PR 3 « dialogue du jour compact »

**Modifié**
- **Dialogue du jour** (toucher une journée) : une seule ligne par tâche. Les actions deviennent de petits boutons à icône, en colonnes fixes à droite : **Fixer** | **Modifier** | **Faite**. « Modifier » est toujours au milieu, « Faite » (bouton foncé) toujours à droite ; une place sans action reste vide, pour que les boutons restent alignés d'une ligne à l'autre.
- « Retirer le jour fixé » prend la place de « Fixer » ; « Je l'ai faite » (rattrapage) celle de « Faite ». Les libellés complets restent lus par TalkBack.

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

**À tester avec soin** : M83 (dialogue avec un créneau, une date fixe, une tâche faite, une manquée rattrapable).

## [0.14.1] – incrément 14, PR 2 « calendriers uniformisés »

**Modifié**
- Un **seul modèle de calendrier**, celui du formulaire de tâche : le calendrier des dates d'une absence prend la même grille (cases de 44 dp, en-tête « ‹ Décembre 2026 › »).
- Le jour choisi, aujourd'hui et le masque des hachures deviennent des **carrés à coins arrondis** ; la bande d'une plage s'arrondit au bord de la semaine.
- **Glisser** à gauche ou à droite sur le calendrier change de mois (formulaire de tâche, création et modification d'absence), comme sur l'accueil. Jamais avant le mois en cours.
- Le calendrier d'une absence **affiche les absences déjà prévues**, hachurées (pas celle qu'on modifie).

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

**À tester avec soin** : M82 (glisser sur les deux calendriers, absences déjà prévues hachurées).

## [0.14.0] – incrément 14, PR 1 « icône de notification et hachures »

**Modifié**
- Nouvelle **petite icône de notification** (barre d'état) : un carré à bords arrondis avec une coche, plus lisible que la gommette au coin décollé (maquette « C » retenue).
- Vue **Semaine** : **4 dp d'espace** entre deux jours d'absence voisins, comme en vue Mois ; les hachures ne se touchent plus.

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

**À tester avec soin** : M81 (icône dans la barre d'état, thème clair et sombre du téléphone).

## [0.13.5] – correctif « mise à jour sans désinstaller »

**Modifié**
- Tous les APK debug sont maintenant signés avec **la même clé** (`keystore/debug.keystore`). Jusqu'à la 0.13.4, chaque Release avait sa propre clé : Android refusait d'installer une version par-dessus la précédente.
- La CI installe chaque nouvel APK **par-dessus la dernière Release**, sur émulateur, et vérifie que l'app démarre sans plantage avec sa base (job « Mise à jour par-dessus la dernière Release »).

**Passage à la 0.13.5 (une seule fois)** : Réglages › Sauvegarde › Exporter, désinstaller Hokori, installer la 0.13.5, importer. Les versions suivantes s'installeront par-dessus.

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

**À tester avec soin** : M80 (installer la version suivante par-dessus la 0.13.5, données gardées).

## [0.13.4] – correctif « badges plus rapides avec un long historique »

**Modifié**
- Le **calcul des badges** après chaque coche est environ 5 fois plus rapide avec un long historique (test de charge : 5 ans, environ 10 000 occurrences, de 250 ms à 50 ms sur la machine de CI). Il se faisait déjà en arrière-plan ; la popin d'un badge arrive plus vite. Les badges gagnés ne changent pas.
- Gain surtout de septembre à décembre (remplacement des surprises devenues impossibles) et au 1er janvier (tirage).

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

**À tester avec soin** : rien de visible ; la campagne habituelle des badges (popin après une coche, galerie) suffit.

## [0.13.3] – correctif « sauvegarde Android »

**Modifié**
- La **sauvegarde Android** (Google, et transfert vers un nouveau téléphone) a maintenant des règles : elle garde la base (tâches, historique, absences, badges) et les réglages (prénom, éclat) ; elle ne garde plus l'état du rappel du jour, recalculé à l'ouverture, ni les réglages des outils de test. Rien ne change à l'export / import (format 6).

**Base** : inchangée (v7). **Sauvegarde** : inchangée (format 6).

**À tester avec soin** : une vraie sauvegarde puis restauration Android (M79).

## [0.13.2] – incrément 13, PR 3 « rattraper une tâche manquée »

**Nouveau**
- **Rattraper une tâche manquée** : dans le dialogue du jour, une tâche manquée montre « Rattrapable jusqu'au 22 déc. » et le bouton **« Je l'ai faite »**, du jour où elle est devenue manquée jusqu'au 7e jour suivant inclus (journée à 4 h). Elle passe au vert ; snackbar « Rattrapée : ça compte aussi. » avec **Annuler**. Le dialogue dit ensuite « Rattrapée le … à … ». Au-delà de 7 jours, le bouton disparaît.
- Aussi pour une tâche manquée à cause d'une absence (choix « Manquée »), rattrapable 7 jours à partir du choix.
- Une rattrapée compte au jour du rattrapage (statistiques, badges, popin comme une coche) ; elle ne « boucle » pas après coup une journée, une semaine ou un mois passés.

**Base** : **v7** (jour où une tâche est devenue manquée, marque « rattrapée »). Les tâches manquées avant la mise à jour sont rattrapables jusqu'à 7 jours après le lendemain de leur fin.

**Sauvegarde** : **format 6** (`missedOn`, `caughtUp`). Les sauvegardes plus anciennes s'importent (rien de rattrapé). Une sauvegarde 0.13.2 ne s'importe pas dans une version plus ancienne.

**À tester avec soin** : rattraper autour de 4 h du matin et le 7e jour (M76), rattraper puis Annuler, badges et statistiques le jour du rattrapage (M77), mise à jour depuis la 0.13.1 avec des manquées existantes (M78).

## [0.13.1] – incrément 13, PR 2 « créneaux »

**Modifié**
- **Un créneau = une seule gommette** dans la semaine et le mois (plus une gommette sur chaque jour) :
  - à faire : sur aujourd'hui, avec un badge **« 4j »** (jours restants, aujourd'hui compris) en vue semaine ; la gommette seule en vue mois ;
  - à venir : sur son 1er jour, avec le badge de sa durée ;
  - « domicile uniquement » pendant une absence : sur le 1er jour libre, le badge compte aussi les jours d'absence ;
  - fait : une gommette verte, le jour où il a été fait (dans le créneau).
- Inchangés : jour fixé (contour noir), créneau en retard (pointillés sur aujourd'hui), créneau manqué, « À faire aujourd'hui ». Le dialogue d'un jour du créneau le montre toujours (« Fixer ce jour »).

**Base** : inchangée (v6). **Sauvegarde** : inchangée (format 5).

**À tester avec soin** : semaine et mois avec plusieurs créneaux, un jour fixé, un créneau en retard, une absence au milieu (M75).

## [0.13.0] – incrément 13, PR 1 « finitions et fond »

**Nouveau**
- **Palier 5 de l'éclat** : choix du **fond du bas de l'accueil** (Collines ou Gommettes) dans Réglages › Éclat, avec un aperçu de chaque fond. Le fond bouge **très légèrement, en continu** (houle lente des collines, gommettes qui flottent) ; il reste immobile si « supprimer les animations » est activé. Pas d'annonce pour ce palier si vous l'avez déjà atteint.

**Modifié**
- La bande teintée de l'en-tête descend jusqu'au **milieu du sélecteur Semaine / Mois**, même avec un bandeau au-dessus.
- Collines **plus hautes** (180 dp).
- **Prénom** : 20 caractères au plus, compteur « N/20 », bouton **disquette** sur la même ligne que le champ ; « Prénom enregistré. » s'affiche à la place du texte d'aide jusqu'à la frappe suivante. Un prénom importé plus long est coupé.
- Le niveau d'éclat reste « Éclat 4 » au palier 5 (une personnalisation ne compte pas comme un niveau).
- Sauvegarde **format 5** (ajoute le fond choisi). Les sauvegardes plus anciennes s'importent toujours (fond = collines).

**Base** : inchangée (v6).

**À tester avec soin** : la bande et le sélecteur avec et sans bandeau (M72), le prénom (M73), le fond et son animation (M74).

## [0.12.0] – incrément 12 « éclat et personnalisations »

**Nouveau**
- **Éclat** : Hokori prend un peu de couleur au fil des badges gagnés (2, 5, 8, 12, 16 et 20 badges, toutes années et Héritage compris). L'éclat ne redescend jamais.
  - Gommette cochée façon sticker devant « Bonjour » ; bande d'en-tête teintée sur l'accueil ; collines pastel en bas de l'accueil ; fond plus chaud partout ; pastels des gommettes plus vifs (badges inchangés).
  - Personnalisations débloquées en chemin : **la gommette de l'accueil** (forme et couleur) puis **la teinte de l'en-tête**, dans Réglages.
  - Annonce une seule fois, « Hokori s'illumine un peu. », dans la popin de badge (ou en bandeau sur l'accueil s'il n'y a pas de popin), suivie d'une petite animation de ce qui arrive (coupée si « supprimer les animations »).
- **Réglages › Éclat** : interrupteur (éteint = design d'origine, vos choix sont gardés), niveau atteint, personnalisations.

**Modifié**
- **Sauvegarde** quitte le menu : elle s'ouvre depuis **Réglages**.
- La sauvegarde (**format 4**) contient aussi le prénom et les réglages de l'éclat ; l'import garde le palier le plus haut. Les sauvegardes plus anciennes s'importent toujours (réglages du téléphone gardés). Une sauvegarde 0.12.0 ne s'importe pas dans une version plus ancienne.

**Outils de test (APK debug)**
- Éclat : **Palier 0 à 6**, **Revenir au calcul normal**. « Effacer tous les badges » remet aussi l'éclat à zéro.

**Base** : inchangée (v6).

**À tester avec soin** : les couleurs partout au palier 5 (M67), un palier franchi juste après une coche (popin puis animation, M68), éteindre / rallumer l'éclat (M69), importer une sauvegarde plus ancienne ou d'un autre téléphone (M70), le nouveau chemin vers la Sauvegarde (M71).

## [0.11.0] – incrément 11 « badges »

**Nouveau**
- **Badges** : chaque année, 24 badges à gagner (12 « Chaque année » + jusqu'à 12 **surprises** tirées au sort à la 1re ouverture de l'année parmi celles que vos tâches permettent de gagner sur une année complète), et 8 badges **Héritage** cumulés depuis vos débuts. Un badge gagné ne se perd jamais.
- Entrée **Badges** dans le menu, après Statistiques : série de l'année (« N badges sur 24 »), Héritage (dès le 1er gagné), années passées. Badge non gagné : silhouette grise sans nom.
- **Fiche** d'un badge gagné : grand badge animé, texte, « Comment : … », date de gain, « Rejouer l'animation ».
- **Popin** juste après avoir coché la tâche qui fait gagner un badge (plusieurs badges dans la même popin) ; badges gagnés hors de l'app (coche depuis une notification, anniversaire) : popin à l'ouverture suivante. Les badges déjà mérités par votre historique arrivent dans la popin à la 1re ouverture.
- Animations de déblocage (gris → fond révélé → élément qui apparaît ; étoiles une à une pour l'Héritage), coupées si le téléphone est réglé sur « supprimer les animations ».
- À partir de septembre, une surprise devenue impossible est remplacée sans bruit par une surprise encore atteignable.

**Modifié**
- Formulaire de tâche : toucher le calendrier, une catégorie ou tout autre élément que le nom **ferme le clavier**.
- Sous le calendrier, la légende des absences est remplacée par une **zone d'aide** : une astuce (différente à chaque ouverture), l'explication des hachures si le mois contient une absence, ou l'**erreur de date en rouge** (date fautive cerclée de rouge).

**Outils de test (APK debug)**
- Badges : **Débloquer tous les badges**, **Effacer tous les badges**, **Refaire le tirage des surprises**.

**Base** : v6 (tables `badge` et `badge_draw`, colonne `already_done`), migration v5 → v6. **Format d'export 3** (badges gagnés, tirages, date de début) ; les sauvegardes 1 et 2 s'importent (badges recalculés depuis l'historique). Une sauvegarde 0.11.0 ne s'importe pas dans une version plus ancienne.

**À tester avec soin** : la popin à la 1re ouverture après la mise à jour (M59), cocher puis annuler (M60), les animations au doigt et avec « supprimer les animations » (M63), la sauvegarde avec badges (M64), le clavier du formulaire (M65).

## [0.10.0] – incrément 10 « formulaire date / créneau »

**Nouveau**
- **Formulaire de tâche** refait d'après les maquettes validées : le **calendrier est dans le formulaire**. Touchez 1 jour pour une date fixe, 2 jours pour un créneau ; un 3ᵉ toucher recommence, retoucher la date la retire, lien **Effacer**. La 1ʳᵉ date reste choisie quand vous changez de mois.
- Une nouvelle tâche s'ouvre **sans date** : la répétition et « Faisable hors domicile » sont grisées, « Date ferme » n'apparaît que pour une date fixe.
- **Répétition** en 3 onglets : Aucune / Semaines (« Chaque semaine » à « Toutes les 52 semaines ») / Mois (« Le 24 du mois » ou « Le 4e jeudi »). Un rythme impossible pour la longueur du créneau est expliqué et bloque l'enregistrement.
- Lien **« Afficher les 3 prochaines occurrences »**.
- **Absences hachurées** dans le calendrier du formulaire ; choisir un jour d'absence coche **« Faisable hors domicile »** d'office (verrouillé, avec un message si on essaie de le décocher).

**Modifié**
- Statistiques : une date fixe compte pour son **jour prévu** (cochée en avance, elle compte pour le jour à venir) ; un créneau compte pour le **jour où il a été fait**.
- Formulaire : un créneau en cours (commencé un jour passé du mois) reste permis ; une date seule passée est refusée. Mensuel à partir du 29 : « (ou le dernier jour) ».
- « Pas besoin d'être parfait, juste régulier. » devient « Pas besoin de perfection, juste de régularité. »
- Accueil : **retour d'absence › 1er du mois › lundi › retard** ; « Bon retour » s'affiche à la **1re ouverture après l'absence**, toute cette journée.
- Le petit mot après une tâche cochée est **tiré au hasard** (jamais deux fois de suite le même).
- Deux messages d'accueil reformulés : « Moins de poussière, plus de fierté ? » et « Vous en faites déjà beaucoup, ça compte. ».
- Contours de retard et de fantôme en **points ronds gris clair partout**, vue semaine comprise.
- Statistiques : absences hachurées dans les barres (variante A gardée). Écran Absences : le texte « hachures / » à côté de la croix est retiré.

**Outils de test (APK debug)**
- Bascule A/B retirée.
- **Générer un historique** : 100 tâches (≈ 70 faites dont certaines après décalage, ≈ 25 manquées, 5 en retard aujourd'hui).

**Base** : inchangée (v5), pas de migration. Format d'export inchangé.

**À tester avec soin** : le calendrier du formulaire au doigt (M54), les rythmes bloqués (M55), la case hors domicile cochée d'office (M57), le retour d'absence à la 1re ouverture (M51), les points gris en vue semaine (M53).

## [0.9.0] – incrément 9 « Motivation A »

**Nouveau**
- **Statistiques** (menu › Statistiques) : uniquement du positif et du cumulé. Le nombre de tâches faites depuis le début en gros, puis cette semaine, ce mois-ci et cette année ; des barres pour les 8 dernières semaines (tâches faites seulement, une semaine vide reste neutre) ; les tâches faites par catégorie ; vos 3 tâches les plus faites ; votre moment préféré (matin, midi, après-midi ou soir), affiché à partir de 20 tâches faites. Ni pourcentage, ni tâche manquée, ni série.
- **Messages bienveillants** à l'accueil, selon le jour : retour d'absence (pendant 3 jours), tâche en retard, 1er du mois, lundi ; les autres jours, les messages habituels. 26 nouveaux messages au total.
- **Après une tâche cochée**, le message de confirmation ajoute un petit mot (« « Balai » faite. Une de moins ! »).

**Modifié**
- Hachures d'absence **horizontales et verticales resserrées** : elles paraissent maintenant aussi denses que les diagonales.
- Vue mois : les contours **pointillés** (créneau en retard, jour quitté par un décalage) sont de vrais points ronds, en **gris clair**, au lieu de tirets.

**Outils de test (APK debug)**
- Bascule **A/B des absences** dans les barres des statistiques : A hachurées (par défaut), B non montrées. À toi de choisir celle qu'on garde.
- **Générer un historique** : 60 tâches faites sur 10 semaines, réparties sur 4 tâches « (test) », pour remplir l'écran Statistiques.
- Corrigé : avec une heure simulée, « Réveil dans 2 min » se compte depuis l'heure de l'app (il tombait au lendemain).

**Base** : inchangée (v5), pas de migration. Format d'export inchangé.

**À tester avec soin** : les compteurs autour de la frontière de 4 h et après une tâche cochée en avance (M49), la lisibilité des points gris en vue mois (M53).

## [0.8.1] – correctif catégorie et absences

**Modifié**
- Formulaire d'une tâche : le bouton **+** (nouvelle catégorie) est au début, à la place de « + Nouvelle catégorie » ; les catégories s'affichent sur **2 lignes au plus**, qui défilent vers la droite.
- Création d'une catégorie (bouton + du formulaire ou écran Catégories) : le curseur est directement dans le **nom**.
- Écran Absences ouvert par le menu : un bouton **Nouvelle absence** à la place du formulaire ; il ouvre le formulaire et revient après Ajouter ou Annuler. Ouvert par le bouton + de l'accueil : formulaire ouvert, curseur dans le **nom**. « Annuler la saisie » ferme le clavier.
- Sauvegarde : format en **version 2** (catégories). Les sauvegardes des versions précédentes restent importables ; une app plus ancienne refuse une sauvegarde 0.8.1.

## [0.8.0] – incrément 8 « catégories »

**Nouveau**
- **Catégories** (menu › Catégories) : créer, renommer, changer la forme, supprimer. Un nom ne peut pas être pris deux fois. La forme proposée est une forme pas encore utilisée par une autre catégorie (au-delà de 8, la moins utilisée).
- Dans le formulaire d'une tâche, catégorie **facultative** : une existante, ou **+ Nouvelle catégorie** sans quitter le formulaire.
- Une tâche prend la **forme de sa catégorie** ; tu peux toujours choisir une autre gommette pour elle. Changer la forme d'une catégorie met à jour ses tâches, sauf celles changées à la main.
- **Mes tâches** est groupé par catégorie, puis « Sans catégorie », avec un **filtre** par catégorie.
- Supprimer une catégorie : ses tâches passent « Sans catégorie » et gardent leur gommette.
- L'export et l'import incluent les catégories (les anciennes sauvegardes restent importables).

**Modifié**
- Menu ☰ sans « Mes » : **Tâches**, **Catégories**, Absences, Sauvegarde, Réglages (les titres d'écran gardent « Mes tâches »).

**Base** : v5 (migration automatique, tes tâches actuelles sont « Sans catégorie »).

**À tester avec soin** : mise à jour depuis 0.7.0 sans désinstaller (M43), changement de forme d'une catégorie qui contient une tâche à la gommette choisie à la main (M45).

## [0.7.1] – correctif écran Absences

**Modifié**
- Écran Absences : le formulaire « Nouvelle absence » est maintenant **tout en haut**, au-dessus de l'explication et de la liste. Clavier ouvert, le nom, les dates et les boutons restent visibles. Modifier une absence de la liste remonte au formulaire.

## [0.7.0] – incrément 7 « ergonomie »

**Nouveau**
- La journée commence à **4 h** : entre minuit et 4 h, l'app est encore la veille (cocher, retards, décalages, manquées, rappel). Tu peux valider la vaisselle faite à 1 h du matin.
- **Notifications par tâche** : le rappel du jour devient un résumé plus une notification par tâche, avec les boutons **Fait** et **Décaler** (Décaler seulement pour une date flexible du jour, si un décalage est encore permis). La notification de décalage garde **Déjà faite**.
- **Glisser** sur le calendrier pour passer à la semaine ou au mois suivant / précédent.
- **Légende des absences** sous le calendrier (absences de la période et leurs hachures), masquable ; l'app s'en souvient.
- L'heure à laquelle une tâche est cochée est enregistrée en heure de l'app (rien d'affiché pour l'instant).

**Modifié**
- Ordre d'affichage d'un jour et de « À faire aujourd'hui » : en retard, puis à faire, puis faites.
- Hachures d'absence : plus sur la lettre du jour, et jusqu'en bas du bloc semaine.
- Écran Absences : la liste se replie pendant la saisie et revient à l'enregistrement ou à l'annulation (nouveau bouton « Annuler la saisie »).
- Outils de test : l'**heure** de l'app se règle (± 1 h, + 15 min, « aller à » 23 h, 1 h, 3 h 59, 4 h, 9 h 29 ou une heure tapée) et la journée de l'app est affichée.

**Retiré**
- Notification « N conflits à arbitrer » (le bandeau et l'écran des conflits restent).

**À tester avec soin** : passage de 4 h (rappel, manquées, décalages), voir `docs/scenarios-frontiere-4h.md`.

## [0.6.2] – prise d'avance

- Marquer faite en avance depuis la fenêtre du jour : prochaine occurrence seulement, 7 jours au plus. Seul « Annuler », juste après, corrige une erreur.

## [0.6.1] – correctif

- Plus de tâche dans le passé : jours passés grisés dans les sélecteurs, enregistrement refusé ; une tâche ancienne garde ses dates d'origine.

## [0.6.0] – incrément 6 : confort et sauvegarde

- Vue mois, « Bonjour Prénom » et message du jour, choix de la gommette, bouton + pré-rempli (tâche ou absence), import d'une sauvegarde. Le MVP est complet.

## [0.5.0] – incrément 5 : absences

- Absences hachurées, tâches faisables hors domicile, règles d'absence, conflits à arbitrer avec choix par défaut, notifications d'absence, sélecteur de plage sur calendrier.

## [0.4.0] – incrément 4 : notifications

- Rappel quotidien à l'heure du réveil (9 h 30 sans alarme), notification de décalage avec « Déjà faite ». Menu Outils de test dans l'APK debug.

## [0.3.0] – incrément 3 : retard et décalage

- Date ferme / flexible, décalage automatique (2 fois), gommettes fantômes, manquées, créneau en retard.

## [0.2.0] – incrément 2 : récurrence et créneaux

- Récurrences, créneaux et jour fixé, Mes tâches, modification, suppression, export JSON.

## [0.1.0] – incrément 1 : squelette

- Créer une tâche, la voir dans la semaine, la cocher d'un swipe. Nom Hokori et icône.
