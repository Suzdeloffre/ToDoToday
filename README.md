# ToDoToday

Application Android de gestion de tâches, développée en **Kotlin** avec **Jetpack Compose** et **Room**, avec tâches récurrentes, widget d'accueil et esthétique pastel « kawaii ».
Elle fournit aussi les tâches au widget de mon écran d'accueil [Retrofutur](https://github.com/Suzdeloffre/Retrofutur).

> Application temporaire : à terme, elle sera remplacée par [LifeQuest](https://github.com/Suzdeloffre/LifeQuest-ERP),
> qui reprend le même modèle de tâches et le même moteur de récurrence.

## Contexte

Projet personnel, réalisé seule, novembre – décembre 2026.

## Fonctionnalités

- Tâches par catégorie, priorité (avec montée automatique à l'approche de l'échéance), sous-tâches
- **Étapes avec échéance et priorité** : chaque sous-tâche peut avoir sa date et sa priorité ;
  l'étape en cours donne sa priorité à la tâche, qui change de place dans la liste au fil des étapes.
  Les étapes apparaissent aussi dans le calendrier et le widget
- Cinq priorités : « Important et urgent », « Urgent », « Important », « Autre » et « Rapide »
- Vues liste, matrice d'Eisenhower et calendrier ; section « Terminées » ; statistiques ; liste de courses
- **Tâches récurrentes** : tous les N jours / semaines / mois / ans, plusieurs jours de la semaine,
  « le 2e mardi », « le dernier jour du mois », calendrier fixe ou à partir de la réalisation
- Sauter une occurrence ou arrêter une série, en gardant l'historique
- Widget d'accueil et notifications d'échéance
- Sauvegarde et restauration de toutes les données au format JSON
- Accès aux tâches pour Retrofutur via un `ContentProvider`

## Technologies

Kotlin 2.0, Jetpack Compose (Material 3), Room, WorkManager (notifications), kotlinx.serialization (sauvegarde),
widget Android (RemoteViews). Tests : JUnit et Robolectric. Android 7.0 (API 24) minimum.

## Installation

Prérequis : Android Studio (ou JDK 17 et le SDK Android).

```bash
git clone https://github.com/Suzdeloffre/ToDoToday.git
cd ToDoToday
./gradlew assembleDebug       # APK dans app/build/outputs/apk/debug/
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Récurrence

Chaque occurrence est une ligne de la base ; les occurrences d'une même tâche partagent une **série**
(`seriesUuid`, règle, date de départ). Cocher une occurrence crée la suivante une seule fois ; la décocher la supprime.
Le moteur (`data/recurrence/RecurrenceEngine.kt`) suit la spécification commune avec LifeQuest
([`shared/recurrence/SPEC.md`](https://github.com/Suzdeloffre/LifeQuest-ERP/tree/main/shared/recurrence) dans le dépôt LifeQuest-ERP)
et passe ses 25 cas de test.

## Étapes (sous-tâches datées)

Exemple : « Cadeau pour papa » = trouver l'idée (Important), commander (Rapide, dans 2 jours), emballer.
La **première étape non cochée** est l'étape en cours : sa priorité (ou celle de la tâche) sert de base,
et la montée de priorité se fait sur l'échéance la plus proche entre l'étape et la tâche.
Cocher une étape fait passer la tâche à la priorité de l'étape suivante. Logique dans
`data/model/SubtaskSchedule.kt` ; les étapes restent stockées dans `subtasksJson` (pas de migration).

## Tests

```bash
./gradlew testDebugUnitTest   # moteur de récurrence + scénarios cocher / décocher / sauter / supprimer
scripts/tests.sh              # tests automatiques + liste des scénarios à vérifier à la main
scripts/tests.sh --build      # idem, puis construction de l'APK
```

Trois niveaux : tests unitaires (logique pure), tests fonctionnels sur la JVM (Robolectric, Room en mémoire, écrans Compose)
et scénarios d'acceptation (`docs/tests/ACCEPTATION.md`), un par exigence du cahier des charges.

## Base de données

Room, version 3, schéma exporté dans `app/schemas/`. Toute évolution du schéma doit fournir une migration :
l'application ne s'efface plus silencieusement lors d'une mise à jour.

## Structure

```
app/src/main/java/com/example/todotoday/
├── data/
│   ├── db/            # base Room et DAO
│   ├── model/         # Task, Subtask (+ SubtaskSchedule), Category, Priority, ShoppingItem
│   ├── recurrence/    # règle et moteur de récurrence
│   ├── repository/    # TaskRepository (règles métier : escalade, séries)
│   └── backup/        # export / import JSON
├── ui/                # écrans Compose : accueil (liste, matrice, calendrier), édition, stats, courses, réglages
├── viewmodel/         # TaskViewModel, SettingsViewModel, ShoppingViewModel
├── provider/          # ContentProvider lu par Retrofutur
├── widget/            # widget d'écran d'accueil
└── worker/            # notifications d'échéance (WorkManager)
docs/
├── CAHIER_DES_CHARGES.md          # architecture, écarts constatés, exigences révisées
├── architecture-todotoday.pdf
├── RAPPORT_OPTIMISATION_2026-12-02.md
├── rapports/                      # rapports de fin de tâche
└── tests/                         # stratégie de test et scénarios d'acceptation
```

---

Projet personnel — portfolio : https://suzdeloffre.github.io/portfolio/
