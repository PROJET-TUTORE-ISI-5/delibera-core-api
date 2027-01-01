# 0054 – La console de la plateforme sur `admin.delibera.space`

- **Date** : 01/01/2027
- **Modules** : M1 Sécurité, client web, infrastructure
- **Statut** : acceptée (choix validés le 01/01/2027)
- **Modifie** : la décision 0053, où la console était servie par `delibera.space`

## Contexte

Avec la décision 0053, l'administrateur de la plateforme se connectait sur `delibera.space`, comme tout le monde. On veut que sa connexion se fasse **exclusivement** sur `admin.delibera.space`.

## Décision

1. **Qui est concerné** : les comptes de la plateforme, c'est-à-dire sans école (`estAdministrateurPlateforme`). Les administrateurs d'école (0045) restent sur l'adresse de leur école.
2. **Règle appliquée par l'API**, réglage `DELIBERA_URL_CONSOLE` (par exemple `https://admin.delibera.space`) :
   - Un compte de la plateforme n'ouvre de session web, et ne la renouvelle, que si l'en-tête `Origin` est celui de la console. Sinon le refus est `403 CONSOLE_REQUISE`.
   - La console n'ouvre de session que pour les comptes de la plateforme. Sinon le refus est `403 CONSOLE_RESERVEE`.
   - La vérification se fait après le mot de passe : un tiers n'apprend rien sur le compte. Le refus est journalisé (`CONNEXION_ECHOUEE`).
   - L'application mobile n'est pas concernée : un compte de la plateforme peut toujours s'y connecter.
   - Sans réglage, rien ne change (accès par l'IP, développement).
3. **Session isolée** : sur `admin.delibera.space`, le client web garde ses cookies propres à cette adresse, sous d'autres noms. La session d'un compte de la plateforme n'est jamais envoyée aux autres adresses, et la session partagée des écoles est ignorée sur la console.
4. **Liens des courriels** : pour un compte de la plateforme, l'activation, le mot de passe oublié et le verrouillage envoient vers la console.

## Conséquences

- Lot API : réglage `url-console`, contrôle à l'ouverture et au renouvellement, liens.
- Lot client web : adresse de la console, cookies isolés, envoi de l'en-tête `Origin` à la connexion, messages des deux refus.
- Lot infra : `DELIBERA_URL_CONSOLE=https://admin.<domaine>`. Le certificat wildcard et le DNS `*` couvrent déjà `admin`.
- Une session web de la plateforme ouverte avant le déploiement, hors de la console, n'est plus renouvelée : il faut se reconnecter sur la console.
