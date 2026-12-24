# 0037 – Contexte d'un lien de réinitialisation

- **Date** : 24/12/2026
- **Modules** : M1 Sécurité (CU18, « Mot de passe oublié »)
- **Statut** : acceptée (choix validé le 24/12/2026)

## Contexte

La maquette mobile « Mot de passe oublié » ouvre l'écran « Nouveau mot de passe » depuis le lien de l'e-mail. L'écran affiche l'adresse du compte (« Pour aline.abena@… ») et, si le lien a expiré ou a déjà servi, l'écran « Ce lien a expiré » avant toute saisie. `POST /auth/reinitialisation` ne permet de le savoir qu'en envoyant un mot de passe.

Le lien de l'e-mail reste un lien web (`DELIBERA_URL_CLIENT` + `/app/reinitialisation?jeton=…`). Sur téléphone, cette page web propose d'ouvrir l'application (`delibera://reinitialisation?jeton=…`) : l'API ne change pas le lien, et le formulaire web reste disponible.

## Décision

1. Nouvelle route publique `POST /api/v1/auth/reinitialisation/contexte`, corps `{ jeton }`. Le jeton passe dans le corps, pas dans l'adresse, pour ne pas apparaître dans les journaux d'accès.
2. Réponse 200 `{ email }` si le lien est valable. Sinon les erreurs de `POST /auth/reinitialisation` :
   - `LIEN_INVALIDE` (401) : lien inconnu, expiré (30 min), déjà utilisé, remplacé, ou compte non activé ;
   - `COMPTE_DESACTIVE` ;
   - `ECOLE_SUSPENDUE`.
3. Lecture seule : le lien n'est ni consommé ni révoqué, et rien n'est journalisé.

## Conséquences

- Seul le détenteur du lien, donc de la boîte aux lettres, apprend l'adresse : la route ne révèle pas l'existence d'un compte à un tiers.
- Le site web peut s'en servir de la même façon sur sa page `/reinitialisation`.
