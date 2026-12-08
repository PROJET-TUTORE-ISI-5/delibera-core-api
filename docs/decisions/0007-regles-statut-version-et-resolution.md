# 0007 – Règles et paramètres : statut de version à trois valeurs, contrat aligné sur le front-office, A2 sans M6 ni M7

- **Date** : 08/12/2026
- **Modules** : M4 Règles et paramètres (CU02, CU13, A2)
- **Statut** : acceptée
- **Écart avec** : cahier de conception (tableau 5 : `active : boolean` sur `ReglePassage` et `actif` sur `ParametreDeliberation` ; §6.1.8 : signatures de `ResolutionService`)

## Contexte

1. Le cahier de conception donne aux règles et aux jeux de paramètres un booléen `active`. Il ne distingue donc pas une version en préparation d'une version remplacée, alors que l'écran de CU02 doit afficher les deux, et qu'une version remplacée reste consultable (T09).
2. Le front-office (PR « M4 » du dépôt `delibera-frontoffice`) a écrit, sur données fictives, le contrat qu'il attend : trois statuts, modification d'un brouillon, champs `modifiable`, `deliberations` et `niveauxAppliques`, codes d'erreur.
3. `ResolutionService` reçoit, dans le cahier, une `InscriptionAnnuelle` (M6) et une `Deliberation` (M7), qui n'existent pas encore.

## Décision

1. **Statut à trois valeurs** `StatutVersion` : `BROUILLON` → `ACTIVE` → `ARCHIVEE`, pour les règles comme pour les jeux de paramètres. Seul un brouillon a une date d'activation nulle (contrainte en base). Activer une version archive d'abord la version active de même portée.
2. **Le contrat du front-office est celui de l'API** : routes `PUT /regles-passage/{id}` (brouillon seulement) et `PUT /parametres-deliberation/{id}` (brouillon, ou jeu actif non figé), champs `modifiable`, `deliberations` (0 tant que M7 n'existe pas), `niveauxAppliques` (A2 appliqué à chaque niveau de l'école), et codes d'erreur. Les refus d'état (`REGLE_NON_MODIFIABLE`, `REGLE_NON_ACTIVABLE`, `PARAMETRES_NON_MODIFIABLES`, `PARAMETRES_NON_ACTIVABLES`, `BROUILLON_EXISTANT`) sont des 409, comme dans le SPEC du front-office.
3. **Signatures simplifiées de `ResolutionService`** : `parametresApplicables(anneeId, niveauId)` et `regleApplicable(niveauId, filiereId, specialiteId)`. M6 passera les identifiants de l'inscription. La recherche porte sur les règles **actives** de l'école ; quand M7 figera les règles d'une délibération (A1), une surcharge `regleApplicable(..., deliberationId)` cherchera parmi les règles figées.
4. **Un brouillon au plus par code de règle**, et par portée de jeu de paramètres et par année (index uniques partiels).

## Conséquences

- Tableau 5 du cahier de conception à mettre à jour (`statut : StatutVersion`, `dateActivation`).
- M4 dépend de M1 pour la vérification de périmètre (A8, `ControleAccesService`) : un gestionnaire limité à un cycle ou à un niveau ne gère que leurs règles.
- Tant que M7 n'existe pas, aucun jeu actif n'est « figé » : un jeu actif se modifie sur place (journalisé), et une règle active ne se modifie jamais (nouvelle version).
- Les données fictives du front-office renvoient 422 pour les refus d'état : à aligner sur 409 (sans effet, le front-office lit le `code`).

## Alternatives écartées

- **Booléen `active` + date d'activation** : un brouillon et une version archivée auraient le même `active = false` ; les requêtes et les index deviennent moins lisibles.
- **Attendre M6 et M7 pour `ResolutionService`** : bloque `/parametres-deliberation/applicable` et les tests de A2.
