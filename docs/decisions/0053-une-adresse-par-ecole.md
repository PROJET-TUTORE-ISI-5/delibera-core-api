# 0053 – Une adresse par école : `<code>.delibera.space`

- **Date** : 01/01/2027
- **Modules** : M1 Sécurité, M2 Écoles, client web, application mobile, infrastructure
- **Statut** : acceptée (choix validés le 01/01/2027)
- **Complète** : la décision 0044 (un compte, plusieurs écoles)

## Contexte

La plateforme est servie par l'adresse IP de l'instance, sous des chemins (`/app`, `/api`). Le domaine `delibera.space` est acheté. On veut :
- l'API sur `api.delibera.space` ;
- l'espace web de chaque école sur sa propre adresse.

## Décision

1. **Adresses**
   - `api.delibera.space` sert l'API. Les routes gardent le préfixe `/api/v1`, donc aucun client ne change de chemin, seulement d'adresse.
   - `<code>.delibera.space` sert l'espace web d'une école. L'adresse est faite du **code** de l'école en minuscules : il est unique et ne change pas. Le sigle, lui, peut être modifié par l'administrateur de l'école.
   - `delibera.space` sert l'accueil, la connexion générale et la console de la plateforme. Après la connexion, l'utilisateur est envoyé vers l'adresse de son école, ou il choisit l'école s'il en a plusieurs.
   - `ui.delibera.space` sert le design system et sa registry.
2. **Format du code**
   - Un nouveau code compte de 2 à 20 lettres, chiffres ou « - », sans « - » au début ni à la fin : c'est ce qu'admet un nom d'hôte. Il est enregistré en majuscules.
   - Les codes `WWW`, `API`, `UI`, `APP`, `ADMIN` et `MAIL` sont réservés (`CODE_ECOLE_RESERVE`).
   - Un ancien code qui ne peut pas servir d'adresse (« _ », « - » au bord, ou code réservé) est signalé (`codeACorriger`). L'administrateur de la plateforme le corrige **une seule fois** (`PUT /api/v1/ecoles/{id}/code`, `ECOLE_GERER`, journalisé) : le nouveau code ne se modifie plus (`CODE_ECOLE_NON_MODIFIABLE`). Les étudiants se connectent ensuite avec le nouveau code, et les feuilles de codes d'accès déjà imprimées portent l'ancien.
3. **Plusieurs écoles (0044)**
   - L'adresse fixe l'école active : changer d'école, c'est aller à l'adresse de l'autre école.
   - La session est partagée sur tout `delibera.space`, donc changer d'école ne demande pas de se reconnecter.
   - `GET /moi` donne, pour chaque école du compte, son `code` et son `adresse`.
4. **Vitrine publique** : `GET /api/v1/vitrine/ecoles/{code}` (et `/logo`), sans jeton, donne le nom, le sigle et le logo d'une école active. La page de connexion de son adresse les affiche. Un code inconnu et une école suspendue donnent la même réponse (404).
5. **Origines** : `DELIBERA_CORS_ORIGINES` accepte des motifs, par exemple `https://delibera.space,https://*.delibera.space`. Le contrôle de l'en-tête `Origin` des routes du cookie les applique comme le CORS.
6. **Liens des courriels**
   - `DELIBERA_URL_CLIENT_ECOLE` (`https://{code}.delibera.space`) envoie vers l'adresse de l'école les invitations, les activations et les liens de jury.
   - Le mot de passe oublié et le verrouillage, qui ne concernent pas une école en particulier, envoient vers l'adresse générale (`DELIBERA_URL_CLIENT`).
   - `DELIBERA_PREFIXE_APPLICATION` vaut `/app` tant que le client est servi sous ce chemin, et devient vide à la racine.
   - Sans ces réglages, le comportement reste celui d'avant.
7. **Certificat** : le DNS de `delibera.space` est géré chez Cloudflare, alors que le domaine reste acheté chez Hostinger. Un certificat Let's Encrypt « wildcard » `*.delibera.space` est obtenu et renouvelé par défi DNS : chaque nouvelle école a son adresse en https sans intervention.

## Conséquences

- Lot API : format et correction du code, vitrine, origines par motif, liens par école, `code` et `adresse` dans `moi`.
- Lots du client web :
  - servir l'application à la racine des adresses ;
  - lire l'école dans le nom d'hôte ;
  - cookie de session pour tout `delibera.space` ;
  - accueil et connexion générale ;
  - vitrine sur la page de connexion.
- Lot mobile : l'API devient `https://api.delibera.space`.
- Lot infrastructure : blocs nginx par nom d'hôte, port 443, certificat par Cloudflare, design system sur `ui.delibera.space`.
