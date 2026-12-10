# Campagne de régression

Mise à jour : incrément 3 (version 0.3.0).

## 1. Partie automatique

Workflow GitHub **Régression** (Actions › Régression › Run workflow ; automatique le lundi 6 h sur `main`) :

| Lot | Contenu | Où |
|---|---|---|
| Tests unitaires moteur | Règles de gommettes, semaine, récurrences, créneaux, modification, retards et décalages | `core/src/test` |
| Tests unitaires app | Dépôt Room, ViewModels, export JSON (Robolectric) | `app/src/test` |
| Tests système | Scénarios bout en bout sur émulateur API 26, 30 et 34 | `app/src/androidTest` |
| Migration de base | Base v1 avec données → v2, v2 → v3, puis utilisation normale | `DatabaseSchemaTest` |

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
| M9 | Créer une tâche flexible pour aujourd'hui sans la faire ; le lendemain, ouvrir l'app : elle est dans « À faire aujourd'hui » (« Décalée du … »), **fantôme pointillé** sur la veille | US-20 | Vrai passage de minuit, rendu du pointillé |
| M10 | Même chose avec une **date ferme** : rouge le lendemain | US-21 | Vrai passage de minuit |
| M11 | Laisser l'app **ouverte** au passage de minuit (écran allumé) : la liste du jour change d'elle-même dans la minute | US-19 | Horloge réelle |
| M12 | Créneau lun.–mer. non fait : le jeudi, gommette pleine **contour pointillé** sur jeudi seulement, en tête de liste ; un swipe la rend verte sur lun.–mer. | US-22 | Rendu visuel |
| M13 | Installer 0.3.0 par-dessus 0.2.0 avec des tâches : elles sont toutes en date flexible, rien n'a bougé | T-01, US-05 | Vraie mise à jour d'APK |
| M8 | Rotation de l'écran pendant la saisie d'une tâche et pendant une modification : rien n'est perdu ni dupliqué | — | Robustesse |

## 3. Historique

| Version | Incrément | Ajouts à la campagne |
|---|---|---|
| 0.1.0 | 1 | Création, semaine, swipe, identité Hokori |
| 0.2.0 | 2 | Récurrence, créneaux, jour fixé, Mes tâches, modification, suppression, export ; migration v1 → v2 |
| 0.3.0 | 3 | Date ferme / flexible, décalage et fantômes, manquées, créneau en retard, rattrapage ; migration v2 → v3 ; M9–M13 |
