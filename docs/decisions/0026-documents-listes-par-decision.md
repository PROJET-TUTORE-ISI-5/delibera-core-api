# 0026 – Documents : listes par décision

- **Date** : 21/12/2026
- **Modules** : M8 Documents (lot 2)
- **Statut** : acceptée (point 1, décision 0025) ; proposée (points 2 à 6, choix d'implémentation à valider)
- **Complète** : décision 0025 (rendu, liste des admis)

## Contexte

BF13 demande les listes par décision « dès la clôture ». Le SPEC de M8 en décrit le contenu (section « Modèles des documents ») et propose une liste des admis qui réunit `ADMIS` et `ADMIS_APRES_RATTRAPAGE`. La décision 0025 exclut de ces listes la mention « Décision du jury ».

## Décision

1. **Liste des admis** : `ADMIS` et `ADMIS_APRES_RATTRAPAGE`, avec l'observation « Après rattrapage » pour les seconds ; jamais « Décision du jury » (décision 0025).

Choix d'implémentation **[Proposition]** :

2. **Quatre listes** : admis, admis sous condition, ajournés, bloqués pour dette. Un dossier encore `A_DELIBERER` ne figure sur aucune ; il ne peut d'ailleurs pas exister après la clôture.
3. **Après la clôture seulement** (`LISTES_INDISPONIBLES` avant, et pendant une réouverture) ; permission `PV_GENERER`. Les listes ne sont pas stockées : elles se génèrent à chaque demande à partir des données du PV, et chaque génération est journalisée (`LISTES_GENEREES`).
4. **Route unique** : `GET /api/v1/deliberations/{id}/listes?etat=&format=pdf|xlsx`. Sans `etat`, toutes les listes : une section par liste dans le PDF, une feuille par liste dans le classeur.
5. **Contenu** : n°, matricule, nom et prénom, crédits validés de l'année, observation, dans l'ordre alphabétique des données du PV. Pour un admis sous condition, l'observation donne les UE exigées par le jury : c'est la condition à remplir, pas le motif de la décision.
6. **Référence au PV** : « Liste arrêtée à la clôture du … (PV n° …, version n) », avec la dernière version signée dont l'empreinte correspond encore aux données ; à défaut, « (PV non signé) ».

## Conséquences

- Pas de migration.
- Modèle `modeles-documents/listes.html`, remplaçable par école comme celui du PV.
- XLSX (fastexcel) : titre et source en lignes 1 et 2, en-têtes en ligne 4 et figés, crédits enregistrés comme nombres.
