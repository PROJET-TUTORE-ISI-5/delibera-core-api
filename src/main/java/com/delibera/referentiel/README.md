# M3 – Référentiel et maquettes

## Rôle
Décrit l'organisation académique propre à chaque école (CU01, BF01 à BF03). Première livraison : cycles et niveaux uniquement, pour alimenter les périmètres d'affectation de rôles de M1 (décision 0002).

Spécification : [`SPEC.md`](SPEC.md).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Cycles et niveaux (tables, CRUD, chaîne des suivants, `ReferentielService` pour M1) | CU01, BF02 | Terminée | feature/referentiel-cycles-niveaux |
| Années, filières, spécialités, classes, UE, EC, maquettes | CU01, BF01, BF03 | À faire | — |

## Routes de l'API
| Verbe | Route | Permission | Réponse | Erreurs |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/cycles` | Authentifié | 200 page | 401, 403 |
| GET | `/api/v1/cycles/{id}` | Authentifié | 200 | 401, 403, 404 |
| POST | `/api/v1/cycles` | `REFERENTIEL_GERER` | 201 + `Location` | 400, 401, 403, 409 |
| PUT | `/api/v1/cycles/{id}` | `REFERENTIEL_GERER` | 200 | 400, 401, 403, 404, 409 |
| GET | `/api/v1/niveaux` | Authentifié | 200 page (`cycleId` optionnel) | 401, 403 |
| GET | `/api/v1/niveaux/{id}` | Authentifié | 200 | 401, 403, 404 |
| POST | `/api/v1/niveaux` | `REFERENTIEL_GERER` | 201 + `Location` | 400, 401, 403, 404, 409, 422 |
| PUT | `/api/v1/niveaux/{id}` | `REFERENTIEL_GERER` | 200 | 400, 401, 403, 404, 409, 422 |

## Modèle
- **`Cycle`** (`domaine`) : `code`, `libelle` ; hérite de `EntiteEcole`.
- **`Niveau`** (`domaine`) : `code`, `numero`, `libelle`, `diplomant`, cycle, niveau suivant (relation « précéder » 0..1 / 0..1, éventuellement d'un autre cycle).
- **Tables** `cycle` et `niveau` (migration `V7__creer_tables_cycle_niveau.sql`) : séquences `*_seq` (pas de 50), unicité `(ecole_id, code)`, FK composées `(id, ecole_id)` pour garantir la même école, `uk_niveau_suivant` (un précédent au plus), `ck_niveau_pas_son_propre_suivant`.

## Interface de service
| Interface | Méthodes | Appelant |
| --- | --- | --- |
| `ReferentielService` | `cycle(Long)`, `niveau(Long)` → `Optional` de `CycleResume` / `NiveauResume` | M1 (périmètres) |
| `CycleService` | `lister`, `lire`, `creer`, `modifier` | Routes `/cycles` |
| `NiveauService` | `lister(cycleId?)`, `lire`, `creer`, `modifier` | Routes `/niveaux` |

`ReferentielService` n'a pas de `@PreAuthorize` : aucune route ne l'expose.

## Règles métier appliquées
- Codes uniques dans l'école (BF02, clés d'import).
- Un niveau a au plus un précédent (`NIVEAU_DEJA_PRECEDE` / contrainte `uk_niveau_suivant`).
- La chaîne des niveaux suivants ne forme pas de boucle (`CHAINE_NIVEAUX_EN_BOUCLE`, proposition du SPEC validée le 05/12/2026).
- Isolation : `EntiteEcole` + filtre Hibernate (BNF12).
- Écriture protégée par `REFERENTIEL_GERER` (décision 0002). La permission est relue en base à chaque requête (M1, A8) : il faut un rôle qui l'accorde, affecté au compte. Les autorités posées dans un jeton sont ignorées.

## Codes d'erreur
| Code | Statut HTTP | Situation |
| --- | --- | --- |
| `CODE_CYCLE_DEJA_UTILISE` | 409 | Code de cycle déjà pris dans l'école |
| `CODE_NIVEAU_DEJA_UTILISE` | 409 | Code de niveau déjà pris dans l'école |
| `NIVEAU_DEJA_PRECEDE` | 409 | Le niveau suivant a déjà un précédent |
| `CHAINE_NIVEAUX_EN_BOUCLE` | 422 | La chaîne des suivants reviendrait sur elle-même |
| `RESSOURCE_INTROUVABLE` | 404 | Cycle ou niveau inconnu dans l'école |
| `ACCES_REFUSE` | 403 | Permission absente |

## Journal d'audit
Rien pour l'instant : `REFERENTIEL_CYCLE_*` et `REFERENTIEL_NIVEAU_*` seront branchés quand M9 (`feature/audit-journalisation`) sera livré.

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `NiveauTest` | Niveau suivant d'un autre cycle ; refus d'être son propre suivant ; refus d'une boucle ; retrait du suivant |
| `CycleServiceImplTest` | Liste, lecture, création, modification, code déjà utilisé |
| `NiveauServiceImplTest` | Filtre par cycle, code déjà utilisé, cycle inconnu, niveau déjà précédé, création |
| `ReferentielServiceImplTest` | Resumés pour M1, absents ou inconnus |
| `ReferentielCyclesNiveauxIntegrationTest` | 401, 403, création/lecture, conflit de code, chaîne et boucle, isolation SJI/SJM, `ReferentielService` |

**Pas de test d'intégration exécuté dans cet environnement** (Docker indisponible). La migration V2 et Hibernate (`ddl-auto: validate`) n'ont donc pas été vérifiées ici sur PostgreSQL.

## Écarts avec le SPEC.md
- Seuls cycles et niveaux sont livrés (décision 0002) ; le reste de CU01 suit.
- Contrôle des boucles dans la chaîne des niveaux suivants : proposition du SPEC, validée le 05/12/2026.
- Routes et services de gestion CU01 pour cycles/niveaux : propositions du SPEC, retenues pour cette branche.
