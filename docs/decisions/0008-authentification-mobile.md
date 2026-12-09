# 0008 – Authentification du client mobile : jeton de renouvellement dans le corps

- **Date** : 09/12/2026
- **Module** : M1 Sécurité et accès (CU00, BNF03, BNF05, BNF13)
- **Statut** : acceptée
- **Écart avec** : décision 0004 (le jeton de renouvellement « n'apparaît jamais dans le corps d'une réponse ») ; le cahier ne prévoit aucun client mobile

## Contexte

L'équipe ajoute une application mobile `delibera-mobile` (Expo / React Native, Android et iOS) pour le jury, le gestionnaire et l'auditeur. Elle fonctionne en ligne seulement : aucune donnée d'étudiant n'est gardée sur le téléphone.

Le renouvellement de session de la décision 0004 ne convient pas à une application native :

- le jeton de renouvellement voyage dans un cookie `SameSite=Strict`, que le client HTTP natif gère mal (stockage non maîtrisé, perdu ou partagé selon la plateforme) ;
- `/auth/renouvellement` et `/auth/deconnexion` exigent un en-tête `Origin` autorisé, qu'une application native n'envoie pas.

Les raisons qui ont fait écarter le jeton dans le corps pour le web ne valent pas en natif : il n'y a pas de `localStorage` ni de faille XSS d'une page, et le système fournit un stockage chiffré (Keychain sur iOS, Keystore sur Android, via `expo-secure-store`).

## Décision

1. **Routes dédiées** sous `/api/v1/auth/mobile`. Elles ne lisent ni ne posent jamais de cookie, et ne vérifient pas l'en-tête `Origin` :

   | Verbe | Route | Équivalent web |
   | --- | --- | --- |
   | POST | `/api/v1/auth/mobile/connexion` | `/auth/connexion` |
   | POST | `/api/v1/auth/mobile/code` | `/auth/code` |
   | POST | `/api/v1/auth/mobile/mot-de-passe-initial` | `/auth/mot-de-passe-initial` |
   | POST | `/api/v1/auth/mobile/enrolement/confirmation` | `/auth/enrolement/confirmation` |
   | POST | `/api/v1/auth/mobile/renouvellement` | `/auth/renouvellement` |
   | POST | `/api/v1/auth/mobile/deconnexion` | `/auth/deconnexion` |

   `/auth/enrolement` (secret et URI du QR code) ne touche pas à la session et sert aux deux clients. L'activation du compte (`/auth/activation`) et la réinitialisation du mot de passe (CU18) partent d'un lien reçu par e-mail : elles restent sur le web.

2. **Transport** : quand la session s'ouvre, la réponse contient, en plus de la réponse web, `jetonRenouvellement` et `sessionExpireDans` (secondes restantes avant les 12 h). `renouvellement` et `deconnexion` reçoivent le jeton dans le corps : `{ "jetonRenouvellement": "…" }`. Le jeton reste opaque ; seule son empreinte SHA-256 est en base.

3. **Mêmes règles de session que le web** (décision 0004) : jeton d'accès JWT de 15 min, rotation à chaque renouvellement avec détection de réemploi (`SESSION_REVOQUEE`, `RENOUVELLEMENT_CONCURRENT` dans les 10 s), 30 min d'inactivité au plus, 12 h au plus. Aucune session plus longue pour le mobile.

4. **Canal de la session** : `SessionUtilisateur` reçoit un attribut `canal` (`CanalSession` : `WEB`, `MOBILE`), posé à l'ouverture et jamais modifié (nouvelle migration Flyway, valeur `WEB` pour les sessions existantes). Il est affiché dans « Mon compte » à côté de `appareil`.

5. **Journal** (BNF03) : les actions de connexion restent les mêmes (`CONNEXION_REUSSIE`, `CONNEXION_ECHOUEE`, `REEMPLOI_JETON_RENOUVELLEMENT`…). Leur détail précise le canal (`Canal : MOBILE`). Aucun nouveau code d'action.

6. **Côté application** : le jeton de renouvellement est gardé dans `expo-secure-store`, uniquement disponible quand l'appareil est déverrouillé ; le jeton d'accès reste en mémoire. Les renouvellements sont faits un par un (une seule requête en cours). Le jeton est effacé à la déconnexion et après tout refus autre que `RENOUVELLEMENT_CONCURRENT`.

7. **Codes d'erreur** : ceux de la décision 0004. Aucun code n'est ajouté : un corps sans jeton donne 401 `SESSION_EXPIREE`, comme un cookie absent.

## Conséquences

- `AuthController` reste inchangé pour le web. Un `AuthMobileController` appelle les mêmes méthodes d'`AuthService`, qui reçoivent le canal à l'ouverture de session.
- `SecuriteConfig` ne change pas : `/api/v1/auth/**` est déjà public et le CORS ne concerne pas une application native.
- Le `SPEC.md` de M1 est mis à jour : attribut `canal` (section 5), transport (section 6), routes (section 9), tests d'acceptation (section 12).
- Sur mobile, 30 min d'inactivité imposent une nouvelle connexion avec le code TOTP. Un déverrouillage par biométrie pourra être étudié plus tard dans une autre décision ; il ne prolonge pas la session.
- L'enregistrement des jetons de notification push (Expo Push Service) fera l'objet d'une décision séparée.

## Alternatives écartées

- **Garder le cookie et dispenser le mobile du contrôle `Origin`** : affaiblit la protection des routes web, et le cookie reste mal géré par les clients natifs.
- **En-tête `X-Client: mobile` sur les routes existantes** : une même route aurait deux comportements selon un en-tête, plus difficile à tester et à documenter.
- **Pas de jeton de renouvellement sur mobile** : reconnexion avec le code TOTP toutes les 15 min.
- **Session plus longue pour le mobile** : contraire aux 30 min d'inactivité et aux 12 h décidées pour toute session.
