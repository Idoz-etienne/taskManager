# Hokori

Application Android hors ligne pour suivre des tâches récurrentes (ménage, administratif…).

*Hokori* (誇り / 埃) veut dire à la fois « fierté » et « poussière » en japonais : la poussière, c'est la tâche ; la fierté, c'est de l'avoir faite.

## État : incrément 1 (squelette)

- Créer une tâche ponctuelle à date fixe (nom obligatoire), avec une gommette forme × couleur attribuée automatiquement.
- Voir la semaine (lundi → dimanche) avec les gommettes sous chaque jour, naviguer d'une semaine à l'autre.
- Liste « À faire aujourd'hui » ; un swipe vers la droite marque la tâche faite (gommette verte), « Annuler » pendant quelques secondes.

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

### Traçabilité des tests système

| Test (`DemoScenarioTest`) | User stories |
|---|---|
| `demo_creer_voir_cocher_annuler` | US-01, US-02, US-11, US-12, US-13 |
| `accueil_vide_affiche_la_semaine_et_un_message_neutre` | US-11, US-13 |
| `retour_sans_enregistrer_ne_cree_rien` | US-01 |
| `tache_d_un_autre_jour_visible_dans_sa_semaine_seulement` | US-11, US-13 |
| `DatabaseSchemaTest` | T-01 |
| `AppIdentitySystemTest` (nom « Hokori » et icône dans le lanceur) | — (identité de l'app) |
