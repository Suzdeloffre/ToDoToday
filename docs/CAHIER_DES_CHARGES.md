# ToDoToday — Cahier des charges v2

> Version 2 du 2 décembre 2026. Ce document décrit l'architecture actuelle et les raisons de ses choix (section 2), liste les écarts constatés avec le cahier des charges d'origine (sections 3 et 4), puis donne les exigences révisées et validées (section 5) et les décisions prises (section 6). Une version PDF de l'architecture est disponible : [architecture-todotoday.pdf](architecture-todotoday.pdf).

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

## 5. Exigences révisées (v2), validées le 2 décembre 2026

### 5.1 Cycle de vie d'une tâche
- **E1.** Une tâche cochée aujourd'hui passe dans une section **« Terminées »** en bas de la liste (et du tableau), barrée et grisée.
- **E2.** Décocher une tâche de cette section la **remet automatiquement** dans la liste. Pour une tâche récurrente, l'occurrence suivante qui avait été créée est retirée.
- **E3.** Dès le lendemain, les tâches terminées sortent des vues mais restent en base pour les statistiques. Il n'y a pas d'écran Historique.
- **E4.** Pas de suppression automatique de l'historique. Le nettoyage reste manuel (écran Statistiques).

### 5.2 Priorités et escalade
- **E5.** Chaque tâche garde une **priorité choisie** (`basePriority`). La **priorité affichée** en est déduite selon l'échéance, donc l'escalade est **réversible** : repousser l'échéance fait revenir la tâche à sa priorité choisie.
- **E6.** Quand l'échéance est à **3 jours ou moins** (ou dépassée), la priorité monte ainsi : Autre → Urgent, Rapide → Urgent, Important → Important et urgent, **Urgent → Important et urgent**. Le seuil de 3 jours vaut pour toutes les priorités et se règle dans Réglages.
- **E7.** Sans échéance, la priorité ne change jamais.
- **E8.** L'escalade est recalculée au lancement, au retour dans l'app, après chaque enregistrement et par le travail quotidien. Le widget est rafraîchi ensuite.
- **E9.** Changer la priorité à la main (éditeur ou glisser-déposer) change la priorité choisie.
- **E10.** La notification quotidienne part à l'heure choisie dans Réglages.

### 5.3 Dates
- **E11.** Date de début : aujourd'hui par défaut.
- **E12.** Date de fin **facultative**. Si elle est renseignée, elle doit être postérieure ou égale à la date de début.

### 5.4 Catégories
- **E13.** Nom, couleur et ordre des catégories modifiables, avec ajout et suppression. Les onglets sont écrits en texte foncé sur fond pastel, pour rester lisibles.
- **E14.** Pour supprimer une catégorie qui contient des tâches, l'app **demande vers quelle catégorie les déplacer**. Si l'utilisateur annule, la catégorie n'est pas supprimée. La dernière catégorie ne peut pas être supprimée.

### 5.5 Vues
- **E15.** Liste : Rapide, puis Important et urgent, Urgent, Important, Autre, puis la section Terminées.
- **E16.** Tableau : bande Rapide au-dessus, puis grille 2×2.
- **E17.** Calendrier : quand on touche un jour, ses tâches s'affichent **en entier sous le calendrier** (corrige le bug où les noms étaient cachés).
- **E18.** Les sous-tâches, le calendrier et la liste de courses sont conservés.

### 5.6 Statistiques
- **E19.** Réalisées le jour prévu / en retard de 1 à 3 jours / en retard de plus de 3 jours.
- **E20.** Par catégorie, par priorité, et dans un **tableau croisé priorité × catégorie**.

### 5.7 Widget ToDoToday
- **E21.** Il affiche d'abord les tâches **en retard**, puis celles du jour, triées par priorité.
- **E22.** La liste défile. Chaque ligne porte une pastille à la couleur de la priorité et une **case pour cocher la tâche depuis le widget**. Toucher le titre ouvre l'app.

### 5.8 Retrofutur
- **E23.** Dans Retrofutur, toucher « todo » **ouvre l'application ToDoToday**.

### 5.9 Récurrence (inchangée)
- **E24.** Tous les N jours, semaines, mois ou ans ; plusieurs jours de la semaine ; « le 2e mardi » ; « le dernier jour du mois » ; fin de série ; calendrier fixe ou « après réalisation » ; sauter une occurrence ; arrêter la série en gardant l'historique.

### 5.10 Données
- **E25.** **Export / import** de toutes les données (catégories et tâches, terminées comprises) dans un fichier JSON, depuis Réglages. L'import remplace tout, après confirmation.
- **E26.** La base reste en version 3 : aucune migration n'est nécessaire pour la v2.

### 5.11 Esthétique
- **E27.** Pastel kawaii, coins arrondis, thème sombre, contraste lisible.

### 5.12 Étapes avec échéance et priorité (ajout du 15 décembre 2026)
Exemple : « Cadeau d'anniversaire pour papa » = trouver l'idée, commander ou aller chercher le cadeau, l'emballer.
Chaque étape demande un effort différent et doit être finie à temps pour que la tâche le soit.
- **E28.** Chaque sous-tâche (étape) peut avoir sa propre **échéance** et sa propre **priorité** (par défaut : celle de la tâche).
- **E29.** Les étapes se font dans l'ordre : la **première étape non cochée** est l'étape en cours. Elle donne à la tâche sa priorité de base et son échéance, qui est la plus proche entre l'échéance de l'étape et celle de la tâche. L'escalade (E6) s'applique à cette échéance. Cocher une étape fait passer la tâche à la priorité de l'étape suivante, donc elle change de place dans la liste ; la décocher la fait revenir.
- **E30.** Changer la priorité à la main (glisser-déposer) change celle de l'étape en cours si elle en a une, sinon celle de la tâche.
- **E31.** Pour une tâche récurrente, l'occurrence suivante remet les étapes à faire et décale leurs échéances d'autant que l'échéance de la tâche.
- **E32.** La carte de la tâche affiche l'étape en cours, sa priorité et le temps restant. L'éditeur prévient si une étape finit après la tâche. Le stockage reste dans `subtasksJson` : pas de changement de schéma, la base reste en version 3.
- **E33.** Le **calendrier** montre aussi les échéances des étapes non cochées : point plein pour une tâche, cercle pour une étape, à la couleur de sa priorité. Le jour choisi liste les tâches puis les étapes (« ➡️ étape », « Étape de « tâche » ») ; on peut cocher une étape depuis le calendrier, la toucher ouvre la tâche.
- **E34.** Le **widget** trie selon l'échéance qui compte (la plus proche entre l'étape en cours et la tâche) : une étape en retard met la tâche en tête. Sous le titre : « ➡️ étape · échéance de l'étape · fin date de la tâche ».

---

## 6. Décisions prises (questions de la v1)

| Question | Décision |
|---|---|
| Annuler une coche | Section « Terminées » en bas de liste, décocher remet la tâche dans la liste. |
| Écran Historique | Non. |
| Urgent → Important et urgent | Oui, seuil de 3 jours pour toutes les priorités. |
| Date de fin | Facultative. |
| Suppression de catégorie | Demander vers quelle catégorie déplacer les tâches, sinon annuler la suppression. |
| Cocher depuis le widget | Oui. |
| Fonctions ajoutées | Toutes conservées ; corriger l'affichage du calendrier. |
| Export / import | Oui. |
| Retrofutur | « todo » ouvre ToDoToday. |
