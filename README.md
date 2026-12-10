# Hokori

Application Android hors ligne pour suivre des tâches récurrentes (ménage, administratif…).

*Hokori* (誇り / 埃) veut dire à la fois « fierté » et « poussière » en japonais : la poussière, c'est la tâche ; la fierté, c'est de l'avoir faite.

## État : incrément 2 (récurrence et créneaux)

Incrément 1 :
- Créer une tâche à date fixe (nom obligatoire), avec une gommette forme × couleur attribuée automatiquement.
- Voir la semaine (lundi → dimanche) avec les gommettes sous chaque jour, naviguer d'une semaine à l'autre.
- Liste « À faire aujourd'hui » ; un swipe vers la droite marque la tâche faite (gommette verte), « Annuler » pendant quelques secondes.

Incrément 2 :
- **Récurrence** (US-03) : aucune, chaque semaine, toutes les N semaines (2 à 52), chaque mois à la même date (le 31 → dernier jour des mois courts), chaque mois le Nᵉ jour de semaine (un 5ᵉ devient « le dernier »).
- **Créneau** (US-04) : période début → fin, combinable avec la récurrence ; par défaut la semaine lundi → dimanche. Un créneau ne peut pas être plus long que l'écart entre deux occurrences.
- **Affichage d'un créneau** (US-14) : gommette sur chaque jour de la période, « Il vous reste X j » dans la liste du jour (aujourd'hui compris).
- **Jour fixé** (US-15) : toucher un jour de la semaine › « Fixer ce jour » ; la gommette ne reste que ce jour-là, avec un contour noir. Valable pour cette période seulement ; « Retirer le jour fixé » l'annule. Avant le jour fixé, la tâche n'apparaît pas dans « À faire aujourd'hui ».
- **Mes tâches** (US-08) : menu ☰ › Mes tâches, recherche (sans tenir compte des accents) et filtres Toutes / Créneaux / Dates fixes / Ponctuelles.
- **Modifier** (US-09) : le nom change partout ; la planification ne change que les occurrences à venir non faites (une période en cours déjà faite n'est pas recréée).
- **Supprimer** (US-10) : les occurrences à venir disparaissent, l'historique reste, la gommette redevient libre.
- **Exporter** (US-34) : menu ☰ › Sauvegarde › Exporter, fichier JSON versionné (`formatVersion`) enregistré via le sélecteur de fichiers Android.

Les occurrences récurrentes sont matérialisées sur un an glissant, prolongé à chaque ouverture de l'app.

## Architecture

| Module | Rôle |
|---|---|
| `core` | Moteur de règles en Kotlin pur (gommettes, occurrences, semaine, statuts), horloge injectable, tests unitaires. Aucune dépendance Android. |
| `app` | Interface Jetpack Compose (Material 3), base Room versionnée (schémas exportés dans `app/schemas`), ViewModels. |

Les occurrences sont matérialisées en base : statuts, jours fixés et décisions d'absence seront stockés par occurrence.

## Construire et installer

Prérequis : Android Studio récent (ou JDK 17 + SDK Android 36).

```bash
./gradlew :app:installDebug     # installe l'APK de debug sur le téléphone branché (débogage USB activé)
./gradlew :core:test            # tests du moteur
./gradlew -PcoreOnly=true :core:test   # idem, sans SDK Android
```

Chaque push déclenche la GitHub Action « Android », qui lance les tests et publie l'APK de debug en artefact téléchargeable.

## Tests

| Niveau | Où | Lancement |
|---|---|---|
| Unitaires moteur | `core/src/test` | `./gradlew :core:test` |
| Unitaires app (Robolectric, JVM) | `app/src/test` | `./gradlew :app:testDebugUnitTest` |
| Système (Compose, émulateur/appareil) | `app/src/androidTest` | `./gradlew :app:connectedDebugAndroidTest` |

En CI :
- **Android** (chaque push et PR) : tests unitaires, APK, tests système sur API 34.
- **Régression** (lundi 6 h sur `main`, ou manuellement : Actions › Régression › Run workflow) : tests unitaires + tests système sur API 26, 30 et 34 (liste modifiable au lancement). Le résumé des résultats s'affiche sur la page du run ; les rapports HTML sont en artefacts.

La campagne de régression (automatique et manuelle) est décrite dans [docs/campagne-regression.md](docs/campagne-regression.md).

### Traçabilité des tests système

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
| `DatabaseSchemaTest` (migration v1 → v2 avec données) | T-01 |
| `AppIdentitySystemTest` (nom « Hokori » et icône dans le lanceur) | — (identité de l'app) |

### Traçabilité des tests unitaires (incrément 2)

| Classe | User stories |
|---|---|
| `core` `RecurrenceTest` | US-03, US-04 (calcul des occurrences, 31 du mois, 5ᵉ jour de semaine, validation) |
| `core` `RescheduleTest` | US-09 (passé conservé, futur recalculé) |
| `core` `SlotPlannerTest` | US-14, US-15 |
| `app` `RecurringTaskRepositoryTest` | US-03, US-04, US-08, US-09, US-10, US-15, US-34 |
| `app` `TaskFormViewModelTest` | US-03, US-04, US-09, US-10 |
| `app` `TaskListViewModelTest` | US-08 |
| `app` `BackupViewModelTest` | US-34 |
