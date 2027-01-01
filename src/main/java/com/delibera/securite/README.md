# M1 – Sécurité et accès

## Rôle
Connexion (mot de passe, double authentification), sessions, activation et réinitialisation ; comptes, rôles, permissions et affectations ; contrôle d'accès de chaque requête (algorithme A8).

Spécification : [`SPEC.md`](SPEC.md). Décisions : `docs/decisions/0001` à `0004` et `0006`.

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Modèle de données (tables, entités, dépôts, permissions et rôles prédéfinis) | CU00, CU12, CU16, CU18 | Terminée | feature/securite-modele |
| Connexion, étapes, sessions, renouvellement, déconnexion | CU00 | Terminée (sans test d'intégration) | feature/securite-connexion |
| Réinitialisation du mot de passe | CU18 | Terminée (sans test d'intégration) | feature/securite-mot-de-passe-oublie |
| Amorçage du premier administrateur de la plateforme, activation par lien | Décision 0003, CU12 (activation) | Terminée | feature/securite-amorcage |
| Gestion des utilisateurs | CU12 | Terminée | feature/securite-utilisateurs |
| Gestion des rôles | CU16 | Terminée | feature/securite-roles |
| Contrôle d'accès A8 : session, compte et école (début de A8) | — | Terminée | feature/securite-connexion |
| Contrôle d'accès A8 : permissions relues à chaque requête, périmètres, refus journalisés | — | Terminée (sans la partie jury, qui attend M7) | feature/securite-controle-acces |
| Mon compte : lecture du compte (`GET /api/v1/moi`) | [Proposition] validée | Terminée | feature/securite-mon-compte |
| Mon compte : mot de passe, application d'authentification, sessions | [Proposition] validée | Terminée | feature/securite-mon-compte-actions |

## Routes de l'API
| Verbe | Route | Accès | Réponse |
| --- | --- | --- | --- |
| POST | `/api/v1/auth/connexion` | publique | `SESSION_OUVERTE` (jeton d'accès, cookie) ou `ETAPE_REQUISE` (étape, `jetonEtape`, identité) |
| POST | `/api/v1/auth/activation` | jeton du lien d'activation | comme `/connexion` (en général `ENROLEMENT_TOTP` si l'école exige la double authentification) |
| POST | `/api/v1/auth/mot-de-passe-oublie` | publique, `{ email }` | 202 pour toute adresse, même inconnue (CU18) |
| POST | `/api/v1/auth/reinitialisation` | jeton du lien de réinitialisation, `{ jeton, nouveauMotDePasse }` | 204 ; sessions ouvertes fermées |
| POST | `/api/v1/auth/reinitialisation/contexte` | jeton du lien de réinitialisation, `{ jeton }` | `{ email }`, ou `LIEN_INVALIDE` ; lecture seule *(décision 0037)* |
| POST | `/api/v1/auth/code` | jeton d'étape `CODE_TOTP` ou `CODE_EMAIL` *(décision 0038)* | idem |
| POST | `/api/v1/auth/code/renvoi` | jeton d'étape `CODE_EMAIL` | nouvelle étape `CODE_EMAIL` (nouveau jeton, nouveau code) ; 429 `RENVOI_TROP_TOT` avant 45 s *(décision 0038)* |
| POST | `/api/v1/auth/mot-de-passe-initial` | jeton d'étape `CHANGEMENT_MOT_DE_PASSE` | idem |
| POST | `/api/v1/auth/enrolement` | jeton d'étape `ENROLEMENT_TOTP` | `{ secret, uri }` (le client dessine le QR code) |
| POST | `/api/v1/auth/enrolement/confirmation` | jeton d'étape `ENROLEMENT_TOTP` | comme `/connexion` |
| POST | `/api/v1/auth/renouvellement` | cookie `delibera_renouvellement`, `Origin` autorisée | `{ jetonAcces, expireDans }` et nouveau cookie |
| POST | `/api/v1/auth/deconnexion` | cookie (`Origin` autorisée) ou jeton d'accès | 204, cookie effacé |
| GET | `/api/v1/moi` | jeton d'accès (tout compte connecté), session vérifiée | profil, école, rôles valables aujourd'hui avec leur périmètre, permissions, `jurys` (`deliberationId`, `qualite`, `annee`, `niveau`, `statut`, clôturés compris, lus par le port `AppartenanceJury` que M7 implémente), `motDePasseModifieLe`, `doubleAuthentification { exigee, enregistreeLe }` |
| PUT | `/api/v1/moi/mot-de-passe` | jeton d'accès | 204 ; `{ motDePasseActuel, nouveauMotDePasse }`, autres sessions fermées. 422 `MOT_DE_PASSE_ACTUEL_INCORRECT` ou `MOT_DE_PASSE_NON_CONFORME`, 423 `COMPTE_VERROUILLE` |
| GET | `/api/v1/moi/sessions` | jeton d'accès | sessions ouvertes (`appareil`, `adresseIp`, `ouverteLe`, `derniereActivite`, `courante`) |
| DELETE | `/api/v1/moi/sessions/{id}` | jeton d'accès, ses sessions seulement | 204 ; 404 pour une session d'un autre compte ou déjà fermée |
| POST | `/api/v1/moi/sessions/fermeture-des-autres` | jeton d'accès | `{ sessionsFermees }` |
| POST | `/api/v1/moi/application-authentification/activation` | jeton d'accès, compte sans application | `{ secret, uri }` ; 409 `APPLICATION_DEJA_ENREGISTREE` *(décision 0038)* |
| POST | `/api/v1/moi/application-authentification` | jeton d'accès, `{ code }` de l'application actuelle | `{ secret, uri }` de la nouvelle ; 409 `AUCUNE_APPLICATION_AUTHENTIFICATION`, 422 `CODE_INVALIDE`, 423 `COMPTE_VERROUILLE` |
| POST | `/api/v1/moi/application-authentification/confirmation` | jeton d'accès, `{ code }` de la nouvelle | 204 ; 409 `ENROLEMENT_NON_DEMARRE`, 422 `CODE_INVALIDE`, 423 `COMPTE_VERROUILLE` |
| GET | `/api/v1/roles` | `ROLE_GERER` ou `UTILISATEUR_GERER` | rôles prédéfinis puis rôles de l'école (`id`, `code`, `libelle`, `predefini`, `permissions`) ; jamais le rôle de la plateforme |
| POST | `/api/v1/roles` | `ROLE_GERER` | 201 + `Location` ; 409 `CODE_ROLE_DEJA_UTILISE`, 422 `PERMISSION_INCONNUE`, `PERMISSION_RESERVEE_PLATEFORME` |
| PUT | `/api/v1/roles/{id}` | `ROLE_GERER` | libellé et permissions remplacés ; 404, 422 `ROLE_PREDEFINI_NON_MODIFIABLE` |
| DELETE | `/api/v1/roles/{id}` | `ROLE_GERER` | 204 ; 409 `ROLE_ATTRIBUE`, 422 `ROLE_PREDEFINI_NON_MODIFIABLE` |
| POST | `/api/v1/roles/{id}/duplication` | `ROLE_GERER` | 201, copie dans l'école (`{ code, libelle }`) |
| GET | `/api/v1/permissions` | `ROLE_GERER` | les 17 permissions proposées aux écoles (sans `ECOLE_GERER`) |
| GET | `/api/v1/utilisateurs` | `UTILISATEUR_GERER` | page de comptes de l'école (`recherche` facultative dans nom, prénom, e-mail ; tri par défaut nom puis prénom) |
| POST | `/api/v1/utilisateurs` | `UTILISATEUR_GERER` | 201 + `Location`, fiche ; lien d'activation de 72 h envoyé ; 409 `EMAIL_DEJA_UTILISE` |
| GET, PATCH | `/api/v1/utilisateurs/{id}` | `UTILISATEUR_GERER` | fiche ; correction du nom, du prénom ou de l'e-mail (champ absent : inchangé) |
| POST | `/api/v1/utilisateurs/{id}/desactivation`, `/reactivation` | `UTILISATEUR_GERER` | fiche ; la désactivation ferme les sessions |
| POST | `/api/v1/utilisateurs/{id}/deverrouillage` | `UTILISATEUR_GERER` | fiche ; 409 `COMPTE_NON_VERROUILLE` |
| POST | `/api/v1/utilisateurs/{id}/reinitialisation-double-authentification` | `UTILISATEUR_GERER` | fiche ; secret TOTP effacé, sessions fermées |
| POST | `/api/v1/utilisateurs/{id}/lien-activation` | `UTILISATEUR_GERER` | 204 ; 409 `COMPTE_DEJA_ACTIVE` |
| POST | `/api/v1/utilisateurs/{id}/affectations` | `UTILISATEUR_GERER` | 201 + `Location` ; 404 rôle inconnu, 422 `PERIMETRE_INTROUVABLE`, `PERIMETRE_INVALIDE`, `PERIODE_INVALIDE`, `ROLE_INCOMPATIBLE` |
| DELETE | `/api/v1/utilisateurs/{id}/affectations/{affectationId}` | `UTILISATEUR_GERER` | 204 ; sessions du compte fermées |

Cookie : `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/v1/auth`, `Max-Age` = temps restant avant les 12 h de la session. Le jeton de renouvellement n'est jamais dans un corps de réponse.

**Chaque requête authentifiée** (hors `/api/v1/auth/**`) passe par `VerificationSessionFilter` : jeton avec `sid`, session ni révoquée, ni inactive depuis 30 min, ni ouverte depuis plus de 12 h, compte et école actifs ; sinon 401 `SESSION_EXPIREE` ou `SESSION_REVOQUEE`. La requête compte comme activité (mise à jour sans verrou optimiste).

## Contrôle d'accès (A8)
- **Permissions relues à chaque requête** : `VerificationSession.verifier` renvoie les codes des permissions des affectations valables aujourd'hui (fuseau de l'école), et `VerificationSessionFilter` les pose comme autorités de la requête. `@PreAuthorize("hasAuthority('…')")` s'appuie dessus. Les autorités d'un jeton ne sont jamais lues : un rôle retiré ou modifié s'applique dès la requête suivante (CU16).
- **Périmètre** : `ControleAccesService.verifier(permission, cible)`, appelé par les services quand l'objet visé appartient à un cycle, un niveau ou une délibération. Refus (403 `ACCES_REFUSE`) : compte sans école et permission autre que `ECOLE_GERER` (BNF13), cible d'une autre école (BNF12), aucune affectation valable qui accorde la permission et couvre la cible (`AffectationRole.couvre`). Une affectation sur un cycle couvre ses niveaux (la cible d'un niveau porte son cycle).
- **Jury** : `permissionsJury` est appliquée par `ControleAccesService` quand la cible a une délibération : `QualiteJury` (M1) donne les permissions, le port `AppartenanceJury` (implémenté par M7) la qualité de l'utilisateur (décision 0020). `ComptesJury` donne à M7 les comptes de l'école pour composer un jury.
- **Refus journalisés** (`REFUS_ACCES`, transaction séparée) : refus de `@PreAuthorize` (`JournalRefusAcces`, événements d'autorisation de Spring Security) et refus de périmètre. Une requête sans jeton reçoit 401 et n'est pas journalisée. Si le journal ne peut pas être écrit, l'erreur est consignée dans les journaux du serveur et la réponse reste 403.

## Modèle
Toutes les entités héritent de `EntiteBase`, pas de `EntiteEcole` : l'école est facultative (administrateur de la plateforme, rôles prédéfinis). **Le filtre d'isolation ne s'applique pas** : chaque requête filtre `ecoleId` explicitement (méthodes `…EcoleId…`, `visiblesPar`).

| Entité | Table | Points notables |
| --- | --- | --- |
| `Utilisateur` | `utilisateur` | E-mail en minuscules, index unique `lower(email)` (décision 0006). Verrouillage, mot de passe, secret TOTP et secret en attente. Compose ses `AffectationRole` (`affecter`, `retirerAffectation`) |
| `Role` | `role`, `role_permission` | Prédéfini ⇔ sans école (contrainte `ck_role_predefini`). Code unique par école (`unique nulls not distinct`). `ECOLE_GERER` jamais accordée à une école |
| `Permission` | `permission` | `@Immutable` : les 19 permissions viennent des migrations |
| `AffectationRole` | `affectation_role` | Périmètre `ECOLE` (sans identifiant), `CYCLE` ou `NIVEAU` ; `perimetre_id` sans clé étrangère (décision 0002). `estValide(jour)`, `couvre(cible)` |
| `JetonUtilisateur` | `jeton_utilisateur` | Empreinte SHA-256 unique ; `consommer`, `revoquer` |
| `SessionUtilisateur` | `session_utilisateur` | Empreintes du jeton courant et du précédent ; `estActive`, `renouveler`, `estReemploiTardif`, `revoquer` |

`JetonUtilisateur.etape` (migration `V6__ajouter_etape_jeton_utilisateur.sql`) : un jeton d'étape désigne l'étape qu'il ouvre, et chaque route n'accepte que le jeton de son étape.

Objet de valeur `Cible(ecoleId, cycleId, niveauId, deliberationId)` ; énumérations `TypePerimetre`, `TypeJeton` (avec sa durée par défaut), `EtapeConnexion`.

**Migrations** : `V4__creer_tables_securite.sql` (tables, séquences, contraintes) et `V5__inserer_permissions_et_roles_predefinis.sql` (18 permissions, 4 rôles prédéfinis : `ADMIN_PLATEFORME`, `ADMIN_ECOLE`, `GESTIONNAIRE_ACADEMIQUE`, `AUDITEUR`) ; `NOTE_SAISIR`, la 19e, est insérée par `V19__inserer_permission_note_saisir.sql` (M5, décision 0009). Les libellés des permissions sont provisoires.

## Codes d'erreur (connexion et sessions)
| Code | Statut | Quand |
| --- | --- | --- |
| `IDENTIFIANTS_INVALIDES` | 401 | Réponse neutre : adresse inconnue ou mal formée, mot de passe faux, compte non activé, compte verrouillé (même avec le bon mot de passe) |
| `COMPTE_DESACTIVE`, `ECOLE_SUSPENDUE` | 403 | Seulement après un mot de passe juste |
| `JETON_ETAPE_INVALIDE` | 401 | Jeton d'étape absent, inconnu, expiré (5 min), consommé, révoqué ou d'une autre étape |
| `CODE_INVALIDE` | 422 | Code TOTP faux, avec `tentativesRestantes` |
| `COMPTE_VERROUILLE` | 423 | Code TOTP faux de trop, avec `verrouilleJusqua` (UTC) |
| `ENROLEMENT_NON_DEMARRE` | 409 | Confirmation sans QR code demandé |
| `LIEN_INVALIDE` | 401 | Lien d'activation ou de réinitialisation inconnu, expiré (72 h ou 30 min), déjà utilisé, remplacé par un plus récent, ou compte déjà activé (activation) |
| `MOT_DE_PASSE_NON_CONFORME` | 422 | Avec `reglesNonRespectees` |
| `SESSION_EXPIREE`, `SESSION_REVOQUEE`, `RENOUVELLEMENT_CONCURRENT` | 401 | Renouvellement et requêtes authentifiées |
| `ORIGINE_NON_AUTORISEE` | 403 | `/renouvellement` ou `/deconnexion` avec le cookie, sans `Origin` autorisée |

## Codes d'erreur (domaine)
`EMAIL_INVALIDE`, `NOM_OBLIGATOIRE`, `PRENOM_OBLIGATOIRE`, `CODE_OBLIGATOIRE`, `LIBELLE_OBLIGATOIRE`, `PERMISSION_RESERVEE_PLATEFORME`, `ROLE_PREDEFINI_NON_MODIFIABLE`, `ROLE_HORS_ECOLE`, `ROLE_INCOMPATIBLE`, `PERIMETRE_INVALIDE`, `DATE_DEBUT_OBLIGATOIRE`, `PERIODE_INVALIDE` (tous `RegleMetierException`, 422).

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `UtilisateurTest` | E-mail normalisé, verrouillage au 5e échec et reprise du compteur, déverrouillage, mot de passe, secret TOTP en attente, affectations compatibles |
| `RoleTest` | Accorder, retirer, `ECOLE_GERER` refusée, lecture seule des prédéfinis, duplication |
| `AffectationRoleTest` | Période (bornes comprises), `couvre` pour école, cycle et niveau, cohérence du périmètre |
| `JetonUtilisateurTest` | Durées, expiration, usage unique, révocation |
| `SessionUtilisateurTest` | Inactivité 30 min, durée maximale 12 h, révocation, rotation, réemploi après 10 s |

| `AuthServiceImplTest` | Parcours complet de CU00 : réponses neutres, verrouillage et courriel unique, désactivation et suspension, code TOTP, ordre des étapes, enrôlement, jeton d'étape (étape, expiration, remplacement, révocation), rotation, renouvellement concurrent, réemploi, 30 min, 12 h, déconnexion |
| `AmorcageAdministrateurTest` | Création, variables ignorées si un administrateur existe, nouveau lien si non activé et sans lien valable, valeurs absentes ou invalides, adresse déjà prise, démarrage jamais bloqué |
| `EmissionLienActivationTest` | 72 h, lien et courriel, un nouveau lien annule les précédents |
| `VerificationSessionTest` | Contrôle de session de chaque requête ; permissions des seules affectations valables |
| `RoleServiceImplTest` | Création, `ECOLE_GERER` refusée, permission inconnue, code déjà pris (école ou prédéfini), modification, prédéfinis en lecture seule, rôle attribué, suppression, duplication, rôle de la plateforme invisible, rôle d'une autre école, compte sans école |
| `UtilisateurServiceImplTest` | Création avec affectation et lien, e-mail déjà pris (casse ignorée), rôle de la plateforme refusé, cycle hors école, compte sans école, compte d'une autre école, modification partielle, désactivation (sessions et jetons d'étape), déverrouillage, réinitialisation TOTP, renvoi du lien, retrait d'une affectation |
| `UtilisateurControllerTest` (`@WebMvcTest`) | Routes de CU12 : 401 sans jeton, page, fiche, `Location`, validation (400), PATCH partiel, actions |
| `RoleControllerTest` (`@WebMvcTest`) | Routes de CU16 : 401 sans jeton, réponses, `Location`, validation (400) |
| `JournalRefusAccesTest` | Refus `@PreAuthorize` journalisé avec la méthode visée, requête anonyme ignorée, panne du journal sans erreur 500 |
| `GestionComptesIntegrationTest` (Testcontainers) | CU12 de bout en bout : 403 sans permission, création, recherche, correction, renvoi du lien, e-mail d'une autre école, isolation des comptes, cycle d'une autre école refusé, désactivation et retrait de rôle qui coupent la session, déverrouillage sans verrou. CU16 : 401, 403 sans permission, autorités du jeton ignorées, rôles et permissions visibles, création, modification, suppression, `ECOLE_GERER`, code prédéfini, duplication, rôle attribué, changement de rôle appliqué dès la requête suivante, isolation des écoles |
| `ControleAccesServiceImplTest` | A8 : cycle Licence refusé sur le cycle Master et refus journalisé, cycle qui couvre ses niveaux, niveau qui ne couvre pas l'école, autre école, permission absente, affectation expirée, administrateur de la plateforme |
| `MonCompteServiceImplTest` | `GET /moi` : rôles valables à la date de l'école (fuseau), libellés des périmètres lus dans M3, périmètre disparu, permissions sans doublon, double authentification, compte disparu |
| `MonCompteControllerTest` (`@WebMvcTest`) | `GET /moi` : 401 sans jeton, 401 `SESSION_REVOQUEE` avant le service, réponse JSON du compte du jeton. Actions : 401 sans jeton, compte et session du jeton, 422, 404, code de 6 chiffres (400) |
| `MonCompteActionsTest` | Mot de passe (autres sessions fermées, actuel faux compté, verrouillage au 5e et courriel, politique), changement d'application (code de l'actuelle exigé, ancien secret valable jusqu'à la confirmation, code faux), sessions (liste, courante marquée, expirées exclues, session d'un autre compte introuvable, fermeture des autres) |
| `TotpTest` | Vecteurs de la RFC 6238, tolérance d'un pas, base32, URI `otpauth://` |
| `PolitiqueMotDePasseTest` | Chaque règle, 72 octets, identité sans casse ni accents |
| `JetonsAleatoiresTest`, `FormatDatesTest` | Aléa et SHA-256 ; dates des courriels dans le fuseau de l'école |

`SecuriteIntegrationTest` (Testcontainers) : V4 et V5 ont été appliquées sur PostgreSQL le 05/12/2026, quand Docker tournait. **V6, le démarrage avec les nouveaux beans et les routes `/auth/**` ne sont pas vérifiés sur PostgreSQL** (Docker arrêté) ; le test attend maintenant 401 pour un jeton sans `sid`.

## Amorçage (décision 0003)
`AmorcageAdministrateur` (`ApplicationRunner`, après Flyway) lit `delibera.amorcage.*` (`DELIBERA_ADMIN_EMAIL`, `DELIBERA_ADMIN_PRENOM`, `DELIBERA_ADMIN_NOM`). Le lien d'activation est `DELIBERA_URL_CLIENT` + `DELIBERA_PREFIXE_APPLICATION` (`/app` par défaut) + `/activation?jeton=…`, ou l'adresse de l'école du compte quand `DELIBERA_URL_CLIENT_ECOLE` est renseigné (`https://{code}.delibera.space`, décision 0053 : invitations, activations et liens de jury vont vers l'adresse de l'école ; mot de passe oublié et verrouillage vers l'adresse générale ; pour un compte de la plateforme, tous ces liens vont vers `DELIBERA_URL_CONSOLE`, décision 0054) ; il est émis par `EmissionLienActivation`, qui sert aussi à CU18 et à CU12. Les journaux ne contiennent ni l'adresse ni le jeton.

## Mot de passe oublié (CU18)
- `demanderReinitialisation(email)` répond toujours 202 : adresse inconnue ou mal formée, compte désactivé et école suspendue n'envoient rien ; un compte non activé reçoit un nouveau lien d'activation (`EmissionLienActivation`) ; sinon un lien `DELIBERA_URL_CLIENT` + `/app/reinitialisation?jeton=…` (30 min) part et annule les précédents. Un compte verrouillé reçoit le lien.
- `reinitialiser(jeton, nouveauMotDePasse)` : politique de mot de passe (dont `IDENTIQUE_ACTUEL`) ; un refus laisse le lien valable. Puis le jeton est consommé, les autres liens, les jetons d'étape et toutes les sessions ouvertes sont révoqués, et `MOT_DE_PASSE_REINITIALISE` est journalisé. Le verrouillage en cours n'est pas levé.
- Pas de limitation du nombre de demandes par adresse ou par IP : à prévoir (Nginx ou applicatif) pour éviter l'envoi massif de courriels.

## Utilisateurs (CU12)
- L'école est celle du jeton (`ContexteEcole`) ; chaque lecture filtre `ecoleId` explicitement (`findByIdAndEcoleId`), car la table des comptes n'a pas de filtre d'isolation. Un compte d'une autre école répond 404 ; un compte sans école reçoit 403.
- `EMAIL_DEJA_UTILISE` vaut pour toute la plateforme, sans tenir compte de la casse (adresse normalisée en minuscules).
- Statut calculé : `DESACTIVE`, sinon `EN_ATTENTE_ACTIVATION` (pas de mot de passe), sinon `VERROUILLE` ou `ACTIF`.
- Le cycle ou le niveau d'une affectation est cherché par `ReferentielService` (M3), sous le filtre d'isolation : un cycle d'une autre école est `PERIMETRE_INTROUVABLE`. Le rôle de la plateforme n'est jamais proposé (404).
- Effet immédiat : désactivation, retrait d'un rôle et réinitialisation de la double authentification révoquent les sessions ouvertes et les jetons d'étape du compte. Un nouveau rôle s'applique dès la requête suivante (A8).
- Journal : `COMPTE_CREE`, `COMPTE_MODIFIE` (avant et après), `COMPTE_DESACTIVE`, `COMPTE_REACTIVE`, `COMPTE_DEVERROUILLE`, `DOUBLE_AUTHENTIFICATION_REINITIALISEE`, `LIEN_ACTIVATION_RENVOYE`, `ROLE_AFFECTE`, `ROLE_RETIRE`. Ni e-mail ni jeton dans les journaux applicatifs.
- La fiche renvoie aussi les jurys de l'utilisateur (`AppartenanceJury.designations`).

## Comptes vus de M2 (CU15, paramétrage de l'école)
`ComptesEcoles` (`ECOLE_GERER`, sauf mention), appelée par M2 seulement, sans route :
- `exigerAdresseAdministrateur(email)` puis `creerAdministrateurInitial(ecoleId, email, prenom, nom)`, qui passe par `inviterAdministrateur` (décision 0045).
- `inviterAdministrateur(ecoleId, email, prenom, nom)` : rôle prédéfini `ADMIN_ECOLE` sur toute l'école, dès le jour même (fuseau de l'école), sans fin. Adresse libre : compte de l'école, lien d'activation (`EmissionLienActivation`), `COMPTE_CREE` et `ROLE_AFFECTE` au journal de l'école. Compte d'une autre école : rattachement `INVITE`, lien d'invitation (`EmissionInvitation`), `INVITATION_ENVOYEE` et `ROLE_AFFECTE`. Refus : `EMAIL_DEJA_UTILISE` (plateforme), `COMPTE_DEJA_DANS_L_ECOLE`.
- `remplacerAdministrateur(ecoleId, utilisateurId, email, prenom, nom)` : seulement pour un administrateur qui n'a pas rejoint l'école (`ADMINISTRATEUR_DEJA_ACTIF` sinon). Adresse libre ou inchangée : identité corrigée (`COMPTE_MODIFIE`), nouveau lien, l'ancien est annulé. Adresse d'un autre compte : le compte en attente est supprimé (`COMPTE_SUPPRIME`, jetons compris), puis invitation. Administrateur invité : invitation retirée (`INVITATION_RETIREE`), puis invitation de la nouvelle adresse.
- `renvoyerLienAdministrateur(ecoleId, utilisateurId)` : lien d'activation ou d'invitation (`LIEN_ACTIVATION_RENVOYE`, `INVITATION_RENVOYEE`).
- `revoquerSessions(ecoleId)` : sessions non révoquées et jetons d'étape de tous les comptes de l'école (suspension).
- `comptesParEcole()`, `comptes(ecoleId)` : nombres de comptes actifs, en attente d'activation, désactivés (requête groupée, aucune entité renvoyée).
- `nombreComptesActifsEcoleCourante()` (`PARAM_GERER`) : comptes non désactivés de l'école du jeton, pour « Paramétrer son école ».
- `administrateurs(ecoleId)` : comptes rattachés, même invités, qui ont `ADMIN_ECOLE` aujourd'hui dans l'école, par ancienneté (identité, statut, dernière connexion, application enregistrée ou non, `enAttente`).

## Noms des auteurs pour M9 (CU11)
`AnnuaireUtilisateurs.nomsComplets(ids)`, appelée par M9 seulement, après son contrôle de `AUDIT_CONSULTER`, sans route : « Prénom Nom » de chaque compte connu, pour la colonne « Auteur » du journal et de son export. Rien d'autre n'est renvoyé.

## Rôles (CU16)
- L'école est celle du jeton (`ContexteEcole`) ; un compte sans école reçoit 403.
- Rôles visibles : prédéfinis (école nulle) et ceux de l'école ; le rôle qui accorde `ECOLE_GERER` (administrateur de la plateforme) n'est jamais montré ni duplicable (404).
- Code mis en majuscules ; il ne peut reprendre ni le code d'un rôle de l'école, ni celui d'un rôle prédéfini (`CODE_ROLE_DEJA_UTILISE`). Le code ne change pas à la modification.
- `ROLE_ATTRIBUE` : le rôle a encore une affectation, même échue (l'historique des affectations est conservé).
- Journal : `ROLE_CREE` (création et duplication), `ROLE_MODIFIE` (avant et après), `ROLE_SUPPRIME`.

## Mon compte (actions)
- Le compte et la session sont ceux du jeton (`sub`, `sid`), jamais un identifiant envoyé par le client.
- **Mot de passe** : un mot de passe actuel faux compte dans les 5 échecs du verrouillage (comme à la connexion, `CompteurEchecs`) ; au 5e, 423 `COMPTE_VERROUILLE` et courriel « Compte verrouillé ». Pendant un verrouillage, rien n'est vérifié (423). Puis la politique de mot de passe ; les autres sessions sont révoquées, la courante reste ouverte (`MOT_DE_PASSE_CHANGE`).
- **Application d'authentification** : code de l'application actuelle (faux : `CODE_INVALIDE`, échec compté), puis nouveau secret rangé dans `secretTotpEnAttenteChiffre` ; l'ancien reste seul valable jusqu'à la confirmation par un code de la nouvelle (`APPLICATION_AUTHENTIFICATION_CHANGEE`).
- **Sessions** : seules les sessions ni révoquées ni expirées sont listées et peuvent être fermées (`SESSION_FERMEE`).

## Mon compte (lecture)
- `GET /api/v1/moi` est hors de `/api/v1/auth/**` : la route exige un jeton d'accès et passe par `VerificationSessionFilter`. Le compte est celui du jeton (`sub`), jamais un identifiant envoyé par le client. Pas de permission particulière (`@PreAuthorize("isAuthenticated()")`).
- Rôles : seules les affectations valables aujourd'hui, dans le fuseau de l'école. Libellé du périmètre : nom de l'école, du cycle, ou « niveau · cycle » (M3, `ReferentielService`) ; nul si le cycle ou le niveau n'existe plus.
- `permissions` réunit les codes des rôles valables, sans le périmètre : elle sert à afficher le menu, et chaque requête reste contrôlée par le serveur (A8).
- Instants en UTC (`2026-09-01T08:00:00Z`) ; dates des affectations en `AAAA-MM-JJ`.

## Écarts avec le SPEC.md
- `enregistrerEchec(maxEchecs, duree, maintenant)` et `changerMotDePasse(empreinte, maintenant)` reçoivent l'heure courante (horloge injectée par les services, comme `Courriel`). `enregistrerEchec` renvoie vrai quand il verrouille le compte, pour l'e-mail « Compte verrouillé ».
- Après la fin d'un verrouillage, le compteur d'échecs repart de zéro au premier nouvel échec.
- `Role.dupliquer(code, libelle, ecoleId)` au lieu de `dupliquer(code)` : la copie a besoin d'un libellé et d'une école.
- Méthodes ajoutées : `Utilisateur.preparerSecretTotp`, `confirmerSecretTotp`, `affecter`, `desactiver`, `reactiver`, `modifier`, `tentativesRestantes` ; `JetonUtilisateur.revoquer` (même colonne `utilise`) ; `SessionUtilisateur.estReemploiTardif`, `enregistrerActivite`, `finAuPlusTard`.
- `Utilisateur.affecter` refuse le rôle de la plateforme à un compte d'école, et tout autre rôle à un compte sans école.
- `AuthService.connecter(email, motDePasse, adresseIp)` lit l'appareil (`User-Agent`) dans la requête ; `deconnecterParJeton` est ajoutée pour la déconnexion par cookie.
- Colonne `etape` sur `jeton_utilisateur` (V6, validée le 05/12/2026, reportée dans le SPEC) : sans elle, `/auth/mot-de-passe-initial` accepterait un jeton délivré pour `/auth/code`, et le code TOTP pourrait être sauté. L'étape suivante est calculée parmi les étapes **après** celle qui vient d'être franchie.
- `RENOUVELLEMENT_CONCURRENT` n'efface pas le cookie (validé le 05/12/2026, reporté dans le SPEC) : l'autre onglet vient de poser le bon, et l'effacer forcerait une reconnexion. Deux renouvellements strictement simultanés (verrou optimiste) reçoivent aussi `RENOUVELLEMENT_CONCURRENT`.
- Actions de journal ajoutées : `APPLICATION_AUTHENTIFICATION_ENREGISTREE` (premier enrôlement), et `MOT_DE_PASSE_CHANGE` pour le changement imposé. Pas de journal pour une demande d'enrôlement non confirmée.
- `ExceptionMetier` peut porter des propriétés en plus de `code` (`tentativesRestantes`, `reglesNonRespectees`, `verrouilleJusqua`), reprises par `GestionnaireErreurs`.
- M2 : `EcoleService.infos(ecoleId)` (nom, sigle, fuseau, état, double authentification), pour l'identité, l'émetteur TOTP « Délibéra (SJI) » et les dates des courriels.
- Un code TOTP juste peut resservir dans sa fenêtre de 90 s (pas de mémoire du dernier pas utilisé).
- `activer(jeton, motDePasse)` est dans `AuthService`, et non dans `UtilisateurService` (qui n'existe pas encore) : l'activation est la première étape du parcours de connexion, dont elle réutilise les étapes et l'ouverture de session.
- Code d'erreur ajouté `LIEN_INVALIDE` (401, activation et réinitialisation) et action de journal `COMPTE_ACTIVE`.
- `/auth/mot-de-passe-oublie` répond 202 (demande prise en compte, courriel en file) et `/auth/reinitialisation` 204 : le SPEC ne fixe pas ces statuts.
- Le jeton est dans la chaîne de requête du lien (`?jeton=`) : Nginx ne doit pas journaliser les requêtes du client avec leur chaîne de requête (le client appelle ensuite l'API avec le jeton dans le corps).
- Jetons et sessions ne sont pas en cascade depuis `Utilisateur` (pas de collection chargée) : ils ont leurs propres dépôts.
- `ControleAccesService.verifier(permission, cible)` lit l'utilisateur connecté au lieu de le recevoir (`verifier(Utilisateur, …)` dans le SPEC) : les autres modules n'ont pas accès à l'entité `Utilisateur` (AGENT.md, section 3.3).
- CU12 : `activer` et `changerMotDePasse`, listés dans `UtilisateurService` par le SPEC, sont restés dans `AuthService` (`/auth/activation`) et `MonCompteService`, où ils étaient déjà.
- CU12 : codes d'erreur ajoutés `COMPTE_NON_VERROUILLE` (409), `COMPTE_DEJA_ACTIVE` (409), `PERIMETRE_INTROUVABLE` (422), `ROLE_OBLIGATOIRE` (422). Désactiver un compte déjà désactivé, ou réactiver un compte actif, ne fait rien (200, sans journal).
- CU12 : un administrateur peut se désactiver lui-même ou se retirer son propre rôle ; rien ne l'en empêche pour l'instant (question ouverte).
- `GET /api/v1/roles` est ouverte aussi à `UTILISATEUR_GERER`, pour choisir le rôle d'une affectation (CU12) sans avoir `ROLE_GERER`.
- Codes d'erreur ajoutés pour CU16 : `CODE_ROLE_DEJA_UTILISE` (409), `ROLE_ATTRIBUE` (409), `PERMISSION_INCONNUE` (422). Le SPEC dit seulement « refus ».
- Dans les tests d'intégration `@Transactional`, le journal `REFUS_ACCES` (transaction séparée) ne voit pas l'école créée par le test : l'insertion échoue sur la clé étrangère, l'erreur est consignée et la réponse reste 403. Ce n'est pas le cas en fonctionnement réel.
- Codes d'erreur ajoutés : `AUCUNE_APPLICATION_AUTHENTIFICATION` (409, changement d'application sans application enregistrée) ; `COMPTE_VERROUILLE` (423) aussi dans « Mon compte », pendant un verrouillage. Un code TOTP faux dans « Mon compte » compte dans les échecs, comme le mot de passe actuel faux.
- `PUT /moi/mot-de-passe` et la confirmation de l'application répondent 204 (rien à renvoyer) ; `fermeture-des-autres` renvoie le nombre de sessions fermées.
- Une session fermée depuis « Mon compte » est journalisée `SESSION_FERMEE` ; un mot de passe actuel ou un code faux est journalisé `CONNEXION_ECHOUEE`, avec « (Mon compte) » dans le résumé.
- Toutes les routes du module partagent le tag OpenAPI « M1 – Sécurité et accès » (AGENT.md, section 5.1) : `AuthController` utilisait « Authentification ».

### Console de la plateforme (décision 0054)

Avec `DELIBERA_URL_CONSOLE` (`https://admin.delibera.space`), `AuthServiceImpl` refuse d'ouvrir ou de renouveler une session **web** d'un compte de la plateforme si l'en-tête `Origin` n'est pas la console (`CONSOLE_REQUISE`, 403). Il refuse aussi, depuis la console, tout autre compte (`CONSOLE_RESERVEE`, 403). Le contrôle vient après le mot de passe ; le mobile n'est pas concerné.
