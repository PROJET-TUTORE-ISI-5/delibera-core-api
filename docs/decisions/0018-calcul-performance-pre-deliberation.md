# 0018 – Calcul : performances de la pré-délibération

- **Date** : 20/12/2026
- **Modules** : M6 Calcul, M7 Délibération
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M6, section 9 (objectif de 30 s pour 500 étudiants, mesuré à 32 s)

## Contexte

Le lot 5 de M6 mesure les performances (BNF06) sur PostgreSQL (Testcontainers) : 500 étudiants fictifs d'ING1, 10 UE de 3 EC, notes tirées au hasard avec une graine fixe. La mesure couvre la part de M6 dans la pré-délibération : calcul, proposition, options et UE prioritaires des dossiers à délibérer, enregistrement. Le chargement groupé (A1) relève de M7.

Mesures (poste de développement, Docker Desktop sous Windows) :

| Étape | Mesure | Objectif |
| --- | --- | --- |
| Calcul seul (A3 à A7) des 500 étudiants | 0,75 s | |
| Pré-délibération, un enregistrement par étudiant | 62 s | 30 s |
| Pré-délibération, enregistrement par lots de 50 | 32 s | 30 s |
| Recalcul et enregistrement après un relèvement | 0,5 s | 5 s |

Avec un enregistrement par étudiant, chaque recherche de la version en vigueur vidait le contexte de persistance. Par lots de 50, il reste environ 3 s par lot, soit environ 1 ms par ligne insérée.

## Décision

1. **Enregistrement par lots.** `SituationService.enregistrerTout(deliberationId, lot)` lit en une requête les versions en vigueur du lot, puis enregistre toutes ses situations. M7 l'appelle par lots de 50 (A1). `enregistrer` reste pour un recalcul.
2. **32 s acceptées.** Le test de performance échoue au-delà de 40 s (32 s mesurées, marge pour la CI). L'objectif de 30 s reste celui du `SPEC.md`.

## Conséquences

- `PerformanceCalculIntegrationTest` tourne avec `./mvnw verify`.
- Piste à vérifier avec M7, qui mesurera la pré-délibération complète : le débit d'environ 1 ms par ligne suggère que les insertions ne sont pas regroupées en lots JDBC malgré `hibernate.jdbc.batch_size: 50` (statistiques Hibernate, option `reWriteBatchedInserts` du pilote PostgreSQL). *Diagnostiqué le 21/12/2026 (décision 0029)* : le regroupement fonctionnait ; le coût venait des allers-retours. Lots de 500 et INSERT réécrits : 14,5 s.

## Alternatives écartées

- **Optimiser l'insertion dans ce lot** : demande d'abord un diagnostic du regroupement JDBC ; la mesure a été jugée acceptable.
- **Un seuil de test à 30 s** : le test échouerait sur le poste de développement.
