# Étapes avec échéance et priorité (15 décembre 2026)

Demande : donner aux sous-tâches une échéance et une priorité propres, pour que la tâche
change de priorité au fil des étapes (exemple du cadeau d'anniversaire), jusqu'à sa fin.
Exigences E28 à E32 du cahier des charges, scénarios A-29 à A-33.

## Ce qui a changé
- `data/model/Subtask.kt` : champs facultatifs `deadline` et `priority`, absents du JSON quand ils sont vides.
  Les anciennes données se lisent sans changement : pas de migration, la base reste en version 3.
- `data/model/SubtaskSchedule.kt` (nouveau) : étape en cours, priorité de base, échéance qui compte,
  priorité affichée, changement manuel, remise à zéro pour une récurrence. La table d'escalade est déplacée dans `Escalation`.
- `TaskRepository` : l'escalade passe par `SubtaskSchedule` ; `changePriority` ; l'occurrence suivante d'une récurrence décale les échéances des étapes.
- `TaskViewModel` : cocher une étape relance l'escalade et rafraîchit le widget.
- `SubtaskItem` / `TaskBottomSheet` : puce d'échéance (sélecteur de date) et menu de priorité par étape, avec un avertissement.
- `TaskItem` : ligne « ➡️ étape en cours · priorité · temps restant », date et pastille de chaque étape.

## Vérifications
- `scripts/tests.sh` : 70 tests réussis sur 70 (dont 13 nouveaux), `assembleDebug` réussi.
- Pas encore vérifié sur le téléphone : A-33 (éditeur et carte).

## Complément : calendrier et widget (E33, E34)
- `ui/home/CalendarEntries.kt` (nouveau) : entrées du calendrier, tâches et étapes, par date.
- `TaskCalendarView` : point plein pour une tâche, cercle pour une étape ; le jour choisi liste les étapes, qu'on peut cocher (la toucher ouvre la tâche).
- `WidgetTaskOrder` / `TaskWidgetService` : tri sur l'échéance qui compte ; ligne « ➡️ étape · date · fin … » ; la ligne peut faire deux lignes (`widget_task_item.xml`).
- Tests : `CalendarEntriesTest`, `WidgetTaskOrderTest` (2 nouveaux tests). `scripts/tests.sh --build` : 74 tests réussis sur 74, build réussi.
- Pas encore vérifié sur le téléphone : A-33 et A-36.

## Installation sur le téléphone
- Signature identique vérifiée (`apksigner`, SHA-256 438d57…831d), base sauvegardée avant
  (`../sauvegardes/todotoday-2026-12-15/`), installation avec `adb install -r` : réussie, base conservée,
  l'application démarre sans plantage. Scénarios A-33 et A-36 à vérifier à la main.

## Limites et pistes
- Retrofutur lit toujours la priorité affichée de la tâche, qui tient déjà compte des étapes.
- Déjà présent avant ce travail : le sélecteur de date de la tâche convertit avec le fuseau local
  (`DateUtils.fromMillis`), ce qui peut décaler d'un jour à l'ouest de UTC. Ce n'est pas le cas en France ; le sélecteur des étapes convertit en UTC.
