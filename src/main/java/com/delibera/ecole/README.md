# M2 – Écoles clientes

## Rôle
Gère les écoles clientes de la plateforme : création, suspension, réactivation, réglages (CU15). L'école est la racine de l'isolation des données (BNF12) : toutes les tables d'école y font référence par `ecole_id`.

Spécification : [`SPEC.md`](SPEC.md).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Modèle de l'école et lecture de son état (active, double authentification) pour M1 | CU15, CU00 | Terminée | feature/ecole-modele |
| Créer, suspendre, réactiver une école ; console de la plateforme | CU15 | Terminée | feature/ecole-gestion |
| Paramétrer son école | — | Terminée | feature/ecole-parametres |
| Logo de l'école : dépôt, lecture, retrait (école et console) ; PDF et e-mails | CU15 | Terminée (décision 0034) | feature/ecole-logo |

## Routes de l'API
Console : réservée à l'administrateur de la plateforme (`ECOLE_GERER`) ; un compte d'école reçoit 403.

| Verbe | Route | Réponse |
| --- | --- | --- |
| GET | `/api/v1/ecoles` | page d'écoles (tri par défaut : code), chacune avec `comptes` (`actifs`, `enAttenteActivation`, `desactives`, `total`), lus en une seule requête pour toute la page |
| POST | `/api/v1/ecoles` | 201 + `Location` ; école active et premier administrateur (lien d'activation de 72 h) ; 409 `CODE_ECOLE_DEJA_UTILISE`, `EMAIL_DEJA_UTILISE` ; 422 `FUSEAU_HORAIRE_INVALIDE`, `SIGLE_INVALIDE` ; 400 sigle manquant |
| GET, PATCH | `/api/v1/ecoles/{id}` | école ; PATCH : nom, fuseau, double authentification (champ absent : inchangé) |
| POST | `/api/v1/ecoles/{id}/suspension` | `{ motif }` ; 422 `MOTIF_OBLIGATOIRE` ; sessions de l'école fermées |
| POST | `/api/v1/ecoles/{id}/reactivation` | école active |
| GET | `/api/v1/ecoles/{id}/fiche` | `FicheEcole` : informations, administrateur initial, utilisation, historique `ECOLE_*` |
| PUT | `/api/v1/ecoles/{id}/code` | `ECOLE_GERER` : corrige une fois un ancien code qui ne peut pas servir d'adresse (`codeACorriger`, décision 0053) ; 409 `CODE_ECOLE_DEJA_UTILISE`, 422 `CODE_ECOLE_NON_MODIFIABLE`, `CODE_ECOLE_INVALIDE`, `CODE_ECOLE_RESERVE` ; journalisé (`ECOLE_MODIFIEE`) |
| GET | `/api/v1/vitrine/ecoles/{code}` et `/{code}/logo` | **public, sans jeton** : nom, sigle et présence du logo (puis le logo) d'une école active, pour la page de connexion de son adresse `<code>.delibera.space` (décision 0053) ; 404 sinon |
| GET | `/api/v1/ecoles/courante` | tout compte d'école (403 pour la plateforme) : code, nom, sigle, fuseau, double authentification, `logo` (un logo est déposé, décision 0034) ; avec `PARAM_GERER`, `nombreComptesActifs` |
| PATCH | `/api/v1/ecoles/courante` | `PARAM_GERER` : nom, sigle, fuseau, double authentification de l'école du jeton (champ absent : inchangé) ; 422 `NOM_OBLIGATOIRE`, `SIGLE_INVALIDE`, `FUSEAU_HORAIRE_INVALIDE` |
| GET, PUT, DELETE | `/api/v1/ecoles/courante/logo` | GET : tout compte de l'école, logo avec son type (404 sans logo) ; PUT (multipart `fichier`) et DELETE : `PARAM_GERER` ; 422 `LOGO_FORMAT_INVALIDE`, `LOGO_TROP_VOLUMINEUX` (décisions 0034 et 0052) |
| GET, PUT, DELETE | `/api/v1/ecoles/{id}/logo` | `ECOLE_GERER` : même chose depuis la console |
| GET | `/api/v1/plateforme/utilisation?mois=6` | `UtilisationPlateforme` : écoles par statut, comptes et connexions par mois (1 à 24 mois, sinon 422 `NOMBRE_DE_MOIS_INVALIDE`) |

## Modèle
- **`Ecole`** (`domaine`) hérite de `EntiteBase`, **pas** de `EntiteEcole` : c'est la racine de l'isolation, donc le filtre `filtreEcole` ne s'y applique pas.
  - `code` (unique, non modifiable), `nom`, `sigle` (2 à 12 caractères), `statut`, `dateAdhesion`, `doubleAuthentification`, `fuseauHoraire` (identifiant IANA, vérifié à la création).
  - `activer()`, `suspendre(motif)`, `estActive()`.
  - `modifier(nom, fuseau, doubleAuthentification)` (console) et `parametrer(nom, sigle, fuseau, doubleAuthentification)` (administrateur de l'école) ; nom obligatoire (`NOM_OBLIGATOIRE`), sigle de 2 à 12 caractères (`SIGLE_INVALIDE`), fuseau IANA (`FUSEAU_HORAIRE_INVALIDE`).
  - Logo : en base (`LogoEcole`, table `logo_ecole`) et non dans le stockage des documents, qui dépend de M2 (décision 0034).
- **`StatutEcole`** : `ACTIVE`, `SUSPENDUE`.
- **Table `ecole`** (migration `V1__creer_table_ecole.sql`, première migration métier) : séquence `ecole_seq` (pas de 50) ; contraintes `uk_ecole_code`, `ck_ecole_statut`, `ck_ecole_sigle`.
- **`EcoleRepository`** (`repository`) : réservé au module ; `existsByCode`, `countByStatut`.

## Interface de service
`EcoleService` (`service`), appelée par M1 :

| Méthode | Résultat |
| --- | --- |
| `boolean estActive(Long ecoleId)` | `false` si l'école est suspendue, inconnue ou `null` (refus par défaut) |
| `boolean exigeDoubleAuthentification(Long ecoleId)` | Réglage de l'école ; `RessourceIntrouvableException` si elle est inconnue |

Ces méthodes ne sont exposées par aucune route : elles n'ont pas de `@PreAuthorize` (M1 les appelle pendant la connexion, avant l'authentification).

`GestionEcolesService` (CU15, `@PreAuthorize("hasAuthority('ECOLE_GERER')")`) : `creer`, `lister`, `lire`, `modifier`, `suspendre`, `reactiver`, `fiche`, `utilisationPlateforme`. `EcoleCouranteService` (« Paramétrer son école ») : `lire()` (`isAuthenticated()`) et `parametrer(nom, sigle, fuseau, doubleAuthentification)` (`PARAM_GERER`), toujours sur l'école du jeton (`ContexteEcole`).

Toute `EcoleReponse` (liste, lecture, création, modification, suspension, réactivation, et `ecole` de la fiche) porte `comptes` : des nombres seulement (BNF13), la colonne « Comptes » de la console. La liste les lit pour toutes les écoles avec `ComptesEcoles.comptesParEcole()` ; une route sur une seule école les lit avec `ComptesEcoles.comptes(id)`.

`GestionEcolesService` est séparée d'`EcoleService` : M1 dépend d'`EcoleService`, et `GestionEcolesService` dépend de M1 (`ComptesEcoles`) et de M9 (`StatistiquesAudit`) ; les séparer évite un cycle entre beans. Les vues sont des `record` de `VuesEcole`.

## Règles métier appliquées
- Une école est créée active (CU15), avec son premier administrateur : rôle prédéfini « Administrateur d'école » sur toute l'école, dès le jour d'adhésion, et lien d'activation de 72 h. L'adresse est vérifiée avant de créer l'école : si elle est prise, rien n'est créé.
- Code mis en majuscules, unique sur la plateforme. Fuseau par défaut `Africa/Douala` (décision du 08/12/2026). Date d'adhésion : le jour courant dans le fuseau de l'école.
- Suspension : sessions ouvertes et jetons d'étape de tous les comptes de l'école révoqués aussitôt ; A8 refuse ensuite toute requête de l'école. Suspendre une école déjà suspendue, ou réactiver une école active, ne fait rien.
- Paramétrer son école : seul l'administrateur d'école (`PARAM_GERER`) modifie ; code et statut restent à la plateforme. Activer la double authentification ne ferme pas les sessions : le code est demandé à la connexion suivante (M1 lit le réglage à chaque connexion). `nombreComptesActifs` compte les comptes non désactivés, activés ou non.
- Console : des volumes seulement (BNF13). Délibérations par statut (`VolumesDeliberations`, M7) et octets des PV stockés (`VolumesDocuments`, M8), lus par des requêtes groupées natives : la plateforme n'a pas d'école et le filtre d'isolation ne lui montrerait rien. `sourcesEnAttente` est désormais vide (le champ reste pour les clients). Le tableau de bord compte les délibérations non clôturées. Pas de suppression définitive d'une école.
- Suspension : motif obligatoire (CU15). Le motif ira au journal d'audit (M9), pas dans la table.
- Une école suspendue ou inconnue n'est pas active : M1 refuse la connexion de ses utilisateurs.

## Codes d'erreur
| Code | Statut HTTP | Situation |
| --- | --- | --- |
| `MOTIF_OBLIGATOIRE` | 422 | Suspension sans motif |
| `CODE_ECOLE_DEJA_UTILISE` | 409 | Code déjà pris |
| `EMAIL_DEJA_UTILISE` | 409 | Adresse de l'administrateur déjà prise (M1) |
| `FUSEAU_HORAIRE_INVALIDE` | 422 | Fuseau inconnu |
| `SIGLE_INVALIDE`, `NOM_OBLIGATOIRE` | 422 | Sigle hors 2 à 12 caractères, nom vide |
| `NOMBRE_DE_MOIS_INVALIDE` | 422 | Tableau de bord : hors 1 à 24 mois |
| `RESSOURCE_INTROUVABLE` | 404 | École inconnue |

## Journal d'audit
`ECOLE_CREEE` (état de l'école), `ECOLE_MODIFIEE` (avant et après ; aussi pour les réglages de l'administrateur d'école, au journal de l'école, résumé « réglages de l'école »), `ECOLE_SUSPENDUE` (motif, sessions fermées), `ECOLE_REACTIVEE`, sur l'entité `Ecole`, sans école dans le journal (auteur : administrateur de la plateforme). La création de l'administrateur initial (`COMPTE_CREE`, `ROLE_AFFECTE`) va au journal de la nouvelle école.

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `EcoleTest` | École créée active ; suspension avec motif ; motif absent ou vide refusé ; réactivation ; fuseau horaire inconnu refusé |
| `EcoleServiceImplTest` | `estActive` (active, suspendue, inconnue, `null`) ; `exigeDoubleAuthentification` (réglage, école inconnue) |
| `GestionEcolesServiceImplTest` | Création avec administrateur, fuseau par défaut, date dans le fuseau de l'école, code ou adresse déjà pris (rien n'est créé), fuseau inconnu, modification journalisée seulement si elle change quelque chose, suspension (motif, sessions), réactivation, comptes de chaque école dans la liste (une seule lecture) et dans une école seule, tableau de bord par mois |
| `ControleLogoTest` | petit PNG accepté tel quel, de toutes proportions ; grand PNG réduit à 512 px sans déformation ; JPEG converti en PNG ; trop gros, tronqué, autre format refusés ; PNG immense refusé sans décodage ; SVG nettoyé (scripts, `on*`, styles, images, liens, `foreignObject`, `url()` et `<use>` externes) et rendu ; SVG non carré accepté, SVG sans dimensions ou avec DTD (XXE) refusé ; rendu PNG dans un cadre, proportions gardées ; nom de fichier sans chemin |
| `LogoEcoleIntegrationTest` (Testcontainers) | Dépôt, lecture par tout compte, en-têtes (type, `nosniff`, cache privé, politique stricte pour le SVG), retrait ; journal sans contenu ; refus qui garde l'ancien logo ; 401, 403 sans `PARAM_GERER` ou pour la plateforme ; console : dépôt, lecture, `logo` dans la liste et la fiche, retrait, 404 |
| `EcoleIntegrationTest` (Testcontainers) | CU15 de bout en bout : 401, 403 pour un compte d'école, création (administrateur, lien d'activation, fiche, comptes de l'école et de la liste), code et adresse déjà pris, sigle manquant (400), fuseau inconnu, suspension qui coupe la session et garde les données, réactivation, historique, modification journalisée, tableau de bord sans identité ni donnée académique ; paramétrage : lecture par tout compte de l'école, nombre de comptes réservé à `PARAM_GERER`, 403 pour la plateforme et sans `PARAM_GERER`, sigle et double authentification modifiés sans fermer la session, `ECOLE_MODIFIEE`, code et statut hors d'atteinte, réglages invalides |

## Écarts avec le SPEC.md
- [Proposition] de M2 validées telles qu'écrites par l'utilisateur le 08/12/2026.
- Logo (décision 0034) : en base et non dans le stockage des documents ; retrait par `DELETE` (le SPEC ne prévoyait que le remplacement) ; e-mails avec le logo en PNG.
- Les méthodes de CU15 sont dans `GestionEcolesService`, pas dans `EcoleService` (cycle entre beans, voir plus haut). Elles renvoient des vues (`VuesEcole`), pas l'entité `Ecole`.
- Délibérations et documents de la console branchés sur M7 et M8 (29/12/2026). Le logo est fait (décision 0034).
- Fiche : « connexions réussies sur 30 jours ou depuis la suspension » est réduit à « sur 30 jours ».
- `FUSEAU_HORAIRE_INVALIDE`, `SIGLE_INVALIDE`, `NOM_OBLIGATOIRE` et `NOMBRE_DE_MOIS_INVALIDE` sont ajoutés (le SPEC ne nomme pas ces refus).
- `EcoleService` ne contient que la lecture de l'état. `estActive` reprend la signature proposée ; `exigeDoubleAuthentification` est ajoutée pour répondre au besoin de M1 (« double authentification exigée », `securite/SPEC.md`, Dépendances). L'interface du SPEC est une **[Proposition]** de M2, non encore validée.
- Fuseau horaire : `Africa/Douala` par défaut à la création (question ouverte n° 2, décidée le 08/12/2026).
