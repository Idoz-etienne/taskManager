# Scénarios de test : la journée commence à 4 h (US-38)

Version : 0.7.0. À dérouler avec l'**APK debug** et le menu **Outils de test** (appui long sur l'icône Hokori › Outils de test).

## Règle testée

La journée de l'app commence à **4 h**, pas à minuit. Entre 0 h et 3 h 59, l'app est encore **la veille** : la liste « À faire aujourd'hui », le cercle « aujourd'hui » du calendrier, la semaine et le mois affichés, le bouton Fait, le passage en retard, les décalages, les manquées et le rappel quotidien suivent ce jour-là. À 4 h pile, on change de jour.

## Mode d'emploi des outils

- **Heure de l'app** : date et heure vues par l'app. **Journée de l'app** : le jour qui compte pour les règles. Entre 0 h et 4 h, l'écran précise « (avant 4 h : encore la veille) ».
- **Aller à la prochaine…** 23 h 00, 1 h 00, 3 h 59, 4 h 00, 9 h 29, ou une heure libre (champ HH:MM puis « Aller à ») : l'app saute à la **prochaine** occurrence de cette heure, jamais dans le passé. À 22 h, « 1 h 00 » mène à 1 h cette nuit, donc encore le même jour de l'app.
- **−1 h, +1 h, +15 min, −1 jour, +1 jour, +7 jours** : décalages relatifs. **Date réelle** : retour au temps réel.
- L'heure simulée **continue d'avancer** avec l'heure réelle. « 3 h 59 » puis une à deux minutes d'attente, app ouverte, fait passer 4 h en direct (l'accueil vérifie le changement de jour chaque minute).
- Chaque saut applique les règles comme une ouverture de l'app à cette heure-là. Revenir en arrière n'annule rien.

## Préparation commune

1. Sauvegarde › Exporter, pour pouvoir revenir à tes vraies données (le menu agit sur elles).
2. Outils › **Tout remettre au réel**, puis **Aucune alarme** (rappel à 9 h 30, plus simple à prévoir).
3. Note J, la journée de l'app affichée. Les scénarios créent des tâches de test nommées comme indiqué.

Sauf mention contraire, chaque scénario part de J vers 10 h-22 h (heure réelle ou simulée).

## A. Cocher, retard, décalage, manquée

| # | Préparation | Actions | Résultat attendu |
|---|---|---|---|
| H1 | Date flexible « Vaisselle » pour J, non faite | Outils › Aller à **1 h 00**. Ouvrir Hokori | Outils : heure de l'app J+1 01:xx, journée J. Accueil : le cercle « aujourd'hui » est sur J ; « Vaisselle » est dans « À faire aujourd'hui » ; pas de fantôme, pas de notification de décalage |
| H2 | Suite de H1 | Glisser « Vaisselle » vers la droite | Gommette verte sur **J** (pas J+1). Aucune notification ensuite à 4 h |
| H3 | Date flexible « Arroser » pour J, non faite | Aller à **3 h 59** : vérifier qu'elle est toujours à faire sur J. Puis Aller à **4 h 00** | À 3 h 59 : rien ne change. À 4 h : notification « « Arroser » décalée » (boutons Fait, Décaler, Déjà faite) ; accueil sur J+1, gommette sur J+1, fantôme pointillé sur J |
| H4 | Comme H3, en direct | Aller à **3 h 59**, Ouvrir Hokori, attendre 1 à 2 minutes sans toucher | Le cercle « aujourd'hui » passe seul sur J+1, la tâche glisse, la notification de décalage arrive |
| H5 | Deux dates **fermes** pour J : « Loyer » et « Impôts » | Aller à **1 h 00** : cocher « Loyer ». Puis Aller à **4 h 00** | À 1 h : les deux sont à faire, « Loyer » se coche (verte sur J). À 4 h : « Impôts » devient **rouge** (manquée), sans notification |
| H6 | Date flexible « Plantes » déjà décalée 2 fois (créer pour J, puis +1 jour, +1 jour) | Aller à **1 h 00**, puis **4 h 00** | À 1 h : encore à faire (« dernier jour »). À 4 h : manquée (rouge), pas de notification |
| H7 | Créneau ponctuel « Balai » de J−2 à J, non fait | Aller à **1 h 00**, puis **4 h 00** | À 1 h : « Dernier jour du créneau », pas en retard. À 4 h : en retard (contour pointillé, « En retard : créneau terminé le … »), affiché sur J+1 |
| H8 | Deux tâches ponctuelles : « Sport » pour J+7 et « Bricolage » pour J+8 | Aller à **1 h 00**, toucher J+7 puis J+8 dans le calendrier | Prise d'avance comptée depuis **J** (journée de l'app) : « Marquer faite » proposé pour « Sport » (J+7), pas pour « Bricolage » (J+8) |

## B. Rappel quotidien

| # | Préparation | Actions | Résultat attendu |
|---|---|---|---|
| H9 | Une tâche pour J+1, Aucune alarme. Journée J, rappel de J déjà passé ou sans tâche | Aller à **23 h 00**, puis **Réarmer le rappel du jour** | « Prochain passage » : **J+1 à 09:30** |
| H10 | Suite de H9 | Aller à **1 h 00** | Prochain passage toujours J+1 à 09:30 ; **aucune notification** dans la nuit |
| H11 | Suite de H10 | Aller à **9 h 29**, fermer Hokori (sans forcer l'arrêt), attendre 1 à 2 minutes | Le rappel arrive : un résumé « 1 tâche aujourd'hui » et une notification par tâche avec ses boutons |
| H12 | Réveil avant 4 h. Une tâche pour J+1 | Aller à **3 h 25**, puis **Réveil dans 2 min** | Prochain passage : **J+1 à 09:30** (un réveil avant 4 h appartient encore à la veille, il est ignoré). Pas de rappel à 3 h 27 |
| H13 | Réveil normal. Une tâche pour J+1 | Aller à **1 h 00**, puis **Réveil à 7 h 00** | Prochain passage : J+1 à 07:00 |
| H14 | Bouton d'une notification la nuit. Date flexible « Vaisselle » pour J | Envoyer le rappel maintenant, puis Aller à **1 h 00**, puis **Fait** dans la notification | « Vaisselle » verte sur **J**, notification retirée |
| H15 | Notification restée de la veille. Date **ferme** « Loyer » pour J | Envoyer le rappel maintenant, Aller à **4 h 00**, puis **Fait** dans l'ancienne notification | La tâche est déjà manquée : rien ne change, la notification disparaît. À surveiller : aucun message ne l'explique |

## C. Semaine, mois, absences

| # | Préparation | Actions | Résultat attendu |
|---|---|---|---|
| H16 | Avancer la journée au **dimanche** (+1 jour autant que nécessaire). Créneau hebdomadaire récurrent « Draps » lun.–dim., non fait cette semaine | Aller à **1 h 00** (lundi 1 h), Ouvrir Hokori | Vue semaine : toujours la semaine qui finit ce dimanche, dimanche entouré ; « Draps » à faire, pas en retard ; elle se coche |
| H17 | Comme H16 sans cocher | Aller à **4 h 00** | Semaine suivante affichée, lundi entouré ; « Draps » de la semaine passée **manquée** (rouge), celle de la nouvelle semaine à faire |
| H18 | Avancer au **dernier jour du mois**, vue Mois | Aller à **1 h 00**, puis **4 h 00** | À 1 h : toujours le mois en cours, dernier jour entouré. À 4 h : mois suivant, 1er entouré |
| H19 | Absence de J+1 à J+3. Date flexible « domicile uniquement » « Arroser » pour J | Aller à **1 h 00** : la cocher n'est pas demandé, vérifier qu'elle est à faire. Puis Aller à **4 h 00** | À 1 h : encore à faire sur J, liste normale (pas d'absence). À 4 h : elle ne glisse pas dans l'absence, elle devient manquée |
| H20 | Absence de J−2 à J, tâche « domicile uniquement » pour J+1 | Aller à **1 h 00**, puis **4 h 00** | À 1 h : encore dans l'absence (« Absence … : seules les tâches faisables hors domicile restent »). À 4 h : absence finie, la tâche de J+1 est dans la liste |
| H21 | Absence qui commence à J+1, Aucune alarme | Aller à **1 h 00**, puis **9 h 29** et attendre | Aucune notification à 1 h ; à 9 h 30 J+1, le rappel habituel seulement s'il y a une tâche faisable hors domicile (plus de « Bonne absence ! » depuis la 1.1.0) |

## D. Heure de réalisation (US-39)

| # | Préparation | Actions | Résultat attendu |
|---|---|---|---|
| H22 | Date flexible « Vaisselle » pour J | Aller à **1 h 00**, cocher, puis Sauvegarde › Exporter et ouvrir le fichier | L'occurrence a un `doneAt` égal à l'heure **simulée** de J+1 01:xx, en UTC (ex. `…T00:0x:…Z` en hiver à Paris). Rien n'est affiché dans l'app pour l'instant |

## Zones fragiles (à tester avec soin)

1. **Rappel rattrapé la nuit** : si le rappel de J n'a jamais pu partir (téléphone éteint toute la journée) et que l'app se réveille entre 0 h et 4 h, il part à ce moment-là, car on est encore J. Avant la 0.7.0, il était abandonné à minuit. Pas facile à reproduire avec les outils ; signale-moi tout rappel reçu la nuit.
2. **Réveil réglé avant 4 h** : il est ignoré, le rappel tombe à 9 h 30 (H12). Choix à valider.
3. **Notifications de la veille** gardées après 4 h : leurs boutons agissent sur l'état du moment (H15).
4. **Fuseau horaire et heure d'été** : la journée suit l'heure locale. Les nuits du 28 mars et du 31 octobre 2027 (Europe/Paris) sont couvertes par `core` `DaylightSavingTest` : journée de l'app, rappel du matin, réveil dans l'heure qui n'existe pas, heure répétée, moment des statistiques. Seule limite connue : les Outils de test (APK debug) décalent l'heure en minutes d'heure locale ; une heure simulée qui traverse un changement d'heure peut tomber une heure à côté.
5. **Changement de jour app ouverte** : vérifié chaque minute ; jusqu'à une minute de décalage visible (H4).
