# 0050 – Recherche globale dans l'école

- **Date** : 30/12/2026
- **Modules** : nouveau module « recherche », M5 Import, M7 Délibération, M1 Sécurité, web
- **Statut** : acceptée (choix validés le 30/12/2026)

## Contexte

Pour retrouver un étudiant, une délibération, un compte ou une réclamation, il fallait ouvrir le bon écran, puis filtrer sa liste. Le client web reçoit une recherche globale (Ctrl+K), limitée à l'école active et aux permissions de l'utilisateur. Le mobile n'en a pas.

## Décision

1. **Route.** `GET /api/v1/recherche?q=` rend quatre rubriques, au plus 5 résultats chacune.
   - Moins de 2 caractères : résultats vides. Plus de 100 : 400.
   - Un compte de la plateforme (sans école) est refusé (403).
   - Rien n'est journalisé, comme toute lecture de liste.
2. **Chaque rubrique suit la liste dont elle vient.** Le module n'ajoute aucune règle d'accès. Une rubrique sans permission est vide.
   - **Étudiants** (`DOSSIER_CONSULTER`) : recherche de `GET /etudiants`, sur le matricule, le nom et le prénom. Chaque étudiant porte son **dossier le plus récent** parmi les délibérations que l'utilisateur voit (situation en vigueur). Sans dossier visible, le lien est nul.
   - **Délibérations** : celles de `GET /deliberations` (périmètre et jurys), sur l'année, le niveau et le cycle, les plus récentes d'abord.
   - **Comptes** (`UTILISATEUR_GERER`) : recherche de `GET /utilisateurs`, sur le nom, le prénom et l'e-mail.
   - **Réclamations** : dans les délibérations où l'utilisateur peut les lister (`RECLAMATION_TRAITER`, ou `REOUVERTURE_AUTORISER` pour le président du jury), sur le numéro, le matricule et le nom.
3. Les comparaisons des délibérations et des réclamations ignorent les accents et la casse.
4. **Pages du menu** : le client les filtre lui-même, selon les permissions de son menu.

## Conséquences

- Nouveau module `com.delibera.recherche`, sans table : il appelle les services des autres modules (`EtudiantService`, `DeliberationService`, `ReclamationService.rechercher`, `UtilisateurService`, `SituationService.situationsDesEtudiants`).
- Les réclamations sont filtrées en mémoire, délibération par délibération. Une école a assez peu de réclamations pour que ce coût reste faible.
