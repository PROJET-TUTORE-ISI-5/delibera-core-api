# 0045 – Administrateurs d'une école depuis la console

- **Date** : 29/12/2026
- **Modules** : M1 Sécurité, M2 Écoles, M10 Audit, web, mobile
- **Statut** : acceptée
- **Modifie** : CU15 (création d'une école), décision 0044 (invitation)

## Contexte

À la création d'une école, la plateforme saisit l'adresse de son premier administrateur, qui reçoit un lien d'activation de 72 h. Si l'adresse est fausse ou si le lien n'est jamais ouvert, l'école reste sans administrateur. On ne peut pas non plus la recréer, car le code et l'adresse sont déjà pris. Seule l'école peut renvoyer un lien, et elle n'a personne pour le faire.

## Décision

Validé par l'utilisateur le 29/12/2026.

1. **Liste des administrateurs** : la fiche de l'école dans la console donne `administrateurs`. Ce sont les comptes rattachés à l'école, même sur invitation, qui ont aujourd'hui le rôle prédéfini `ADMIN_ECOLE` dans cette école, du plus ancien au plus récent. Chacun porte son statut et `enAttente`. Le champ `administrateur` reste en place : c'est le premier de la liste.
2. **Inviter un administrateur**, à tout moment, même après l'activation du premier (`POST /api/v1/ecoles/{id}/administrateurs`). Le compte reçoit le rôle sur toute l'école, dès aujourd'hui et sans fin.
   - Adresse libre : un compte de l'école est créé, avec un lien d'activation de 72 h.
   - Adresse d'un compte d'une autre école : ce compte est invité comme le prévoit la décision 0044 (7 jours). Son identité ne change pas.
   - Refus : l'adresse de l'administrateur de la plateforme (`EMAIL_DEJA_UTILISE`) et un compte déjà rattaché à l'école (`COMPTE_DEJA_DANS_L_ECOLE`). Dans ce dernier cas, l'école lui attribue elle-même le rôle.
3. **Remplacer un administrateur en attente** (`PUT /api/v1/ecoles/{id}/administrateurs/{utilisateurId}`). C'est possible seulement s'il n'a pas encore rejoint l'école : compte de l'école jamais activé, ou invitation non acceptée. Sinon, `ADMINISTRATEUR_DEJA_ACTIF` : c'est l'école qui gère ses comptes, et la console peut seulement inviter un administrateur de plus.
   - Adresse libre ou inchangée : le compte en attente prend la nouvelle identité et un nouveau lien. L'ancien lien ne vaut plus.
   - Adresse d'un autre compte : le compte en attente est supprimé. Il n'a ni mot de passe ni session, et l'adresse fausse redevient libre. Le nouveau compte est ensuite invité comme au point 2.
   - Administrateur invité : l'invitation est retirée, puis la nouvelle adresse reçoit le rôle comme au point 2.
   - Un compte en attente déjà rattaché à une autre école ne change pas d'adresse (`COMPTE_PARTAGE`).
4. **Renvoyer le lien** d'un administrateur en attente (`POST …/administrateurs/{utilisateurId}/lien`) : lien d'activation ou d'invitation. Les liens précédents ne valent plus.
5. **Création d'une école** : l'adresse d'un compte d'une autre école l'invite, au lieu de bloquer la création. Seule l'adresse de la plateforme est refusée.
6. **Audit** :
   - au journal de l'école : `COMPTE_CREE`, `COMPTE_MODIFIE`, `COMPTE_SUPPRIME`, `INVITATION_*`, `ROLE_AFFECTE`, `LIEN_ACTIVATION_RENVOYE` ;
   - dans l'historique de la fiche : `ECOLE_ADMINISTRATEUR_INVITE`, `ECOLE_ADMINISTRATEUR_REMPLACE`, `ECOLE_LIEN_ADMINISTRATEUR_RENVOYE`, avec le numéro du compte et son statut, sans l'adresse.

## Conséquences

- La console ne touche jamais un administrateur qui a rejoint l'école. Elle ne voit que son identité et son statut (BNF13).
- Permission `ECOLE_GERER` pour les trois routes.

## Lots

1. **API** : routes, fiche, audit.
2. **Web** : carte « Administrateurs de l'école » de la fiche : inviter, remplacer, renvoyer le lien.
3. **Mobile** : la même carte dans la fiche d'école de la console.
