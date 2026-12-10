# Hokori

Application Android hors ligne pour suivre des tâches récurrentes (ménage, administratif…).

*Hokori* (誇り / 埃) veut dire à la fois « fierté » et « poussière » en japonais : la poussière, c'est la tâche ; la fierté, c'est de l'avoir faite.

## Fonctionnalités livrées

Version actuelle : **0.4.0** (incrément 4 sur 6 du MVP, découpage en user stories US-xx).

### Incrément 1 : squelette (0.1.0)

- Créer une tâche à date fixe (nom obligatoire), avec une gommette forme × couleur attribuée automatiquement.
- Voir la semaine (lundi → dimanche) avec les gommettes sous chaque jour, naviguer d'une semaine à l'autre.
- Liste « À faire aujourd'hui » ; un swipe vers la droite marque la tâche faite (gommette verte), « Annuler » pendant quelques secondes.

### Incrément 2 : récurrence et créneaux (0.2.0)

- **Récurrence** (US-03) : aucune, chaque semaine, toutes les N semaines (2 à 52), chaque mois à la même date (le 31 → dernier jour des mois courts), chaque mois le Nᵉ jour de semaine (un 5ᵉ devient « le dernier »).
- **Créneau** (US-04) : période début → fin, combinable avec la récurrence ; par défaut la semaine lundi → dimanche. Un créneau ne peut pas être plus long que l'écart entre deux occurrences.
- **Affichage d'un créneau** (US-14) : gommette sur chaque jour de la période, « Il vous reste X j » dans la liste du jour (aujourd'hui compris).
- **Jour fixé** (US-15) : toucher un jour de la semaine › « Fixer ce jour » ; la gommette ne reste que ce jour-là, avec un contour noir. Valable pour cette période seulement ; « Retirer le jour fixé » l'annule. Avant le jour fixé, la tâche n'apparaît pas dans « À faire aujourd'hui ».
- **Mes tâches** (US-08) : menu ☰ › Mes tâches, recherche (sans tenir compte des accents) et filtres Toutes / Créneaux / Dates fixes / Ponctuelles.
- **Modifier** (US-09) : le nom change partout ; la planification ne change que les occurrences à venir non faites (une période en cours déjà faite n'est pas recréée).
- **Supprimer** (US-10) : les occurrences à venir disparaissent, l'historique reste, la gommette redevient libre.
- **Exporter** (US-34) : menu ☰ › Sauvegarde › Exporter, fichier JSON versionné (`formatVersion`) enregistré via le sélecteur de fichiers Android.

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

### Code visuel des gommettes

| Gommette | Signification |
|---|---|
| Pleine, couleur pastel de la tâche | À faire |
| Verte / rouge / grise | Faite / manquée / annulée |
| Contour noir plein | Jour fixé dans un créneau |
| Pleine + contour pointillé (sur aujourd'hui) | Créneau en retard |
| Contour pointillé, sans remplissage | Fantôme : jour quitté par une date flexible décalée |

### Prochains incréments

5 absences (dont : pas de rappel pendant une absence) · 6 confort (vue mois, message d'accueil, choix de gommette, bouton + pré-rempli, import).



## Installer sur le téléphone

**Sans outil de développement** (recommandé pour tester) :
1. GitHub › onglet **Actions** › workflow **Android** › dernier run vert de la branche voulue (`main` pour la version fusionnée).
2. En bas de la page, artefact **taskmanager-debug-apk** : le télécharger et le dézipper.
3. Copier `app-debug.apk` sur le téléphone, l'ouvrir et autoriser l'installation depuis cette source si Android le demande.
4. Une nouvelle version s'installe **par-dessus** la précédente : les données sont conservées (migrations de base testées). Ne pas désinstaller avant, sinon les données sont perdues (pensez à Sauvegarde › Exporter).

**Avec Android Studio ou le SDK** (JDK 17 + SDK Android 36) : brancher le téléphone en débogage USB, puis `./gradlew :app:installDebug`.

## Construire

```bash
./gradlew :app:assembleDebug           # APK dans app/build/outputs/apk/debug/
./gradlew -PcoreOnly=true :core:test   # moteur seul, sans SDK Android
```

## Architecture

| Module | Rôle |
|---|---|
| `core` | Moteur de règles en Kotlin pur : gommettes, occurrences, récurrences, semaine, retards et décalages (`DelayEngine`), heure du rappel (`ReminderPolicy`). Horloge injectable (`FixedClock` dans les tests). Aucune dépendance Android. |
| `app` | Interface Jetpack Compose (Material 3), ViewModels, base Room versionnée (v3 ; schémas exportés dans `app/schemas`, une migration testée par version). Notifications et alarmes dans `notify` (`DailyReminder`, `Notifier`, récepteurs). Injection manuelle. |

Les occurrences sont matérialisées en base sur un an glissant, prolongé à chaque ouverture de l'app : statuts, jours fixés et décalages sont stockés par occurrence. La mise à jour des statuts (`TaskRepository.refreshDay`) tourne à chaque ouverture, au passage de minuit (app ouverte) et à chaque passage du rappel quotidien (app fermée), qui décale donc aussi les dates flexibles en arrière-plan. Pas de changement de schéma de base dans l'incrément 4 (reste v3) ; l'état du rappel est dans les préférences de l'app.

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
| Date simulée | −1 jour, +1 jour, +7 jours, Date réelle | Décale la date vue par toute l'app (accueil, règles, notifications, alarmes reçues app fermée), puis applique les règles comme à l'ouverture de l'app ce jour-là : décalages notifiés, manquées, rappel recalculé. L'heure reste l'heure réelle. |
| Alarme du réveil | Réveil réel, Aucune alarme, Réveil à 7 h 00, Réveil dans 2 min | Remplace la prochaine alarme lue par l'app (US-24). « Dans 2 min » réarme le rappel du jour : la vraie alarme Android le déclenche environ 2 min plus tard, s'il y a une tâche à faire. |
| Rappel quotidien | Envoyer le rappel maintenant, Réarmer le rappel du jour | Affiche le dernier jour traité et le prochain passage. « Envoyer » montre tout de suite la notification du jour sans toucher à la programmation. |
| Notification de décalage | Renvoyer les notifications de décalage | Renvoie la notification (avec « Déjà faite ») de chaque date flexible décalée encore à faire aujourd'hui. |
| — | Tout remettre au réel, Ouvrir Hokori | Date et alarme réelles. |

Précautions :
- Le menu agit sur **vos vraies données** : avancer la date peut décaler ou marquer manquées vos tâches, et « Date réelle » ne l'annule pas. Exportez avant (Sauvegarde) ou utilisez des tâches de test.
- Les réglages sont conservés jusqu'à « Tout remettre au réel », même après fermeture de l'app.
- Ne pas forcer l'arrêt de l'app (Paramètres › Forcer l'arrêt) avant une alarme : Android annule alors ses alarmes.

Tests : `core` `SimulatedTimeTest` (calculs du temps simulé), `app` `DebugToolsTest` (Robolectric, `app/src/testDebug`), `DebugToolsSystemTest` (émulateur). Ils entrent dans la campagne de régression comme les autres. Vérifications manuelles : D1 à D5 de la [campagne](docs/campagne-regression.md#4-outils-de-test-apk-debug).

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
| `DatabaseSchemaTest` (migrations v1 → v2 et v2 → v3 avec données) | T-01 |
| `AppIdentitySystemTest` (nom « Hokori » et icône dans le lanceur) | — (identité de l'app) |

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
