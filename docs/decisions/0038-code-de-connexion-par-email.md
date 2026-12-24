# 0038 – Code de connexion par e-mail

- **Date** : 24/12/2026
- **Modules** : M1 Sécurité (CU00, connexion ; « Mon compte »), M10 Notifications
- **Statut** : acceptée (choix validés le 24/12/2026)

## Contexte

Jusqu'ici, le second facteur dépendait de l'école :
- école « double authentification » activée : application d'authentification (TOTP) obligatoire ;
- sinon : mot de passe seul ;
- administrateur de la plateforme : toujours le mot de passe seul.

L'équipe veut un second facteur pour tous les comptes, sans imposer une application à ceux qui
n'en ont pas.

## Décision

1. Le second facteur dépend du **compte**, plus de l'école :
   - compte avec une application d'authentification : étape `CODE_TOTP` (inchangée) ;
   - compte sans application : nouvelle étape `CODE_EMAIL`, un code envoyé par e-mail.

   L'administrateur de la plateforme suit la même règle.
2. Le réglage « double authentification » de l'école garde un seul effet : il **oblige** à
   enregistrer une application. Un compte sans application d'une telle école passe
   `CODE_EMAIL`, puis `ENROLEMENT_TOTP`. Ordre des étapes : `CODE_TOTP` ou `CODE_EMAIL`,
   `CHANGEMENT_MOT_DE_PASSE`, `ENROLEMENT_TOTP`.
3. Code par e-mail :
   - 6 chiffres, valable **5 minutes**, à usage unique ;
   - envoyé par la file des courriels (`CODE_CONNEXION`) ;
   - seule son empreinte est stockée, sur le jeton d'étape (colonnes `empreinte_code` et
     `code_envoye_le`, migration V29), salée par l'empreinte du jeton ;
   - le code en clair ne reste dans la file que chiffré, puis il est effacé après l'envoi.
4. Vérification par `POST /auth/code` et `POST /auth/mobile/code`, comme le code TOTP : le jeton
   d'étape dit quel code est attendu. Un code faux compte dans les 5 échecs du verrouillage
   (`CODE_INVALIDE`, `tentativesRestantes`, puis `COMPTE_VERROUILLE`). Journal :
   « Code e-mail incorrect ».
5. Renvoi par `POST /auth/code/renvoi` et `POST /auth/mobile/code/renvoi` `{ jetonEtape }` :
   - un nouveau jeton d'étape et un nouveau code, qui remplacent les précédents ;
   - `RENVOI_TROP_TOT` (429, `secondesRestantes`) moins de 45 s après l'envoi précédent.
6. « Mon compte » : `POST /moi/application-authentification/activation` donne la clé et l'URI
   d'une application pour un compte qui n'en a pas (`APPLICATION_DEJA_ENREGISTREE` sinon). La
   confirmation reprend `POST /moi/application-authentification/confirmation`. Ensuite, son code
   remplace le code par e-mail.
7. L'activation du compte par son lien saute `CODE_EMAIL` : le lien vient de prouver l'accès à
   la boîte aux lettres.

## Conséquences

- Chaque connexion d'un compte sans application attend un e-mail : la file des courriels
  passe toutes les 10 s (PR #84).
- Les clients web et mobile ajoutent l'écran « Code reçu par e-mail », avec un renvoi après
  45 s, et l'activation de l'application dans « Mon compte ».
- Perte de l'application : la réinitialisation par l'administrateur efface le secret. Le compte
  repasse au code par e-mail, puis à l'enregistrement si l'école l'exige.
- Pas de désactivation de l'application par l'utilisateur lui-même : seule la réinitialisation
  par l'administrateur efface le secret.
