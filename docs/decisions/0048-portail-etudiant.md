# 0048 – Portail étudiant

- **Date** : 29/12/2026
- **Modules** : M10 Portail étudiant (nouveau), M1 Sécurité, M7 Réclamations, web, mobile
- **Statut** : acceptée (choix validés le 29/12/2026)

## Contexte

Les étudiants n'avaient aucun accès : leurs résultats passaient par l'affichage et le guichet, et le gestionnaire saisissait les réclamations. La fiche importée ne porte ni e-mail ni téléphone.

## Décision

1. **Comptes.** Un étudiant se connecte avec le code de son école, son matricule et un secret, sans e-mail.
   - Le premier secret est un **code d'activation** remis par l'école : 8 caractères sans ambiguïté de lecture (`ABCD-EFGH`), à usage unique, valable 30 jours. Seule son empreinte est conservée.
   - Avec ce code, l'étudiant choisit son mot de passe. La politique est celle du personnel, le matricule tenant lieu d'e-mail.
   - Un nouveau code remplace le précédent. Une fois employé, il remplace aussi le mot de passe et ferme les autres sessions : c'est le « mot de passe oublié ».
   - Cinq échecs verrouillent le compte 15 minutes ; un nouveau code lève le verrouillage. Les refus sont neutres (`IDENTIFIANTS_INVALIDES`, `CODE_ACCES_INVALIDE`).
2. **Codes.** La nouvelle permission `ETUDIANT_ACCES_GERER` est donnée au gestionnaire académique (`V36`) et contrôlée sur le niveau (A8).
   - `GET /acces-etudiants?anneeId&niveauId` : état d'accès de chaque inscrit (sans accès, code en attente, code expiré, actif).
   - `POST /acces-etudiants/codes` : feuille PDF imprimable des codes d'un niveau. Par défaut, seuls les étudiants sans accès ou au code expiré reçoivent un code ; avec `tous`, chacun en reçoit un nouveau.
   - `POST /etudiants/{id}/code-acces` : le code d'un seul étudiant, donné une fois.
   - Journal : `CODES_ACCES_ETUDIANTS_EMIS`, `CODE_ACCES_ETUDIANT_EMIS`, `COMPTE_ETUDIANT_ACTIVE`, `CONNEXION_ETUDIANT_ECHOUEE`.
3. **Sessions.** Les routes publiques `/auth/etudiant/{activation,connexion,renouvellement,deconnexion}` rendent un jeton d'accès JWT et un jeton de renouvellement opaque dans le corps, sans cookie, pour le web comme pour le mobile. Les durées sont celles du personnel : 15 min, 30 min d'inactivité, 12 h au plus.
4. **Cloisonnement.** Un jeton étudiant porte `typ = ETUDIANT`, un sujet `etudiant:<compte>` (jamais un identifiant d'utilisateur) et sa session.
   - Le filtre de session de M1 ne l'accepte que sur `/api/v1/etudiant/**`, avec la seule autorité `ETUDIANT`.
   - Les jetons du personnel y sont refusés (403).
   - Les sessions étudiantes ont leur table (`session_etudiant`) et sont vérifiées à chaque requête.
5. **Contenu** (lot 2) :
   - l'historique des années ;
   - le relevé PDF ;
   - les dettes à reprendre ;
   - le résultat de l'année en cours, **seulement après la publication**.
6. **Réclamations** (lot 2). L'étudiant en dépose une pendant le délai qui suit la publication. Elle entre dans le même circuit qu'au guichet, marquée « déposée par l'étudiant », et le gestionnaire est prévenu par la cloche. L'étudiant suit son statut et son issue.
7. **Clients** : un espace étudiant sur le web et dans l'application mobile.

## Conséquences

- Les codes en clair n'existent que dans la feuille PDF ou dans la réponse d'émission : une feuille perdue se remplace par une nouvelle émission.
- Un étudiant qui change d'école a un compte par école, rattaché à sa fiche (`etudiant_id`).
