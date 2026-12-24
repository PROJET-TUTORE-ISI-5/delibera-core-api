# 0036 – Filtre des comptes par état

- **Date** : 24/12/2026
- **Modules** : M1 Sécurité (CU12, « Gérer les utilisateurs »)
- **Statut** : acceptée (choix validé le 24/12/2026)

## Contexte

La maquette mobile de l'administrateur d'école filtre les comptes par état : Actifs, Verrouillés, En attente, Désactivés, avec le nombre de comptes de chaque état. `GET /api/v1/utilisateurs` ne filtrait que par texte (`recherche`). Filtrer côté client sur une page de 20 comptes donnerait des listes et des nombres faux.

## Décision

1. `GET /api/v1/utilisateurs` reçoit `statut` (`ACTIF`, `VERROUILLE`, `EN_ATTENTE_ACTIVATION`, `DESACTIVE`), facultatif. Une autre valeur est refusée (400).
2. L'état n'est pas stocké : la requête le déduit comme `StatutCompte`, dans cet ordre :
   - désactivé ;
   - en attente d'activation (sans mot de passe) ;
   - verrouillé (date de fin de verrouillage future) ;
   - sinon actif.

   Aucune migration.
3. Le filtre se combine avec `recherche` et la pagination. Le total de la page (`totalElements`) donne le nombre de comptes dans cet état : le client demande une page d'un compte par état pour afficher les nombres.
4. Sans `statut`, la requête est inchangée.

## Conséquences

- Le site web peut proposer les mêmes filtres que le mobile.
- Un compte dont le verrouillage expire change d'état sans écriture en base : il repasse dans les comptes actifs à la requête suivante.
