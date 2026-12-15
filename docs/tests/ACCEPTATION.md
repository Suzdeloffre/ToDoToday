# Scénarios d'acceptation ToDoToday

Un scénario par exigence du cahier des charges (section 5). Type **Auto** : test JVM (`scripts/tests.sh`) ;
type **Manuel** : à vérifier sur le téléphone, sans jamais lancer `connectedAndroidTest`.

| ID | Exigence | Étapes | Résultat attendu | Type |
|---|---|---|---|---|
| A-01 | E1 | Cocher une tâche | Elle passe dans « Terminées » en bas, barrée et grisée | Auto: TaskLifecycleTest#tickMovesToCompletedToday_untickBringsItBack, CompletedSectionUiTest (liste et tableau) |
| A-02 | E2 | Décocher une tâche terminée (récurrente ou non) | Elle revient dans la liste ; l'occurrence suivante créée est retirée | Auto: TaskLifecycleTest#recurringTick_createsNextOccurrence_untickRemovesIt |
| A-03 | E3 | Tâche terminée hier | Absente de la liste et de « Terminées », encore en base | Auto: TaskLifecycleTest#completedYesterday_hiddenFromViews_butCountedInStats |
| A-04 | E4 | Tâche terminée depuis longtemps, escalade lancée | Rien n'est supprimé automatiquement | Auto: TaskLifecycleTest#completedTasksAreNeverDeletedAutomatically |
| A-05 | E5 | Échéance proche puis repoussée | La priorité affichée remonte puis revient à la priorité choisie | Auto: TaskLifecycleTest#escalationIsReversibleOnRealDb |
| A-06 | E6 | Échéance à 3 jours ou moins (ou dépassée) | Autre/Rapide devient Urgent ; Important/Urgent devient Important et urgent ; seuil réglable | Auto: TaskRepositoryEscalationTest#appliesTheEscalationTable, PriorityTest#thresholdIsInclusive_andConfigurable |
| A-07 | E7 | Tâche sans échéance | La priorité ne change jamais | Auto: PriorityTest#noDeadline_neverEscalates |
| A-08 | E8 | Ouvrir l'app, revenir dans l'app, enregistrer une tâche | L'escalade est recalculée et le widget se rafraîchit | Manuel |
| A-09 | E9 | Changer la priorité dans l'éditeur | La priorité choisie (base) change | Auto: TaskLifecycleTest#manualPriorityChange_becomesBasePriority |
| A-10 | E9 | Glisser une tâche dans la liste | Ordre changé ; priorité changée seulement au lâcher ; pas de plantage | Auto: ReorderLogicTest (ordre, priorité au lâcher, pas de plantage) ; fluidité sur appareil : Manuel |
| A-11 | E10 | Régler l'heure dans Réglages, attendre | La notification quotidienne arrive à l'heure choisie | Manuel |
| A-12 | E11, E12 | Créer une tâche sans échéance ; saisir une fin avant le début | Début = aujourd'hui par défaut ; fin facultative ; fin avant début refusée | Auto: TaskLifecycleTest#deadlineIsOptional (la validation du formulaire reste Manuel) |
| A-13 | E13 | Renommer, recolorer, réordonner, ajouter une catégorie ; lire les onglets | Changements gardés ; texte foncé lisible sur pastel | Manuel |
| A-14 | E14 | Supprimer une catégorie non vide | L'app demande la catégorie cible, déplace les tâches puis supprime ; annuler ne supprime rien ; la dernière est protégée | Auto: TaskLifecycleTest#categoryDeletion_movesTasksThenDeletes (dialogue : Manuel) |
| A-15 | E15 | Ouvrir la vue Liste | Ordre : Rapide, Important et urgent, Urgent, Important, Autre, Terminées | Auto: PriorityTest#listOrder_isImportantUrgentUrgentImportantOtherQuick (rendu : Manuel) |
| A-16 | E16 | Ouvrir la vue Tableau | Bande Rapide au-dessus, grille 2x2 dessous, section Terminées | Auto: CompletedSectionUiTest#matrixShowsTerminees_withCompletedTask |
| A-17 | E17 | Toucher un jour du calendrier | Les tâches du jour s'affichent en entier sous le calendrier | Manuel |
| A-18 | E18 | Utiliser sous-tâches, calendrier, liste de courses | Tout fonctionne comme avant | Manuel |
| A-19 | E19 | Terminer des tâches à l'heure, en retard de 1 à 3 jours, de plus de 3 jours | Les trois compteurs de l'écran Statistiques sont corrects | Auto: TaskLifecycleTest#completedYesterday_hiddenFromViews_butCountedInStats |
| A-20 | E20 | Ouvrir Statistiques | Répartition par catégorie, par priorité et tableau croisé | Manuel |
| A-21 | E21 | Regarder le widget | En retard d'abord, puis du jour, triés par priorité | Auto: WidgetTaskOrderTest (rendu du widget : Manuel) |
| A-22 | E22 | Faire défiler le widget, cocher une case, toucher un titre | Pastille de priorité ; case coche la tâche ; titre ouvre l'app | Manuel |
| A-23 | E23 | Dans Retrofutur, toucher « todo » | ToDoToday s'ouvre | Manuel |
| A-24 | E24 | Créer des tâches récurrentes, cocher, sauter, arrêter la série | Prochaine occurrence correcte ; historique gardé | Auto: RecurrenceEngineTest, RecurrenceRuleJsonTest#roundTrip_preservesEveryField, TaskRepositoryRecurrenceTest |
| A-25 | E25 | Réglages : exporter puis importer le fichier | Catégories et tâches (terminées comprises) retrouvées ; import remplace tout ; fichier invalide refusé | Auto: BackupRoundTripTest#exportThenImport_preservesCountsAndData, BackupRoundTripTest#import_invalidFileLeavesDataUntouched, BackupDtoTest |
| A-26 | E26 | Installer par-dessus l'ancienne version (`adb install -r`) | Les données sont conservées, base en version 3 | Manuel |
| A-27 | E27 | Parcourir l'app en clair et en sombre | Pastel kawaii, coins arrondis, contraste lisible | Manuel |
| A-28 | E1, E21 | Contrat ContentProvider (échéances à venir) | Retard + 7 jours, triés par échéance | Auto: TaskQueriesTest |
| A-29 | E28, E29 | Tâche « Cadeau pour papa » : idée (Important), commander (Rapide, dans 2 jours), emballer (sans priorité) ; cocher les étapes une à une | Priorité affichée : Important, puis Urgent (échéance proche), puis celle de la tâche ; décocher ramène à l'étape | Auto: SubtaskDeadlineTest#giftForDad_priorityFollowsTheSteps, SubtaskScheduleTest |
| A-30 | E29 | Échéance d'étape proche, échéance de tâche lointaine (et l'inverse) ; étape en retard | La tâche monte selon l'échéance la plus proche | Auto: SubtaskScheduleTest#closeStepDeadline_escalatesEvenIfTaskDeadlineIsFar, #closeTaskDeadline_escalatesEvenIfStepDeadlineIsLater, #overdueStep_isEscalated |
| A-31 | E30 | Glisser une tâche dont l'étape en cours a une priorité | La priorité de l'étape change et reste après l'escalade | Auto: SubtaskDeadlineTest#manualPriorityChange_onTheCurrentStep_survivesEscalation, SubtaskScheduleTest#manualPriority_* |
| A-32 | E31 | Cocher une tâche récurrente qui a des étapes datées | Étapes décochées, échéances décalées de la même durée | Auto: SubtaskDeadlineTest#recurringTask_nextOccurrenceShiftsStepDeadlines, SubtaskScheduleTest#nextOccurrence_unticksStepsAndShiftsTheirDeadlines |
| A-33 | E28, E32 | Dans l'éditeur, donner une date et une priorité à une étape ; regarder la carte ; cocher l'étape depuis la carte | Puce date et menu de priorité ; avertissement si l'étape finit après la tâche ; « ➡️ étape · priorité · Nj » sur la carte ; la tâche change de section aussitôt | Manuel |
| A-34 | E33 | Tâche avec étapes datées ; ouvrir le calendrier | Étapes non cochées présentes à leur date (cercle), tâche à la sienne (point plein) ; étapes cochées et tâches terminées absentes | Auto: CalendarEntriesTest |
| A-35 | E34 | Étape en retard dans une tâche lointaine ; regarder le widget | Tâche en tête de liste ; ligne « ➡️ étape · date · fin … » | Auto: WidgetTaskOrderTest#overdueStep_putsTheTaskFirst, #dueLabel_showsTheCurrentStepAndItsDeadline |
| A-36 | E33, E34 | Toucher un jour avec une étape, la cocher ; regarder le widget sur l'écran d'accueil | L'étape disparaît du jour, la tâche passe à l'étape suivante ; le widget affiche la nouvelle étape | Manuel |
