# Hokori

Application Android hors ligne pour suivre des tâches récurrentes (ménage, administratif…).

*Hokori* (誇り / 埃) veut dire à la fois « fierté » et « poussière » en japonais : la poussière, c'est la tâche ; la fierté, c'est de l'avoir faite.
## En bref

Version actuelle : **1.15.1**. Historique des versions : [CHANGELOG.md](CHANGELOG.md) ; détail incrément par incrément : [docs/fonctionnalites.md](docs/fonctionnalites.md).

- **Tâches** : date fixe ou créneau, récurrence (semaines, mois), date ferme ou flexible, faisable hors domicile ou non, catégories, une gommette forme × couleur par tâche.
- **Accueil** : semaine ou mois, liste « À faire aujourd'hui », cocher d'un geste, prendre de l'avance, rattraper une tâche manquée pendant 7 jours. La journée commence à 4 h.
- **Retards** : une date flexible glisse au lendemain 2 fois au plus ; une date ferme est manquée le lendemain ; un créneau n'est jamais décalé.
- **Absences** : hachures, règles automatiques et conflits à arbitrer.
- **Rappels** : une notification par jour à l'heure du réveil (sinon 9 h 30), notifications de décalage avec « Déjà faite ».
- **Motivation** : messages d'accueil bienveillants, statistiques positives, badges (socle, surprises, Héritage) et éclat qui colore peu à peu l'app.
- **Sauvegarde** : export et import JSON (Réglages › Sauvegarde), et sauvegarde Android (base et réglages).

### Code visuel des gommettes

| Gommette | Signification |
|---|---|
| Pleine, couleur pastel de la tâche | À faire |
| Verte / rouge / grise | Faite / manquée / annulée |
| Contour noir plein | Jour fixé dans un créneau |
| Badge « Xj » (vue semaine) | Créneau : jours restants, aujourd'hui compris |
| Pleine + contour en points gris clair (sur aujourd'hui) | Créneau en retard |
| Contour en points gris clair, sans remplissage | Fantôme : jour quitté par une date flexible décalée |
| Jour hachuré | Absence (direction des hachures propre à chaque absence) |

## Installer sur le téléphone

**Version publiée** (recommandé) : GitHub › **Releases** › dernière version › `Hokori-X.Y.Z.apk` (la vraie app, signée, depuis la 1.0.0) ou `Hokori-X.Y.Z-debug.apk` (« Hokori-debug » : app séparée, avec les Outils de test et ses propres données). Le workflow **Release** la publie automatiquement à chaque nouvelle version arrivée sur `main` (notes tirées du [CHANGELOG](CHANGELOG.md)). La télécharger depuis le téléphone, l'ouvrir et autoriser l'installation depuis cette source si Android le demande.

**Version d'une branche en cours** :
1. GitHub › onglet **Actions** › workflow **Android** › dernier run vert de la branche voulue.
2. En bas de la page, artefact **taskmanager-debug-apk** : le télécharger et le dézipper.
3. Copier `app-debug.apk` sur le téléphone et l'installer.
4. Une nouvelle version s'installe **par-dessus** la précédente : les données sont conservées (migrations de base testées, et la CI installe chaque nouvel APK par-dessus la dernière Release). Ne pas désinstaller avant, sinon les données sont perdues (pensez à Réglages › Sauvegarde › Exporter).

**Signature** : depuis la 0.13.5, tous les APK debug (CI, Release, Android Studio) sont signés avec la même clé de debug, `keystore/debug.keystore` (publique par choix, mot de passe `android`). Les versions jusqu'à la 0.13.4 avaient chacune une clé différente : pour passer à la 0.13.5, exporter, désinstaller, installer, importer (une dernière fois).

**1.0.0, APK release signé** : `Hokori-X.Y.Z.apk` est réduit par R8 et signé avec une clé de release secrète (secrets GitHub `HOKORI_KEYSTORE_BASE64`, `HOKORI_KEYSTORE_PASSWORD`, `HOKORI_KEY_ALIAS`, `HOKORI_KEY_PASSWORD`, jamais dans le dépôt). L'APK debug a désormais le paquet `com.idoz.taskmanager.debug` et s'appelle « Hokori-debug » : il s'installe à côté. Pour passer de la 0.14.x (debug) à la 1.0.0 (release) : exporter, désinstaller l'ancienne Hokori, installer `Hokori-1.0.0.apk`, importer (une dernière fois).

**Avec Android Studio ou le SDK** (JDK 17 + SDK Android 36) : brancher le téléphone en débogage USB, puis `./gradlew :app:installDebug`.

## Construire

```bash
./gradlew :app:assembleDebug           # APK dans app/build/outputs/apk/debug/
./gradlew -PcoreOnly=true :core:test   # moteur seul, sans SDK Android
```

## Architecture

| Module | Rôle |
|---|---|
| `core` | Moteur de règles en Kotlin pur : gommettes, occurrences, récurrences, semaine, retards et décalages (`DelayEngine`), heure du rappel (`ReminderPolicy`), absences et conflits (`AbsenceEngine`, `AbsenceCalendar`), sélection de plage (`RangeSelection`), grille du mois, message du jour, choix de gommette et bouton + (`MonthGrid`, `Greetings`, `StickerPicker`, `QuickAdd`), catégories (`CategoryRules`), statistiques (`Stats`), badges (`BadgeCatalog`, `BadgeEngine`), éclat (`Eclat`), rattrapage (`CatchUp`). Horloge injectable (`FixedClock` dans les tests). Aucune dépendance Android. |
| `app` | Interface Jetpack Compose (Material 3), ViewModels, base Room versionnée (v7 ; schémas exportés dans `app/schemas`, une migration testée par version). Notifications et alarmes dans `notify` (`DailyReminder`, `Notifier`, récepteurs). Injection manuelle. |

Les occurrences sont matérialisées en base sur un an glissant, prolongé à chaque ouverture de l'app : statuts, jours fixés et décalages sont stockés par occurrence. La mise à jour des statuts (`TaskRepository.refreshDay`) tourne à chaque ouverture, au changement de jour de l'app à 4 h (app ouverte, vérifié chaque minute) et à chaque passage du rappel quotidien (app fermée), qui décale donc aussi les dates flexibles en arrière-plan. L'état du rappel, le prénom et l'éclat sont dans les préférences de l'app.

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
- les tables de [traçabilité tests ↔ user stories](docs/tracabilite.md) ;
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

