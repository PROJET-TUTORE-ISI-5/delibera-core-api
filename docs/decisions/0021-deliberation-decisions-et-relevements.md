# 0021 – Délibération : décisions du jury et relèvements

- **Date** : 21/12/2026
- **Modules** : M7 Délibération, M6 Calcul
- **Statut** : acceptée (points 1 à 3) ; proposée (points 4 à 9, choix d'implémentation à valider)
- **Écart avec** : `SPEC.md` de M7 (CU06, question 6) ; `SPEC.md` de M6 (`getResultatRetenu`)

## Contexte

Le lot 3 de M7 permet au jury de statuer sur les dossiers et de relever des notes (CU05, CU06). Avant ce lot, l'équipe a tranché trois questions (20/12/2026) ; l'implémentation en ajoute d'autres que le `SPEC.md` ne règle pas.

## Décision

Tranché par l'équipe :

1. **Retrait d'un membre** (question 6) : une personne qui a statué ou relevé une note reste dans le jury ; la retirer est refusé (`JURY_INVALIDE`).
2. **Toute proposition peut changer** : le jury décide `ADMIS`, `AJOURNE` ou `SOUS_CONDITION` sur n'importe quel dossier, ou confirme la proposition ; motif obligatoire (`MOTIF_OBLIGATOIRE`), journal `DECISION_JURY` (T08).
3. **Relèvement** : toute note d'un EC non validé de la version en vigueur, vers une note plus haute et au plus 20, deux décimales au plus, motif obligatoire (`RELEVEMENT_INVALIDE` sinon). La situation est recalculée dans une nouvelle version ; la note d'origine et l'ancienne version ne changent pas.

Choix d'implémentation **[Proposition]** :

4. **Un relèvement n'est pas une décision** : il ne crée pas de `DecisionJury`. Le jury statue ensuite sur la proposition de la nouvelle version, ou la laisse valoir décision (décision 0019). Le `SPEC.md` (CU06) crée la décision et le relèvement ensemble.
5. **Recalcul** : avec la règle de la proposition relevée (règle figée) et toutes les notes relevées de l'étudiant dans la délibération (la plus récente par EC).
6. **Une décision par proposition** : une seconde décision sur la même proposition remplace la première (auteur, état, motif, date), journalisée elle aussi.
7. **Concurrence** : le client renvoie le `verrou` de la situation lue. Une situation qui n'est plus en vigueur, ou dont le verrou a changé, donne 409 `MODIFICATION_CONCURRENTE`. Chaque décision et chaque relèvement verrouillent la situation (`PESSIMISTIC_FORCE_INCREMENT`) : deux décisions simultanées sur le même dossier se suivent, la seconde reçoit 409.
8. **Séance** : le jury statue et relève seulement en séance ou après réouverture (`TRANSITION_INTERDITE` sinon). Seul un membre du jury statue : un rôle qui donne `DOSSIER_STATUER` sans désignation reçoit 403.
9. **Résultat retenu calculé par M7** : la décision du jury si elle existe, sinon la proposition (`etatRetenu` de la vue). M6 ne connaît pas `DecisionJury` (M7 dépend de M6, pas l'inverse) : `SituationAcademique.getResultatRetenu()` du `SPEC.md` de M6 n'existe pas.
10. **Confirmation en lot** (`POST /api/v1/deliberations/{id}/decisions`) : chaque proposition doit être en vigueur, non `A_DELIBERER` et sans décision ; tout ou rien, avec la liste des propositions refusées (`DECISION_INVALIDE`).

## Conséquences

- La migration V23 crée `decision_jury` (une par proposition), `decision_jury_ue` (UE exigées) et `relevement_note`, et ajoute `uk_membre_jury_id_ecole` pour les clés étrangères composées.
- Routes : `GET /api/v1/situations/{id}` (dossier complet d'une version), `POST /api/v1/propositions/{id}/decision`, `POST /api/v1/deliberations/{id}/decisions`, `POST /api/v1/resultats-ec/{id}/relevement`.
- La liste des situations donne `etatDecide`, `etatRetenu` et `verrou`.

## Alternatives écartées

- **Créer une décision à chaque relèvement** : la décision porterait sur l'ancienne proposition, alors que la nouvelle version a sa propre proposition.
- **Verrou optimiste seul** (`OPTIMISTIC_FORCE_INCREMENT`) : l'incrément n'a lieu qu'à la validation de la transaction ; le verrou pessimiste rend le conflit immédiat.
- **Relever seulement les options de A6** : le jury doit pouvoir relever plusieurs EC un par un quand aucun ne suffit seul (`SPEC.md` de M6, A6).
