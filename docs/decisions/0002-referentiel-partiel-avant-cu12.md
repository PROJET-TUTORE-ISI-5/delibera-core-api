# 0002 – Cycles et niveaux du référentiel avant la gestion des utilisateurs

- **Date** : 04/12/2026
- **Modules** : M1 Sécurité et accès (CU12), M3 Référentiel et maquettes (CU01)
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M1, section « Dépendances » (M3 n'y figurait pas) ; ordre de livraison de M3

## Contexte

Une affectation de rôle (CU12) vise un périmètre `ECOLE`, `CYCLE` ou `NIVEAU`. Pour les deux derniers, M1 doit :

- vérifier que le cycle ou le niveau existe et appartient à l'école de l'administrateur ;
- afficher son libellé (« Ing 3 · Cycle Ingénieur ») dans les maquettes « Nouvel utilisateur », « Vos accès », la fiche d'un compte et « Mon compte » ;
- laisser le client proposer la liste des cycles et des niveaux dans le formulaire.

Ces données appartiennent à M3, qui n'est pas encore développé et dont le périmètre est large (années, filières, spécialités, classes, UE, EC, maquettes, évaluations). Le `SPEC.md` de M1 ne citait pas M3 parmi ses dépendances.

## Décision

1. **M3 est livré en deux temps.** Une branche `feature/referentiel-cycles-niveaux` livre, avant la gestion des utilisateurs :
   - les tables `cycle` et `niveau` (avec le niveau suivant), entités héritant de `EntiteEcole` ;
   - la gestion de CU01 limitée aux cycles et aux niveaux : `GET/POST/PUT /api/v1/cycles` et `/api/v1/niveaux` (lecture : authentifié ; écriture : `REFERENTIEL_GERER`) ;
   - `ReferentielService.cycle(Long)` et `ReferentielService.niveau(Long)`, qui renvoient des `record` (`CycleResume`, `NiveauResume`).

   Le reste de M3 suit, au plus tard avec l'itération 2.
2. **M1 dépend de M3**, uniquement par ces deux méthodes.
3. **`affectation_role.perimetre_id` n'a pas de clé étrangère** : la colonne vise tantôt un cycle, tantôt un niveau. Le service de M1 vérifie le périmètre par M3. Comme `Cycle` et `Niveau` héritent de `EntiteEcole`, le filtre d'isolation garantit qu'un cycle ou un niveau d'une autre école est introuvable.
4. **M3 ne dépend pas de M1** : les méthodes ne reçoivent pas de `TypePerimetre` et ne renvoient pas d'entité.

Ordre de livraison qui en découle : école (M2, modèle) → audit (M9, journalisation) → notifications (M10) → modèle de sécurité → connexion → contrôle d'accès (A8) → **cycles et niveaux (M3)** → gestion des utilisateurs (CU12) → réinitialisation → double authentification → rôles → « Mon compte ». Les cycles et niveaux viennent après A8, car leurs routes d'écriture exigent `REFERENTIEL_GERER`.

## Conséquences

- Tous les types de périmètre sont disponibles dès la livraison de CU12 : pas de retour sur CU12, A8 ou les écrans.
- Le cahier de conception (dépendances entre composants, §5.2) gagne une flèche M1 → M3 (`IReferentiel`).
- Une suppression de cycle ou de niveau devra tenir compte des affectations qui le visent (pas de clé étrangère pour l'empêcher) : à traiter avec la gestion complète de M3.

## Alternatives écartées

- **Périmètre `ECOLE` seul dans un premier temps** : plus rapide, mais CU12, A8 et les écrans auraient dû être repris à l'arrivée de M3.
- **M3 complet avant la gestion des utilisateurs** : cohérent, mais retarde M1 de plusieurs branches pour des données (maquettes, UE, EC) dont M1 n'a pas besoin.
- **Clé étrangère par type** (`cycle_id` et `niveau_id` séparés) : évite le contrôle applicatif, mais s'écarte du modèle du cahier (`typePerimetre`, `perimetreId`).
