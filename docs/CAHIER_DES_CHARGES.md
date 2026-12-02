# ToDoToday — Cahier des charges v2

> Version 2 du 2 décembre 2026. Ce document reprend le cahier des charges d'origine (section 4), décrit l'architecture actuelle et les raisons de ses choix (section 2), liste les écarts constatés (section 3), puis donne les exigences révisées (section 5) et les questions encore ouvertes (section 6).

---

## 1. Objectif

ToDoToday est une application Android de liste de tâches personnelle. Elle doit être simple, fonctionnelle et d'esthétique « cute / kawaii ». Elle classe les tâches par **catégorie** et par **priorité** (matrice d'Eisenhower plus « Rapide »), fait monter la priorité quand l'échéance approche, gère les tâches récurrentes, garde un historique pour les statistiques et alimente un widget d'écran d'accueil (le sien et celui de l'app Retrofutur).

Elle est temporaire : à terme, LifeQuest la remplacera en reprenant le même modèle de tâches et le même moteur de récurrence.

---

## 2. Rapport d'architecture

### 2.1 Vue d'ensemble

```
┌──────────────── UI (Jetpack Compose) ────────────────┐
│ HomeScreen (onglets catégories + Liste / Tableau /   │
│ Calendrier) · TaskBottomSheet (édition) · Stats ·    │
│ Réglages · Liste de courses                          │
└───────────────┬──────────────────────────────────────┘
                │ StateFlow
┌───────────────▼──────────────────────────────────────┐
│ ViewModels : TaskViewModel, SettingsViewModel,       │
│ ShoppingViewModel                                    │
└───────────────┬──────────────────────────────────────┘
                │
┌───────────────▼──────────────────────────────────────┐
│ TaskRepository : point d'entrée UNIQUE pour toute    │
│ modification (app, widget, Retrofutur)               │
│  · récurrence (RecurrenceEngine + RecurrenceRule)    │
│  · escalade de priorité · statistiques               │
└───────┬─────────────────────────────┬────────────────┘
        │                             │
┌───────▼────────┐          ┌─────────▼──────────────────┐
│ Room (SQLite)  │          │ DataStore (réglages)       │
│ tasks          │          │ thème, seuil, heure rappel │
│ categories     │          └────────────────────────────┘
└───────┬────────┘
        │ InvalidationTracker → notifyChange
┌───────▼───────────────────────┐   ┌───────────────────────┐
│ TaskContentProvider           │   │ TaskOverviewWidget    │
│ (lecture + cocher, Retrofutur)│   │ TaskNotificationWorker│
└───────────────────────────────┘   └───────────────────────┘
```

Le pattern est **MVVM** : les écrans Compose observent des `StateFlow` exposés par les ViewModels, et ceux-ci passent par le Repository. Room renvoie des `Flow`, donc toute modification de la base (par l'app, le widget ou Retrofutur) se propage seule à l'écran, sans rafraîchissement manuel.

### 2.2 Choix de base de données et pourquoi

| Choix | Pourquoi | Limite |
|---|---|---|
| **Room / SQLite local**, sans serveur | App personnelle, hors-ligne, sans compte ; Room vérifie les requêtes à la compilation et fournit des `Flow` réactifs. | Pas de synchronisation entre appareils ni de sauvegarde automatique (voir Q10). |
| **Deux tables** `tasks` et `categories`, liées par une clé étrangère | Catégories modifiables (nom, couleur, ordre) sans toucher aux tâches. | `onDelete = CASCADE` : **supprimer une catégorie supprime ses tâches et leur historique** (voir Q4). |
| **Priorité stockée en texte** (`"URGENT"`…) et non en entier | Lisible dans la base et robuste si l'ordre de l'enum change. | — |
| **Dates en texte `yyyy-MM-dd`** | Le tri alphabétique donne le tri chronologique, les comparaisons SQL sont simples (`startDate <= :today`), pas de piège de fuseau horaire pour une date « jour ». | `createdAt` / `updatedAt` restent en millisecondes (horodatages précis). |
| **Une ligne = une occurrence** pour les tâches récurrentes, regroupées par `seriesUuid` | L'historique de chaque occurrence est conservé, les stats « à l'heure / en retard » marchent par occurrence, et cocher une occurrence crée simplement la suivante. | Cocher crée la ligne suivante tout de suite ; décocher la supprime (si elle n'est pas faite). |
| **`uuid` stable** sur chaque tâche, `spawnedFromUuid`, `recurrenceSeed`, `basePriority` | Préparer l'import dans LifeQuest ou un futur serveur ; éviter les doublons (une occurrence ne crée la suivante qu'une fois) ; garder la « phase » de la récurrence ; repartir de la priorité choisie à chaque occurrence. | — |
| **Règle de récurrence et sous-tâches en JSON** dans une colonne | La règle est un objet versionné (v1) **partagé avec LifeQuest** ; les sous-tâches sont une petite liste toujours lue avec sa tâche. Pas besoin de tables ni de jointures. | Impossible de chercher dans les sous-tâches en SQL (pas nécessaire aujourd'hui). |
| **Index** sur `(isCompleted, completedDate, startDate)`, `categoryId`, `seriesUuid`… | Ils correspondent aux requêtes de l'écran d'accueil, des stats et de la récurrence. | — |
| **Schéma versionné** (v3), exporté dans `app/schemas/`, migrations obligatoires | Depuis la v3, une mise à jour ne peut plus effacer silencieusement les tâches. | Toute évolution du modèle (section 5) demande une migration v3 → v4. |
| **DataStore** pour les réglages | Il remplace SharedPreferences : asynchrone et typé. | Deux réglages ne sont pas lus par l'app (voir 3.2). |
| **ContentProvider** protégé par permissions | Retrofutur lit les tâches du jour et les échéances (`?scope=deadlines`) et peut cocher une tâche **via le Repository**, donc avec les mêmes règles de récurrence. | Le shell `adb` n'y a pas accès (normal). |
| **Clé de signature personnelle** hors dépôt | Mises à jour installables sans désinstaller, donc sans perdre les données. | La clé doit être sauvegardée. |

### 2.3 Choix de conception

- **Repository unique** : l'app, le widget et Retrofutur modifient les tâches par le même chemin, donc les règles (récurrence, transaction, notification de changement) ne sont jamais contournées.
- **Moteur de récurrence pur** (`RecurrenceEngine`, sans Android) : il est testable en JVM et suit la spécification commune avec LifeQuest (25 cas de test). Il gère les mois courts, « le 5e mardi » inexistant, le « dernier jour du mois », et propose deux ancrages : calendrier fixe ou « N jours après la réalisation ».
- **Escalade sans compteur de temps** : la priorité est recalculée à partir de la date d'échéance, ce qui évite d'avoir à stocker un état intermédiaire.
- **Bottom sheet** pour créer et modifier une tâche : c'est la « popup » demandée, avec Annuler et Sauvegarder.

---

## 3. Écarts constatés avec le cahier des charges d'origine

### 3.1 Ce qui fonctionne

- Onglets de catégories avec « Tout » ; modification du nom et de la couleur (dans Réglages).
- Les 5 priorités, avec les couleurs demandées.
- Vue liste (Rapide d'abord) et vue tableau (bande Rapide puis grille 2×2), plus une vue calendrier non demandée.
- Carte de tâche : fond à la couleur de la catégorie, case à cocher à la couleur de la priorité.
- Éditeur avec Annuler / Sauvegarder / Supprimer, et récurrence complète (N jours/semaines/mois/ans, plusieurs jours de la semaine, 2e mardi du mois, dernier jour du mois).
- Statistiques : à l'heure, 1 à 3 jours de retard, plus de 3 jours ; par catégorie ; par priorité.
- Look pastel kawaii et thème sombre.

### 3.2 Problèmes

| # | Problème | Gravité |
|---|---|---|
| P1 | **Une tâche cochée disparaît immédiatement** et ne peut plus être décochée : ni section « Terminées », ni « Annuler » (le code d'une section « Terminées » existe mais ne reçoit jamais de tâche). Le cahier des charges demandait que seules les tâches terminées **hier ou avant** disparaissent. | Bloquant |
| P2 | Le widget affiche les tâches du jour **avant** celles en retard (tri inversé). | Bug |
| P3 | L'escalade n'est lancée qu'au démarrage de l'app (pas chaque jour), avec un seuil fixé à 3 jours. Le réglage « seuil » n'est pas lu. | Bug |
| P4 | L'escalade n'est **pas réversible** : si on repousse l'échéance, la priorité reste haute. Passer par l'éditeur « grave » la priorité montée comme priorité de base et efface le marqueur « priorité manuelle ». | Bug |
| P5 | L'escalade fait aussi passer Urgent à Important et urgent, ce qui n'était pas demandé. | À trancher |
| P6 | Le réglage « heure du rappel » n'est pas utilisé : la notification part 24 h après le premier lancement. | Bug |
| P7 | Il manque les statistiques **priorité × catégorie**. | Manquant |
| P8 | Le widget est en texte brut (4 lignes max), sans couleurs ni case à cocher, et ignore les tâches sans échéance. | Limité |
| P9 | La vue liste cache les tâches dont la date de début est future, alors que le tableau et le calendrier les montrent. | Incohérent |
| P10 | Supprimer une catégorie supprime toutes ses tâches et leur historique (CASCADE). | Risque |
| P11 | La date de fin n'est pas contrôlée par rapport à la date de début (une fin avant le début est acceptée). | Mineur |
| P12 | Glisser-déposer en liste : la priorité change pendant le glissement et n'est pas restaurée si on annule. | Mineur |
| P13 | Il n'y a aucun nettoyage automatique des tâches terminées : seulement des boutons manuels dans Stats, dont l'un efface avant le mois *affiché*. | Mineur |

---

## 4. Cahier des charges d'origine (rappel)

> Application de todo list avec des catégories (« Tâches ménagères », « Tâches administratives », « Projet Pro », « Projet Perso », « Études », « Personnelle », « Pro ») en onglets ou boutons au-dessus, avec un bouton « Tout ». Catégories modifiables (nom, couleur).
> Cinq priorités : « Important et urgent » (rouge), « Urgent » (orange), « Important » (jaune), « Autre » (bleu), « Rapide » (vert).
> À l'ajout d'une tâche : catégorie, priorité, date de jour, date de fin. Quand l'échéance approche : Autre → Urgent, Important → Important et urgent, Rapide → Urgent. Sans date de fin, la priorité ne change pas.
> Accueil : catégories et boutons pour changer de vue. Vue tableau : Rapide en premier (hors tableau) puis tableau de 4 cases. Vue liste : Rapide puis Important et urgent, etc.
> Case à cocher à la couleur de la priorité, fond à la couleur de la catégorie.
> Les tâches traitées d'hier ou avant disparaissent mais restent en mémoire pour des statistiques : réalisées le jour prévu, en retard de 1 à 3 jours, en retard de plus ; par catégorie, par priorité, par priorité et catégorie.
> Modification complète dans une popup (sauvegarder / annuler), avec une fréquence : tous les jours, tous les 2 jours, chaque semaine un jour précis ou tous les 7 jours, tous les mois, ou personnalisé (tous les N jours / N semaines, le mardi de la 2e semaine du mois, tous les ans…).
> Un widget qui affiche les tâches du jour et celles en retard en priorité.
> Simple, esthétique fonctionnelle mais cute / kawaii.

---

## 5. Exigences révisées (v2)

Les points marqués **[à confirmer]** dépendent des réponses aux questions de la section 6.

### 5.1 Cycle de vie d'une tâche (corrige P1, P13)

- **E1.** Une tâche cochée **reste visible le jour même**, barrée et grisée, dans une section repliable « Faites aujourd'hui », et peut être décochée.
- **E2.** En cochant, un message « Tâche terminée — Annuler » s'affiche pendant quelques secondes.
- **E3.** Dès le lendemain, les tâches terminées sortent des vues mais restent en base pour les statistiques.
- **E4.** Un écran **Historique** (accessible depuis les statistiques) liste les tâches terminées, filtrables par date et par catégorie, et permet de les décocher. **[à confirmer]**
- **E5.** Pas de suppression automatique de l'historique **[à confirmer]** ; le nettoyage manuel efface « avant le mois précédent », comme son libellé l'indique.

### 5.2 Priorités et escalade (corrige P3, P4, P5, P6)

- **E6.** Chaque tâche garde une **priorité choisie** (celle de l'utilisateur) et une **priorité affichée**, qui est la priorité choisie, éventuellement montée par l'échéance. La priorité affichée est **calculée**, pas écrite en dur en base.
- **E7.** Règle de montée lorsque l'échéance est à N jours ou moins (N réglable, 3 par défaut) : Autre → Urgent, Rapide → Urgent, Important → Important et urgent, Urgent → Urgent **[à confirmer]**.
- **E8.** Si l'échéance est repoussée au-delà du seuil, la tâche **revient** à sa priorité choisie.
- **E9.** Le calcul est fait à chaque ouverture, à minuit et par le travail quotidien, donc le widget est juste lui aussi.
- **E10.** Changer la priorité à la main (éditeur ou glisser-déposer) fixe la priorité choisie. Une option « bloquer la priorité » désactive l'escalade pour cette tâche. **[à confirmer]**
- **E11.** La notification quotidienne part à l'heure choisie dans les réglages.

### 5.3 Dates

- **E12.** Date de début : aujourd'hui par défaut. Une tâche n'apparaît dans **toutes** les vues qu'à partir de cette date **[à confirmer]**, et une vue « À venir » montre les tâches futures.
- **E13.** Date de fin : **[à confirmer]** obligatoire ou facultative. Sans date de fin, aucune escalade.
- **E14.** La date de fin doit être postérieure ou égale à la date de début.

### 5.4 Catégories (corrige P10)

- **E15.** Nom, couleur et ordre des catégories modifiables, avec ajout et suppression possibles depuis l'accueil (appui long sur l'onglet) et depuis les réglages.
- **E16.** Supprimer une catégorie qui contient des tâches demande vers quelle catégorie les déplacer. L'historique n'est jamais supprimé en silence.

### 5.5 Vues

- **E17.** Liste : Rapide d'abord, puis Important et urgent, Urgent, Important, Autre ; en retard en tête de chaque groupe **[à confirmer]**.
- **E18.** Tableau : bande Rapide au-dessus, puis grille 2×2 (Important et urgent | Urgent / Important | Autre).
- **E19.** Le calendrier est conservé.
- **E20.** Le glisser-déposer change la priorité seulement au **lâcher**, et l'annulation restaure l'état d'origine.

### 5.6 Statistiques (corrige P7)

- **E21.** Réalisées le jour prévu / en retard de 1 à 3 jours / en retard de plus de 3 jours.
- **E22.** Nombre de tâches réalisées par catégorie, par priorité et **par priorité × catégorie** (tableau croisé).
- **E23.** Période réglable : semaine, mois ou année.

### 5.7 Widget (corrige P2, P8)

- **E24.** Il affiche d'abord les tâches **en retard**, puis celles du jour, triées par priorité.
- **E25.** Chaque ligne porte une pastille à la couleur de la priorité et une case qui coche la tâche directement depuis le widget. **[à confirmer]**
- **E26.** La liste défile s'il y a plus de tâches que de place.

### 5.8 Récurrence (déjà conforme)

- **E27.** La récurrence actuelle est conservée : tous les N jours, semaines, mois ou ans ; plusieurs jours de la semaine ; « le 2e mardi » ; « le dernier jour du mois » ; date de fin de série ; calendrier fixe ou « après réalisation » ; sauter une occurrence ; arrêter la série en gardant l'historique.

### 5.9 Esthétique

- **E28.** Pastel kawaii, coins arrondis et thème sombre, avec un **contraste suffisant** pour le texte des onglets.

### 5.10 Données

- **E29.** Base Room v4, avec une migration depuis v3 sans perte de données.
- **E30.** Export et import des tâches dans un fichier, pour ne plus dépendre d'une intervention en base pour récupérer des données. **[à confirmer]**

---

## 6. Questions ouvertes

1. **Annuler une coche** : préférez-vous la section « Faites aujourd'hui » (E1), le message « Annuler » (E2), ou les deux ?
2. **Historique** : voulez-vous un écran pour retrouver et décocher une tâche terminée hier ou avant (E4) ?
3. **Escalade** : Urgent doit-il passer à Important et urgent à l'approche de l'échéance (aujourd'hui oui, ce n'était pas demandé) ? Quel seuil : 3 jours, ou un seuil différent selon la priorité ?
4. **Escalade** : en cas de retard, faut-il un signal en plus (badge « en retard », tri en tête) ?
5. **Date de fin** : obligatoire ou facultative ? Le cahier des charges d'origine dit les deux.
6. **Date de début future** : la tâche doit-elle être cachée de toutes les vues jusqu'à cette date, ou seulement de la liste ?
7. **Suppression d'une catégorie** : faut-il déplacer ses tâches, les supprimer, ou interdire la suppression tant qu'elle contient des tâches ?
8. **Widget** : voulez-vous pouvoir cocher depuis le widget ? Combien de tâches afficher ?
9. **Fonctions ajoutées** (sous-tâches, calendrier, liste de courses, notifications) : sont-elles à garder toutes ? La liste de courses a-t-elle sa place dans ToDoToday ou plutôt dans LifeQuest ?
10. **Sauvegarde** : voulez-vous un export et un import en fichier, ou une sauvegarde automatique (Google Drive, Firebase comme Farkle) ?
11. **Statistiques** : sur quelle période (mois par défaut) ? Faut-il compter aussi les tâches non faites et en retard, pas seulement les terminées ?
12. **Priorité manuelle** : si vous déplacez une tâche à la main dans une autre priorité, l'escalade doit-elle encore pouvoir la faire monter ?
