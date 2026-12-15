# ToDoToday

Application Android de gestion de tâches, développée en **Kotlin** avec **Jetpack Compose** et **Room**.
Elle fournit aussi les tâches au widget de mon écran d'accueil [Retrofutur](https://github.com/Suzdeloffre/Retrofutur).

> Application temporaire : à terme, elle sera remplacée par [LifeQuest](https://github.com/Suzdeloffre/LifeQuest-ERP),
> qui reprend le même modèle de tâches et le même moteur de récurrence.

## Fonctionnalités

- Tâches par catégorie, priorité (avec montée automatique à l'approche de l'échéance), sous-tâches
- **Étapes avec échéance et priorité** : chaque sous-tâche peut avoir sa date et sa priorité ;
  l'étape en cours donne sa priorité à la tâche, qui change de place dans la liste au fil des étapes.
  Les étapes apparaissent aussi dans le calendrier et le widget
- Vues liste, matrice d'Eisenhower et calendrier ; statistiques ; liste de courses
- **Tâches récurrentes** : tous les N jours / semaines / mois / ans, plusieurs jours de la semaine,
  « le 2e mardi », « le dernier jour du mois », calendrier fixe ou à partir de la réalisation
- Sauter une occurrence ou arrêter une série, en gardant l'historique
- Widget d'accueil et notifications d'échéance
- Accès aux tâches pour Retrofutur via un `ContentProvider`

## Récurrence

Chaque occurrence est une ligne de la base ; les occurrences d'une même tâche partagent une **série**
(`seriesUuid`, règle, date de départ). Cocher une occurrence crée la suivante une seule fois ; la décocher la supprime.
Le moteur (`data/recurrence/RecurrenceEngine.kt`) suit la spécification commune avec LifeQuest
(`LifeQuest/shared/recurrence/SPEC.md`) et passe ses 25 cas de test.

```bash
./gradlew testDebugUnitTest   # moteur de récurrence + scénarios cocher / décocher / sauter / supprimer
./gradlew assembleDebug       # APK dans app/build/outputs/apk/debug/
```

## Étapes (sous-tâches datées)

Exemple : « Cadeau pour papa » = trouver l'idée (Important), commander (Rapide, dans 2 jours), emballer.
La **première étape non cochée** est l'étape en cours : sa priorité (ou celle de la tâche) sert de base,
et la montée de priorité se fait sur l'échéance la plus proche entre l'étape et la tâche.
Cocher une étape fait passer la tâche à la priorité de l'étape suivante. Logique dans
`data/model/SubtaskSchedule.kt` ; les étapes restent stockées dans `subtasksJson` (pas de migration).

## Tests

`scripts/tests.sh` lance les tests JVM (unitaires et Robolectric) puis liste les scénarios à vérifier à la main.
Scénarios d'acceptation : `docs/tests/ACCEPTATION.md` ; cahier des charges : `docs/CAHIER_DES_CHARGES.md` ;
rapports : `docs/rapports/`.

## Base de données

Room, version 3, schéma exporté dans `app/schemas/`. Toute évolution du schéma doit fournir une migration :
l'application ne s'efface plus silencieusement lors d'une mise à jour.

---

Projet personnel — portfolio : https://suzdeloffre.github.io/portfolio-BUT3/
