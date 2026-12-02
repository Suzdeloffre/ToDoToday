# Tests de ToDoToday

## Lancer
```
scripts/tests.sh            # tests automatiques + liste des scénarios manuels
scripts/tests.sh --build    # idem + assembleDebug
```
Ne jamais lancer `connectedAndroidTest` / `connectedCheck` (désinstalle l'app et efface ses données).

## Les 3 niveaux
1. **Unitaire** (`app/src/test/.../util, data/model, data/recurrence, data/backup, provider`) : logique pure, JVM.
2. **Fonctionnel** (`app/src/test/.../functional`, `ui`) : Robolectric (SDK 34), Room en mémoire avec le vrai
   `TaskRepository`, `BackupManager`, écrans Compose. Sans appareil.
3. **Acceptation** : `ACCEPTATION.md`, un scénario `A-xx` par exigence `E-xx`. Les scénarios Auto pointent vers
   un test qui porte l'identifiant en commentaire ; les scénarios Manuel sont à vérifier sur le téléphone.

## Règle
Après chaque nouvelle demande : mettre à jour `ACCEPTATION.md` et les tests dans le même commit que le code.
Tout bug corrigé reçoit un test de non-régression. Un test rouge n'est jamais supprimé ni affaibli.

## Non testable en JVM
Tri du widget (privé dans `TaskWidgetService`), notification, lien Retrofutur, glisser-déposer sur appareil.
