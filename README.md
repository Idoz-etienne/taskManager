# Mes tâches

Application Android hors ligne pour suivre des tâches récurrentes (ménage, administratif…).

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
