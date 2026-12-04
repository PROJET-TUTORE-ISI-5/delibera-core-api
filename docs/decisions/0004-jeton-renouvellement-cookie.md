# 0004 – Jeton de renouvellement en cookie HttpOnly, rotation et durée maximale de session

- **Date** : 04/12/2026
- **Module** : M1 Sécurité et accès (CU00, BNF05, BNF13)
- **Statut** : acceptée
- **Écart avec** : `SecuriteConfig` (CORS avec cookies) ; le cahier ne précise ni le transport du jeton de renouvellement, ni sa rotation, ni une durée maximale de session

## Contexte

La session repose sur deux jetons : un jeton d'accès JWT de 15 min, et un jeton de renouvellement qui en obtient de nouveaux tant que l'utilisateur est actif (30 min d'inactivité au plus). Restaient à fixer :

- le transport du jeton de renouvellement : corps de la réponse ou cookie ;
- sa rotation (marquée **[Proposition]** dans le `SPEC.md`) ;
- la durée de vie maximale d'une session (question ouverte n° 3).

Gardé par le client dans `localStorage`, un jeton de longue durée est volé par la moindre faille XSS. Gardé en mémoire seulement, il est perdu à chaque rechargement de page.

## Décision

1. **Cookie** `delibera_renouvellement` : `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/v1/auth`. Le jeton de renouvellement n'apparaît jamais dans le corps d'une réponse.
2. **Jeton d'accès en mémoire** dans le client ; après un rechargement, le client appelle `/auth/renouvellement`.
3. **Rotation avec détection de réemploi** : un nouveau jeton à chaque renouvellement ; l'empreinte du précédent est conservée (`SessionUtilisateur.empreinteJetonPrecedent`). Le précédent présenté plus de 10 s après le renouvellement révoque la session (`REEMPLOI_JETON_RENOUVELLEMENT`, 401 `SESSION_REVOQUEE`) ; dans les 10 s, 401 `RENOUVELLEMENT_CONCURRENT` sans révocation (deux onglets).
4. **Durée maximale d'une session : 12 h** (`delibera.securite.duree-max-session`), en plus des 30 min d'inactivité.
5. **Requêtes forgées** : seules `/auth/renouvellement` et `/auth/deconnexion` lisent le cookie ; elles vérifient l'en-tête `Origin` en plus de `SameSite=Strict`.
6. **CORS** : `allowCredentials` activé pour la liste explicite des origines autorisées.
7. **Codes d'erreur** : 401 `SESSION_EXPIREE`, `SESSION_REVOQUEE`, `RENOUVELLEMENT_CONCURRENT`.

Le détail est dans `src/main/java/com/delibera/securite/SPEC.md` (sections 5, 6, 8, 9, 11 et 12).

## Conséquences

- `SecuriteConfig` change : `allowCredentials(true)` dans la configuration CORS (accord donné avec cette décision, `AGENT.md` §12).
- Le client web (`delibera-ui`) garde le jeton d'accès en mémoire et envoie ses appels à `/api/v1/auth/**` avec `credentials: "include"` ; il gère `SESSION_EXPIREE` (fenêtre « Session expirée ») et réessaie une fois après `RENOUVELLEMENT_CONCURRENT`.
- En production, client et API doivent rester sous le même domaine (Nginx) pour que `SameSite=Strict` laisse passer le cookie.
- Une session ne dépasse jamais 12 h : une séance du jury plus longue demande une nouvelle connexion.
- La question ouverte n° 3 est tranchée ; sa mention dans la section 13 du `SPEC.md` sera barrée après la fusion des autres branches qui modifient cette section.

## Alternatives écartées

- **Jeton dans le corps de la réponse, gardé dans `localStorage`** : exposé à toute faille XSS pendant toute la durée de la session.
- **Jeton dans le corps, gardé en mémoire** : reconnexion à chaque rechargement de page.
- **Rotation simple** (ancien jeton refusé sans conséquence) : un vol reste invisible tant que le voleur renouvelle le premier.
- **Pas de durée maximale** : une session maintenue active pourrait durer indéfiniment, sans nouvelle vérification du mot de passe ni du code TOTP.
