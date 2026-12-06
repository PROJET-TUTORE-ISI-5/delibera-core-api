# M2 – Écoles clientes

## Rôle
Gère les écoles clientes de la plateforme : création, suspension, réactivation, réglages (CU15). L'école est la racine de l'isolation des données (BNF12) : toutes les tables d'école y font référence par `ecole_id`.

Spécification : [`SPEC.md`](SPEC.md).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Modèle de l'école et lecture de son état (active, double authentification) pour M1 | CU15, CU00 | Terminée (sans test d'intégration) | feature/ecole-modele |
| Créer, suspendre, réactiver une école ; console de la plateforme | CU15 | À faire | — |
| Paramétrer son école | — | À faire | — |

## Routes de l'API
Aucune pour l'instant.

## Modèle
- **`Ecole`** (`domaine`) hérite de `EntiteBase`, **pas** de `EntiteEcole` : c'est la racine de l'isolation, donc le filtre `filtreEcole` ne s'y applique pas.
  - `code` (unique, non modifiable), `nom`, `sigle` (2 à 12 caractères), `statut`, `dateAdhesion`, `doubleAuthentification`, `fuseauHoraire` (identifiant IANA, vérifié à la création).
  - `activer()`, `suspendre(motif)`, `estActive()`.
  - `cheminLogo`, `parametrer(...)` et `changerLogo(...)` (marqués **[Proposition]** dans le SPEC) ne sont pas encore codés.
- **`StatutEcole`** : `ACTIVE`, `SUSPENDUE`.
- **Table `ecole`** (migration `V1__creer_table_ecole.sql`, première migration métier) : séquence `ecole_seq` (pas de 50) ; contraintes `uk_ecole_code`, `ck_ecole_statut`, `ck_ecole_sigle`.
- **`EcoleRepository`** (`repository`) : réservé au module.

## Interface de service
`EcoleService` (`service`), appelée par M1 :

| Méthode | Résultat |
| --- | --- |
| `boolean estActive(Long ecoleId)` | `false` si l'école est suspendue, inconnue ou `null` (refus par défaut) |
| `boolean exigeDoubleAuthentification(Long ecoleId)` | Réglage de l'école ; `RessourceIntrouvableException` si elle est inconnue |

Ces méthodes ne sont exposées par aucune route : elles n'ont pas de `@PreAuthorize` (M1 les appelle pendant la connexion, avant l'authentification).

## Règles métier appliquées
- Une école est créée active (CU15).
- Suspension : motif obligatoire (CU15). Le motif ira au journal d'audit (M9), pas dans la table.
- Une école suspendue ou inconnue n'est pas active : M1 refuse la connexion de ses utilisateurs.

## Codes d'erreur
| Code | Statut HTTP | Situation |
| --- | --- | --- |
| `MOTIF_OBLIGATOIRE` | 422 | Suspension sans motif |
| `RESSOURCE_INTROUVABLE` | 404 | École inconnue (`exigeDoubleAuthentification`) |

## Journal d'audit
Rien pour l'instant : `ECOLE_CREEE`, `ECOLE_MODIFIEE`, `ECOLE_SUSPENDUE` et `ECOLE_REACTIVEE` viendront avec CU15.

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `EcoleTest` | École créée active ; suspension avec motif ; motif absent ou vide refusé ; réactivation ; fuseau horaire inconnu refusé |
| `EcoleServiceImplTest` | `estActive` (active, suspendue, inconnue, `null`) ; `exigeDoubleAuthentification` (réglage, école inconnue) |

**Pas de test d'intégration dans cette branche** (Docker indisponible). La migration et sa validation par Hibernate (`ddl-auto: validate`) n'ont donc pas été vérifiées sur PostgreSQL. À ajouter : `EcoleIntegrationTest` (migration, unicité du code, contraintes).

## Écarts avec le SPEC.md
- `EcoleService` ne contient que la lecture de l'état. `estActive` reprend la signature proposée ; `exigeDoubleAuthentification` est ajoutée pour répondre au besoin de M1 (« double authentification exigée », `securite/SPEC.md`, Dépendances). L'interface du SPEC est une **[Proposition]** de M2, non encore validée.
- Fuseau horaire : la valeur par défaut (question ouverte n° 2) n'est pas fixée ; le fuseau est obligatoire.
