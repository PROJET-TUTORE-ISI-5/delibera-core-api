# 0044 – Un compte, plusieurs écoles

- **Date** : 28/12/2026
- **Modules** : M1 Sécurité, M2 Écoles, M10 Audit, web, mobile
- **Statut** : acceptée
- **Modifie** : décision 0006 (e-mail unique), SPEC M1 section 5 (un compte = une école)

## Contexte

Un enseignant peut siéger au jury de deux écoles. Un compte appartient aujourd'hui à une seule école (`utilisateur.ecole_id`, non modifiable) et l'e-mail est unique sur la plateforme. La seule solution actuelle consiste à créer deux comptes avec deux e-mails, donc deux mots de passe et deux doubles authentifications.

## Décision

1. **Une personne, un compte** : un e-mail, un mot de passe, une double authentification et un verrouillage après échecs, communs à toutes ses écoles. L'e-mail reste unique sur la plateforme.
2. **Un rattachement par école** (`rattachement_ecole`), qui porte :
   - son état : `INVITE` ou `ACTIF` ;
   - son activation propre : désactiver le compte depuis une école ne touche que cette école.

   Les rôles et les jurys restent ceux de l'école. Une affectation ne vaut que dans l'école de son rôle.
3. **École active** : à un instant donné, une session travaille dans une seule école. Le jeton d'accès porte cette école (`ecole`), et tout le cloisonnement en dépend comme aujourd'hui. Le journal d'audit et les notifications sont ceux de l'école active.
4. **Connexion sur la dernière école utilisée** (`utilisateur.derniere_ecole_id`). Si elle n'est plus utilisable (rattachement retiré ou désactivé, école suspendue), la session s'ouvre sur la première école utilisable par ordre alphabétique. S'il n'y en a aucune, la connexion est refusée comme pour un compte désactivé.
5. **Changement d'école** (`POST /api/v1/moi/ecole-active`, route authentifiée) :
   - le serveur vérifie le rattachement actif et l'école active ;
   - il émet un nouveau jeton d'accès pour la même session, sans nouvelle double authentification ;
   - le changement est journalisé dans les deux écoles.
6. **Invitation** : l'administrateur de l'école B saisit un e-mail comme pour créer un compte. Si un compte existe déjà dans une autre école, il est invité au lieu d'être créé. La personne reçoit un e-mail avec un lien d'acceptation (7 jours).
   - Tant qu'elle n'a pas accepté, l'école B ne figure pas dans son sélecteur.
   - L'administrateur de B ne voit que son nom, son prénom, son e-mail et l'état « Invitation envoyée ». Il peut déjà lui préparer des affectations.
   - Elle peut refuser l'invitation. L'administrateur peut la renvoyer ou la retirer.
7. **Ce qui reste propre à chaque école** :
   - la désactivation (`desactiverDans`), qui ne ferme que les sessions ouvertes sur cette école ;
   - le retrait d'un rôle.

   Ce qui porte sur la personne :
   - la double authentification est exigée dès que l'une de ses écoles accessibles l'exige ;
   - l'identité (nom, prénom, e-mail) d'un compte rattaché à une autre école ne se modifie pas depuis l'écran des comptes (`COMPTE_PARTAGE`). Changer l'e-mail donnerait la main sur les autres écoles.
8. **Retrait** : l'administrateur de B retire le rattachement, ce qui révoque les sessions ouvertes sur B. Le compte et les autres écoles ne changent pas.
9. **L'école d'origine** (`utilisateur.ecole_id`) reste en base. Elle désigne l'école qui a créé le compte (administrateur initial, CU15) et ne limite plus l'accès. Un administrateur de la plateforme reste sans école et sans rattachement.

## Conséquences

- La migration crée un rattachement `ACTIF` par compte d'école existant, avec son activation actuelle. Rien ne change pour un compte qui n'a qu'une école.
- Les écrans d'école lisent leurs comptes par les rattachements.
- Le web et le mobile affichent un sélecteur d'école seulement si la personne a au moins deux écoles actives.

## Lots

1. **API, modèle** : `rattachement_ecole`, école active de la session, dernière école ; comptes d'une école lus par les rattachements ; comportement inchangé.
2. **API, connexion et changement d'école** : connexion sur la dernière école, liste des écoles dans `moi`, `POST /moi/ecole-active`, activation par école, audit.
3. **API, invitation** : création ou invitation, e-mail, acceptation et refus, renvoi, retrait.
4. **Web** : sélecteur dans la barre supérieure, page d'acceptation, écran des comptes (invitations).
5. **Mobile** : sélecteur dans le profil, acceptation par la page web relais.
