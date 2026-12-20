# M3 – Référentiel et maquettes

## Rôle
Décrit l'organisation académique propre à chaque école (CU01, BF01 à BF03) : années académiques, semestres et sessions d'évaluation ; cycles, niveaux et chaîne des niveaux suivants ; filières, spécialités et classes ; catalogue des UE et des EC ; maquette de chaque année.

Spécification : [`SPEC.md`](SPEC.md).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Cycles et niveaux (tables, CRUD, chaîne des suivants, `ReferentielService` pour M1) | CU01, BF02 | Terminée | feature/referentiel-cycles-niveaux |
| Années, semestres, sessions, filières, spécialités, classes, UE, EC, maquettes ; journal du référentiel | CU01, BF01 à BF03 | Terminée | feature/referentiel-academique |

## Routes de l'API
Lecture : tout utilisateur authentifié de l'école (401 sans jeton). Écriture : `REFERENTIEL_GERER` (403 sinon). Toutes les erreurs suivent `ProblemDetail` avec un champ `code`.

| Verbe | Route | Réponse | Erreurs métier |
| --- | --- | --- | --- |
| GET | `/api/v1/cycles`, `/cycles/{id}` | 200 | 404 |
| POST, PUT | `/api/v1/cycles`, `/cycles/{id}` | 201 + `Location`, 200 | 404, 409 `CODE_CYCLE_DEJA_UTILISE` |
| GET | `/api/v1/niveaux?cycleId=`, `/niveaux/{id}` | 200 | 404 |
| POST, PUT | `/api/v1/niveaux`, `/niveaux/{id}` | 201, 200 | 404, 409 `CODE_NIVEAU_DEJA_UTILISE`, `NIVEAU_DEJA_PRECEDE`, 422 `CHAINE_NIVEAUX_EN_BOUCLE` |
| GET | `/api/v1/annees-academiques`, `/{id}` | 200 | 404 |
| POST | `/api/v1/annees-academiques` | 201 (statut `EN_PREPARATION`) | 409 `CODE_ANNEE_DEJA_UTILISE`, 422 `DATES_INVALIDES` |
| POST | `/api/v1/annees-academiques/{id}/ouverture`, `/cloture`, `/archivage` | 200 | 404, 422 `TRANSITION_ANNEE_INVALIDE` |
| GET, POST | `/api/v1/annees-academiques/{id}/semestres` | 200, 201 | 404, 409 `RANG_SEMESTRE_DEJA_UTILISE`, 422 `ANNEE_NON_MODIFIABLE`, `RANG_INVALIDE` |
| GET, POST | `/api/v1/annees-academiques/{id}/sessions-evaluation` | 200, 201 | 404, 409 `SESSION_DEJA_DEFINIE`, 422 `ANNEE_NON_MODIFIABLE`, `DATES_INVALIDES` |
| GET | `/api/v1/filieres?cycleId=`, `/filieres/{id}` | 200 (avec cycle et niveaux) | 404 |
| POST | `/api/v1/filieres` | 201 | 404, 409 `CODE_FILIERE_DEJA_UTILISE`, 422 `NIVEAUX_OBLIGATOIRES`, `NIVEAU_HORS_CYCLE` |
| PUT | `/api/v1/filieres/{id}` (code, libellé) | 200 | 404, 409 |
| PUT | `/api/v1/filieres/{id}/niveaux` | 200 | 404, 409 `NIVEAU_UTILISE`, 422 `NIVEAUX_OBLIGATOIRES`, `NIVEAU_HORS_CYCLE` |
| GET, POST, PUT | `/api/v1/specialites?filiereId=`, `/specialites/{id}` | 200, 201, 200 | 404, 409 `CODE_SPECIALITE_DEJA_UTILISE` |
| GET | `/api/v1/classes?anneeId=&niveauId=`, `/classes/{id}` | 200 | 404 |
| POST, PUT | `/api/v1/classes`, `/classes/{id}` | 201, 200 | 404, 409 `LIBELLE_CLASSE_DEJA_UTILISE`, 422 `ANNEE_NON_MODIFIABLE`, `FILIERE_NE_COUVRE_PAS_NIVEAU`, `SPECIALITE_HORS_FILIERE` |
| GET, POST, PUT | `/api/v1/ues`, `/ues/{id}` ; `/api/v1/ecs`, `/ecs/{id}` | 200, 201, 200 | 404, 409 `CODE_UE_DEJA_UTILISE`, `CODE_EC_DEJA_UTILISE` |
| GET | `/api/v1/maquettes?anneeId=&niveauId=`, `/maquettes/{id}` | 200 (enseignements, types d'évaluation, crédits) | 404 |
| POST, PUT | `/api/v1/maquettes`, `/maquettes/{id}` | 201, 200 | 404, 409 `MAQUETTE_DEJA_DEFINIE`, 422 (voir règles) |
| DELETE | `/api/v1/maquettes/{id}` | 204 | 404, 422 `ANNEE_NON_MODIFIABLE` |

## Modèle
Toutes les entités héritent de `EntiteEcole` (filtre d'isolation). Tables : `V7__creer_tables_cycle_niveau.sql` (cycles, niveaux), `V8__creer_tables_referentiel_academique.sql` (le reste), `V16__creer_table_evaluation.sql` (évaluations, livrée avec le lot « notes » de M5). Comme en V7, chaque clé étrangère vers un objet de l'école est composée `(id, ecole_id)`, pour que la base refuse un lien entre deux écoles (OCL `memeEcole`) ; les tables d'association (`filiere_niveau`, `maquette_ue_filiere`, `maquette_ue_specialite`) ne relient que des objets lus à travers le filtre.

- **`AnneeAcademique`** : `code`, `dateDebut < dateFin`, `statut` (`EN_PREPARATION` → `OUVERTE` → `CLOTUREE` → `ARCHIVEE`). `ouvrir()`, `cloturer()`, `archiver()`, `estModifiable()`.
- **`Semestre`** (`rang` unique dans l'année) et **`SessionEvaluation`** (`NORMALE` ou `RATTRAPAGE`, une de chaque au plus par année).
- **`Cycle`**, **`Niveau`** : voir V7 ; relation « précéder » 0..1 / 0..1, sans boucle.
- **`Filiere`** : `code`, `libelle`, cycle (non modifiable), niveaux couverts (1..*, tous du cycle) ; `couvre(Niveau)`.
- **`Specialite`** : `code`, `libelle`, filière (non modifiable).
- **`Classe`** : `libelle` (unique dans l'année), année (non modifiable), niveau, filière qui couvre le niveau, spécialité éventuelle de la filière.
- **`UE`** (`codeUE`) et **`EC`** (`codeEC`) : catalogues de l'école, sans lien annuel figé.
- **`MaquetteUE`** : UE, niveau, semestre (donc année), `obligatoire`, filières (1..*) qui couvrent le niveau, spécialités éventuelles de ces filières, enseignements (composition). `getCredits()` = somme des crédits, **non stockée**. `estOuverteA(filiere, specialite)`. Une UE est programmée au plus une fois par niveau et par semestre.
- **`Enseignement`** : un EC (au plus une fois par maquette), `credits > 0`, types d'évaluation (1..*).
- **`TypeEvaluation`** : `nature` (`CC`, `TP`, `SN`, `RAT`, jamais déduite du libellé), `libelle` (unique dans l'enseignement), `pourcentage` (0 exclu à 100). `estRattrapage()`.
- **`Evaluation`** (décision 0010) : type d'évaluation, session, `libelle` (100 caractères, unique par type et par session), `dateEvaluation` facultative. Invariant `sessionCoherente` : session de l'année de la maquette, rattrapage si et seulement si `RAT` (`EVALUATION_INCOHERENTE`). Créée par l'import des notes (M5) via `ReferentielService.evaluation(...)` ; aucune route.

## Interfaces de service
| Interface | Méthodes | Appelant |
| --- | --- | --- |
| `ReferentielService` | `cycle`, `niveau` → `Optional` de `CycleResume` / `NiveauResume` | M1 (périmètres) |
| `ReferentielService` | `anneeParCode`, `niveauParCode`, `niveauSuivant`, `filiereParCode`, `ueParCode`, `ecParCode`, `maquettes(anneeId, niveauId)`, `filiereCouvre`, `session(anneeId, type)` | M5, M6 (à venir) |
| `ReferentielService` | `anneeParId`, `cycleParId`, `niveauParId`, `filiereParId`, `specialiteParId`, `ueParId` (404 si inconnu), `niveaux()` | M4 |
| `ReferentielService` | `filieres()` (avec cycle et niveaux), `specialites()` (avec filière), `classes(anneeId)` (avec niveau, filière, spécialité) | M5 (rattachement des lignes importées) |
| `ReferentielService` | `semestres(anneeId)`, `ues()`, `ecs()`, `maquettes(anneeId)` (tous niveaux, enseignements chargés) ; `ajouter(UE)`, `ajouter(EC)` (409 `CODE_UE_DEJA_UTILISE`, `CODE_EC_DEJA_UTILISE`), `programmer(MaquetteUE)` (409 `MAQUETTE_DEJA_DEFINIE`) | M5 (import de la maquette) |
| `ReferentielService` | `annees()` (années de l'école, par date de début), `evaluationParId(id)` (saisie manuelle d'une note), `sessions(anneeId)` (liste, sans erreur), `evaluation(type, session, libelle, date)` (évaluation existante ou créée, invariant `sessionCoherente`, décision 0010) | M5 (import des notes et des acquis) |
| `AnneeAcademiqueService` | années, transitions, semestres, sessions | Routes `/annees-academiques` |
| `CycleService`, `NiveauService` | `lister`, `lire`, `creer`, `modifier` | Routes `/cycles`, `/niveaux` |
| `FiliereService` | filières, niveaux couverts, spécialités | Routes `/filieres`, `/specialites` |
| `ClasseService` | `lister`, `lire`, `creer`, `modifier` | Routes `/classes` |
| `CatalogueService` | UE et EC | Routes `/ues`, `/ecs` |
| `MaquetteService` | `lister`, `lire`, `creer`, `modifier`, `supprimer` | Routes `/maquettes` |

`ReferentielService` n'a pas de `@PreAuthorize` : aucune route ne l'expose. Les méthodes pour M5 et M6 renvoient des entités, comme l'écrit le SPEC : à appeler dans la transaction de l'appelant ; `maquettes` charge déjà filières, spécialités, enseignements et types d'évaluation. Les services de gestion renvoient des vues (`VuesReferentiel`), construites dans leur transaction.

## Règles métier appliquées
- Codes uniques dans l'école (clés d'import) : année, cycle, niveau, filière, spécialité, UE, EC.
- Une filière ne couvre que des niveaux de son cycle (`NIVEAU_HORS_CYCLE`), au moins un (`NIVEAUX_OBLIGATOIRES`). Un niveau encore relié à la filière par une classe ou une maquette ne peut pas être retiré (`NIVEAU_UTILISE`).
- Classe et maquette : la filière couvre le niveau (`FILIERE_NE_COUVRE_PAS_NIVEAU` ; exemple : Ing 1 ouvert à ISI), la spécialité appartient à la filière (`SPECIALITE_HORS_FILIERE`).
- Maquette : au moins une filière (`FILIERES_OBLIGATOIRES`) et un enseignement (`ENSEIGNEMENTS_OBLIGATOIRES`), un EC au plus une fois (`EC_EN_DOUBLE`), crédits positifs (`CREDITS_INVALIDES`), au moins un type d'évaluation (`TYPES_EVALUATION_OBLIGATOIRES`) aux libellés distincts (`LIBELLE_EVALUATION_EN_DOUBLE`), chaque pourcentage entre 0 exclu et 100 (`POURCENTAGE_INVALIDE`), CC + TP + SN = 100 hors rattrapage (`POURCENTAGES_INVALIDES`).
- Remplacer une maquette garde l'enseignement du même EC et le type d'évaluation du même libellé (mêmes identifiants), pour les notes à venir.
- Une année clôturée ou archivée ne change plus : semestres, sessions, classes et maquettes refusés (`ANNEE_NON_MODIFIABLE`). La maquette est propre à son année : la changer ne touche jamais les années passées.
- La chaîne des niveaux suivants ne forme pas de boucle (`CHAINE_NIVEAUX_EN_BOUCLE`).
- Isolation : `EntiteEcole` + filtre Hibernate (BNF12) + clés étrangères composées.
- La permission `REFERENTIEL_GERER` est relue en base à chaque requête (M1, A8).

## Codes d'erreur
| Code | Statut HTTP | Situation |
| --- | --- | --- |
| `CODE_*_DEJA_UTILISE` (`CYCLE`, `NIVEAU`, `ANNEE`, `FILIERE`, `SPECIALITE`, `UE`, `EC`) | 409 | Code déjà pris dans l'école |
| `NIVEAU_DEJA_PRECEDE` | 409 | Le niveau suivant a déjà un précédent |
| `RANG_SEMESTRE_DEJA_UTILISE`, `SESSION_DEJA_DEFINIE`, `LIBELLE_CLASSE_DEJA_UTILISE`, `MAQUETTE_DEJA_DEFINIE`, `NIVEAU_UTILISE` | 409 | Doublon ou niveau encore utilisé |
| `CHAINE_NIVEAUX_EN_BOUCLE`, `DATES_INVALIDES`, `TRANSITION_ANNEE_INVALIDE`, `ANNEE_NON_MODIFIABLE`, `RANG_INVALIDE` | 422 | Règle des niveaux ou des années |
| `NIVEAUX_OBLIGATOIRES`, `NIVEAU_HORS_CYCLE`, `FILIERE_NE_COUVRE_PAS_NIVEAU`, `SPECIALITE_HORS_FILIERE` | 422 | Règle des filières et des classes |
| `FILIERES_OBLIGATOIRES`, `ENSEIGNEMENTS_OBLIGATOIRES`, `EC_EN_DOUBLE`, `CREDITS_INVALIDES`, `TYPES_EVALUATION_OBLIGATOIRES`, `LIBELLE_EVALUATION_EN_DOUBLE`, `POURCENTAGE_INVALIDE`, `POURCENTAGES_INVALIDES` | 422 | Règle de la maquette |
| `RESSOURCE_INTROUVABLE` | 404 | Objet inconnu dans l'école (y compris celui d'une autre école) |
| `ACCES_REFUSE` | 403 | Permission absente |

## Journal d'audit
Actions `REFERENTIEL_<ENTITE>_<ACTION>` (proposition du SPEC validée le 08/12/2026), avec l'état avant et après :
- `<ENTITE>` : `ANNEE`, `SEMESTRE`, `SESSION`, `CYCLE`, `NIVEAU`, `FILIERE`, `SPECIALITE`, `CLASSE`, `UE`, `EC`, `MAQUETTE` ;
- `<ACTION>` : `CREATION`, `MODIFICATION` (seulement si quelque chose change), `SUPPRESSION` (maquette) et, pour une année, `OUVERTURE`, `CLOTURE`, `ARCHIVAGE`.

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `NiveauTest` | Niveau suivant d'un autre cycle ; refus d'être son propre suivant ; refus d'une boucle ; retrait du suivant |
| `ReferentielAcademiqueTest` | Cycle de vie d'une année, dates, filière hors cycle ou sans niveau, classe et spécialité |
| `MaquetteUETest` | Crédits dérivés, Ing 1 ouvert à ISI, 100 % hors rattrapage, EC en double, spécialité hors filière, `estOuverteA`, identifiants gardés au remplacement, année clôturée |
| `CycleServiceImplTest`, `NiveauServiceImplTest`, `ReferentielServiceImplTest` | Services des cycles et niveaux, résumés pour M1 |
| `ReferentielCyclesNiveauxIntegrationTest` | 401, 403, création/lecture, conflit de code, chaîne et boucle, isolation SJI/SJM, `ReferentielService` |
| `ReferentielAcademiqueIntegrationTest` | Exemple de SJI de bout en bout (PostgreSQL) : lecture et écriture selon la permission, filière hors cycle, classe et maquette d'Ing 1 ouvertes à ISI, pourcentages, EC en double, crédits, remplacement qui garde l'enseignement, maquette en double, suppression, cycle de vie de l'année et année figée, niveau encore utilisé, journal, isolation SJI/SJM, `ReferentielService` |

## Écarts avec le SPEC.md
- `Evaluation` est livrée avec le lot « notes » de M5 (décision 0010), sans route : elle naît de l'import des notes. `TypeEvaluation` et `SessionEvaluation` sont dans M3.
- Un seul niveau suivant par niveau (décision du 08/12/2026, question ouverte n° 2).
- Pas de `PUT` sur une année : le SPEC ne prévoit que création et transitions.
- Ajouts non écrits dans le SPEC, déduits de ses règles : une année clôturée ou archivée ne change plus (« un changement de maquette ne modifie jamais les années passées ») ; une session de chaque type par année (`session(anneeId, type)` n'en renvoie qu'une) ; libellé de classe unique dans l'année ; une UE programmée au plus une fois par niveau et par semestre ; libellé d'un type d'évaluation unique dans son enseignement ; un niveau utilisé ne quitte pas sa filière.
- Suppression d'une maquette : le refus « si des inscriptions existent » viendra avec M6 ; pour l'instant, seule l'année figée l'empêche.
- Le cycle d'une filière et la filière d'une spécialité ne changent pas après création.
