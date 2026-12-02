# Rapport : optimisation de la session du 2 décembre 2026 et pistes d'amélioration

## 1. Comment le travail a été réparti

| Agent (modèle Sonnet) | Tâche | Fichiers réservés | Tokens | Durée |
|---|---|---|---|---|
| Récupération | Installer la version debug, copier la base, trouver les tâches cochées | téléphone (lecture) | ~35 k | 37 s |
| Audit | Comparer l'app au cahier des charges d'origine | lecture seule | ~83 k | 69 s |
| A | Section Terminées, escalade, échéance facultative, notification | DAO tâches, Repository, TaskViewModel, accueil, éditeur, worker | ~95 k | 5 min |
| B | Suppression de catégorie, calendrier, export/import, contraste | Réglages, CategoryDao, calendrier, onglets, sauvegarde | ~69 k | 5 min |
| C | Widget en liste et stats priorité × catégorie | widget, layouts, manifest, StatsScreen | ~63 k | 6,5 min |
| D | Retrofutur : « TODO » ouvre ToDoToday | dépôt Retrofutur | ~41 k | 5,5 min |

**Total délégué : ~386 k tokens, dont environ 270 k en parallèle.** Les quatre agents de code ont tourné en même temps : environ 6,5 minutes au lieu d'une vingtaine à la suite.

### Ce qui a économisé des tokens et du temps
- **Modèle Sonnet pour les agents** : il coûte moins cher qu'Opus et suffit pour des tâches bien cadrées. L'orchestration, les arbitrages et la relecture sont restés sur la session principale.
- **Fichiers réservés par agent** : chaque agent avait sa liste de fichiers et l'interdiction de toucher aux autres. Aucun conflit d'édition, et un seul commit final.
- **Consignes précises** : les agents ont reçu l'emplacement des bugs et les numéros de ligne trouvés par l'audit, donc ils n'ont pas eu à relire tout le projet.
- **Reprise d'un agent au lieu d'en relancer un** : l'ajout de la liste de courses à la sauvegarde a été demandé à l'agent B, qui avait déjà le contexte (environ 4 k tokens au lieu de 30 k ou plus).
- **Pas de relecture inutile** : la session principale n'a lu que les extraits nécessaires (accès aux réglages, clic du widget).

### Ce qui a coûté plus que nécessaire
- **Lecture initiale complète** des modèles, du Repository et du ViewModel par la session principale (avant votre demande de délégation) : environ 20 k tokens qu'un agent d'exploration aurait pu résumer.
- **L'audit a relu des fichiers** que les agents A, B et C ont relus ensuite. Un rapport d'audit plus détaillé, transmis tel quel, aurait évité ces doubles lectures.
- **Builds Gradle concurrents** : les agents se sont attendus mutuellement sur le verrou Gradle, et un build de B a échoué une fois à cause de KSP lancé en parallèle. Des **worktrees** séparés (un dossier par agent) éviteraient ce problème, au prix d'une fusion à la fin.
- **Contournements dus aux frontières de fichiers** :
  - L'agent A a lu le fichier interne des réglages au lieu d'un accès propre, que j'ai dû corriger.
  - L'agent C a mis une requête de statistiques directement dans l'écran.
  - L'agent B a placé des requêtes sur les tâches dans `CategoryDao`.

  Une petite phase « contrats partagés » avant le lancement (accès aux réglages, méthodes de DAO communes) l'aurait évité.

### Pistes pour les prochaines sessions
1. Commencer par **un seul agent d'exploration** qui produit une carte du code dans un fichier (`docs/CARTE_DU_CODE.md`), réutilisable par tous les agents et les sessions suivantes.
2. Créer un **CLAUDE.md** dans le dépôt (commandes de build, conventions : commentaires en anglais et textes en français, clé de signature, règle « pas de migration sans test »). Chaque agent le lit automatiquement : c'est moins de consignes à répéter.
3. **Définir d'abord les interfaces partagées** (fonctions de DAO ou de Repository), puis lancer les agents en parallèle.
4. Utiliser des **worktrees** quand plus de deux agents compilent en même temps.
5. Faire relire le résultat par un agent `/code-review` plutôt que par la session principale.

## 2. Pistes d'amélioration de ToDoToday (fonctionnel)

- **Plantage du glisser-déposer** : le journal du téléphone montre des `IndexOutOfBoundsException: Index: 1, Size: 1` répétées le 1er décembre (14h30, 14h36, 21h32…). Le glisser-déposer de la liste (`TaskListView.kt`, lignes 108 à 165) est suspect. **À corriger en priorité**, avec une bibliothèque éprouvée (`sh.calvin.reorderable`) et un changement de priorité seulement au lâcher.
- **Toucher le titre d'une ligne du widget** n'ouvre pas l'app : Android 14 bloque les ouvertures depuis un récepteur. Seul l'en-tête ouvre l'app. Il faudrait passer par un `PendingIntent` d'activité.
- **Sauvegarde automatique** : un export JSON hebdomadaire automatique dans un dossier choisi (WorkManager et accès au stockage).
- **Notification** : ajouter un bouton « Fait » et afficher les tâches en retard.
- **Version release** : réinstaller une version release quand la v2 sera validée. La version debug actuelle laisse la base lisible par `adb`, ce qui est pratique pour dépanner mais moins sûr.

## 3. Pistes d'amélioration du code

| Sujet | Constat | Proposition |
|---|---|---|
| Injection de dépendances | Le Repository est récupéré par `(application as TodoApplication).repository` à de nombreux endroits (écrans, widget, worker). | Un petit conteneur (`AppContainer`) ou Hilt. |
| Logique dans les écrans | `StatsScreen` charge lui-même ses données ; `SettingsViewModel` mélange réglages, statistiques, catégories et sauvegarde. | Séparer en `StatsViewModel`, `CategoryViewModel` et `BackupViewModel`. |
| DAO | Des requêtes sur les tâches se trouvent dans `CategoryDao` (sauvegarde, déplacement). | Les remettre dans `TaskDao` et ajouter un `BackupDao`. |
| Tests | Les fakes de DAO doivent être complétés à la main à chaque nouvelle méthode. | Tests Room en mémoire (Robolectric) au lieu de faux DAO. |
| Textes | Les textes de l'UI sont codés en dur dans le Kotlin. | Les passer dans `strings.xml`. |
| Couleurs | Les couleurs de priorité sont dupliquées entre `Priority.kt` et `Color.kt`. | Une seule source. |
| Dates | `DateUtils` mélange `java.time` et `Calendar` / `SimpleDateFormat`. | Tout passer en `java.time`. |
| Identifiant d'app | `com.example.todotoday` | Le changer n'est possible qu'avec une nouvelle installation. À faire au moment du passage à LifeQuest, pas avant. |
| CI | Aucune | Une GitHub Action `testDebugUnitTest` à chaque push. |
