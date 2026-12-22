# 0030 – Jury : lecture par JURY_CONSTITUER, comptes désignables, compte inactif

- **Date** : 22/12/2026
- **Modules** : M7 Délibération (CU17), M2 Sécurité
- **Statut** : acceptée (choix validés le 22/12/2026)
- **Complète** : décision 0019 (droits sur la délibération)

## Contexte

Le front (fiche 0013 de delibera-frontoffice) compose le jury depuis l'écran « Composition des jurys » et la page jury d'une délibération. Trois manques de l'API :

- `GET /deliberations` et `GET /deliberations/{id}` exigent `DOSSIER_CONSULTER` : un administrateur d'école qui n'a que `JURY_CONSTITUER` voit une liste vide et ne peut pas ouvrir la délibération dont il compose le jury ;
- la liste des comptes à désigner vient de `GET /utilisateurs`, qui exige `UTILISATEUR_GERER` ;
- rien ne signale un membre désigné dont le compte a été désactivé depuis, alors que la maquette prévoit l'état « compte inactif » et l'action « Corriger ».

## Décision

1. **Lecture** : `GET /deliberations` garde les délibérations où l'utilisateur a `DOSSIER_CONSULTER` **ou** `JURY_CONSTITUER` sur le niveau (A8) ; `GET /deliberations/{id}` accepte l'une ou l'autre. Les situations, dossiers, cas critiques et la synthèse restent sous `DOSSIER_CONSULTER` : composer un jury ne donne accès à aucune donnée d'étudiant.
2. **Comptes désignables** : `GET /deliberations/{id}/comptes-designables`, sous `JURY_CONSTITUER` sur le niveau, renvoie les comptes **actifs** de l'école, par nom puis prénom : identifiant, nom complet, adresse. `UTILISATEUR_GERER` n'est pas nécessaire. Un refus est journalisé comme les autres contrôles A8.
3. **Compte inactif** : chaque membre du jury de `DeliberationVue` porte `compteActif` (faux si le compte a été désactivé, ou n'appartient plus à l'école).

## Conséquences

- Aucun changement de schéma ni de permission ; `ComptesJury` (M2) gagne `actifs()`.
- Le front lit la nouvelle route à la place de `GET /utilisateurs`, et affiche « N compte(s) inactif(s) » et « Corriger ».
- Test : `DeliberationIntegrationTest.leConstituteurDuJuryLitLaDeliberationEtLesComptesActifsMaisPasLesDossiers`.
