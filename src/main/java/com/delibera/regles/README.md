# M4 – Règles et paramètres

## Rôle
Saisie et versionnement des règles de passage, conditions et seuils limites compris (CU02, BF04), et des jeux de paramètres de délibération (CU13, BF17). Choix de la règle et du jeu applicables à un étudiant (algorithme A2) et moteur d'évaluation des conditions, appelé plus tard par M6.

Spécification : [`SPEC.md`](SPEC.md). Décision : [`docs/decisions/0007`](../../../../../../docs/decisions/0007-regles-statut-version-et-resolution.md).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Règles de passage, versions, activation ; jeux de paramètres ; A2 ; moteur d'évaluation | CU02, CU13, A2 | Terminée | feature/regles-parametres |

## Routes de l'API
401 sans jeton ; 403 sans la permission ou hors du périmètre (A8). Toutes les erreurs suivent `ProblemDetail` avec un champ `code`.

| Verbe | Route | Permission | Réponse | Erreurs |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/regles-passage` (paginé), `/{id}`, `/{code}/versions` | `REGLE_GERER` ou `DOSSIER_CONSULTER` | 200 | 404 |
| POST | `/api/v1/regles-passage` | `REGLE_GERER` | 201 + `Location` (brouillon v1) | 400, 404, 409 `CODE_REGLE_DEJA_UTILISE`, 422 (conditions, portée) |
| PUT | `/api/v1/regles-passage/{id}` | `REGLE_GERER` | 200 | 404, 409 `REGLE_NON_MODIFIABLE`, 422 |
| POST | `/api/v1/regles-passage/{id}/nouvelle-version` | `REGLE_GERER` | 201 (brouillon) | 404, 409 `BROUILLON_EXISTANT`, 422 |
| POST | `/api/v1/regles-passage/{id}/activation` | `REGLE_GERER` | 200 | 404, 409 `REGLE_NON_ACTIVABLE` |
| GET | `/api/v1/parametres-deliberation` (paginé), `/{id}` | `PARAM_GERER` | 200 | 404 |
| GET | `/api/v1/parametres-deliberation/applicable?anneeId=&niveauId=` | `PARAM_GERER` ou `PREDELIB_LANCER` | 200 | 404, 422 `AUCUN_PARAMETRE_ACTIF` |
| POST | `/api/v1/parametres-deliberation` | `PARAM_GERER` | 201 + `Location` | 400, 404, 409 `PORTEE_DEJA_COUVERTE`, 422 `PORTEE_INVALIDE`, `NOTE_ELIMINATOIRE_INVALIDE` |
| PUT | `/api/v1/parametres-deliberation/{id}` | `PARAM_GERER` | 200 | 404, 409 `PARAMETRES_NON_MODIFIABLES`, 422 |
| POST | `/api/v1/parametres-deliberation/{id}/nouvelle-version` | `PARAM_GERER` | 201 | 404, 409 `BROUILLON_EXISTANT`, 422 |
| POST | `/api/v1/parametres-deliberation/{id}/activation` | `PARAM_GERER` | 200 | 404, 409 `PARAMETRES_NON_ACTIVABLES` |

## Modèle
Migration `V9__creer_tables_regles_parametres.sql`. Toutes les entités héritent de `EntiteEcole` ; les clés étrangères vers M3 sont composées `(id, ecole_id)`.

- **`ReglePassage`** : `code` (majuscules), `libelle`, `version`, `statut` (`StatutVersion`), `dateEffet`, `dateActivation`, `combinaison` (`ET`/`OU`) ; niveau de départ, filière et spécialité éventuelles ; conditions (composition, triées par `ordre`). `evaluer(ctx)`, `getPrecision()` (1 général, 2 filière, 3 spécialité), `reviser`, `nouvelleVersion`, `activer`, `archiver`. Code et portée ne changent que sur le brouillon de la version 1.
- **`ConditionRegle`** : `ordre`, `variable`, `operateur`, `valeur`, `derogeable`, `seuilLimite`, niveau visé (`DETTE_NIVEAU`), UE exigée (`UE_VALIDEE`). `valeurObservee`, `estSatisfaite`, `atteintSeuilLimite`.
- **`ParametreDeliberation`** : année, cycle ou niveau éventuel (la portée `ECOLE`/`CYCLE`/`NIVEAU` en est déduite, non stockée), `version`, `statut`, les dix réglages (`Reglages`). `plusPrecis(actifs, niveau)` (A2), `couvre(niveau)`.
- **Valeurs** : `ContexteEvaluation`, `ResultatEvaluation`, `Reglages`.
- **Énumérations** : `StatutVersion`, `VariableRegle` et `OperateurComparaison` (patron Stratégie : chaque valeur sait lire ou comparer), `OperateurLogique` (Interpréteur), `ModeRattrapage`, `ModeMoyenne`, `CombinaisonCC`, `TraitementAbsence`, `PorteeParametres`.
- **Contraintes en base** : un statut cohérent avec la date d'activation ; seuil limite seulement si dérogeable ; niveau ou UE selon la variable ; notes entre 0 et 20, éliminatoire < validation ; index uniques partiels (une règle active par portée, un brouillon par code ; un jeu actif et un brouillon par portée et par année).

## Règles métier appliquées
- Aucune valeur de règle dans le code (BNF02) : seuils, crédits et notes viennent de la base.
- Opérateurs : l'égalité exacte au seuil satisfait `>=` (T01). Une valeur absente ne satisfait aucune condition.
- Seuil limite : seulement sur une condition dérogeable (OCL §4.2.7) ; strictement en deçà de la valeur pour `>=`/`>`, au-delà pour `<=`/`<`, différent pour `=`/`≠`. Exemple : crédits `>=` 45, seuil 42 : 42 crédits ouvrent la délibération, 41 non.
- Dérogeable sans seuil limite : aucune marge (T02).
- Portée : la filière couvre le niveau, la spécialité appartient à la filière (M3).
- Une règle active ne se modifie jamais : nouvelle version, l'ancienne est archivée à l'activation de la nouvelle et reste consultable (T09). Un jeu actif se modifie tant qu'aucune délibération ne l'a figé (M7).
- A2 : règle de la spécialité, sinon de la filière, sinon générale ; sinon aucune (dossier bloqué). Jeu du niveau, sinon du cycle, sinon de l'école ; sinon `AUCUN_PARAMETRE_ACTIF`.
- Périmètre (A8) : `REGLE_GERER` est vérifiée sur le cycle et le niveau de la règle.
- Isolation : filtre `EntiteEcole` (BNF12) ; un identifiant d'une autre école donne 404.

## Codes d'erreur
| Code | Statut HTTP | Situation |
| --- | --- | --- |
| `CODE_REGLE_DEJA_UTILISE` | 409 | Code déjà pris dans l'école |
| `BROUILLON_EXISTANT` | 409 | Un brouillon existe déjà pour ce code ou cette portée |
| `REGLE_NON_MODIFIABLE`, `REGLE_NON_ACTIVABLE` | 409 | Règle active ou archivée |
| `PARAMETRES_NON_MODIFIABLES`, `PARAMETRES_NON_ACTIVABLES` | 409 | Jeu archivé ou figé, ou déjà actif |
| `PORTEE_DEJA_COUVERTE` | 409 | Un jeu existe déjà pour cette portée et cette année |
| `CONDITIONS_OBLIGATOIRES`, `CONDITION_INCOMPLETE`, `SEUIL_LIMITE_SANS_DEROGATION`, `SEUIL_LIMITE_INVALIDE` | 422 | Conditions incohérentes |
| `FILIERE_NE_COUVRE_PAS_NIVEAU`, `SPECIALITE_HORS_FILIERE`, `PORTEE_INVALIDE` | 422 | Portée incohérente |
| `NOTE_ELIMINATOIRE_INVALIDE` | 422 | Note éliminatoire ≥ note de validation |
| `AUCUN_PARAMETRE_ACTIF` | 422 | Aucun jeu actif ne couvre ce niveau pour cette année |
| `RESSOURCE_INTROUVABLE` | 404 | Objet inconnu dans l'école |
| `ACCES_REFUSE` | 403 | Permission absente ou hors périmètre |

## Journal d'audit
Avec l'état avant et après (BNF03) : `REGLE_CREEE`, `REGLE_MODIFIEE`, `REGLE_NOUVELLE_VERSION`, `REGLE_ACTIVEE`, `REGLE_ARCHIVEE`, `PARAMETRES_CREES`, `PARAMETRES_MODIFIES`, `PARAMETRES_NOUVELLE_VERSION`, `PARAMETRES_ACTIVES`, `PARAMETRES_ARCHIVES`.

## Interfaces de service
| Interface | Méthodes | Appelant |
| --- | --- | --- |
| `ResolutionService` | `parametresApplicables(anneeId, niveauId)`, `regleApplicable(niveauId, filiereId, specialiteId)` | M6 (à venir), route `/applicable` |
| `RegleService` | `lister`, `lire`, `versions`, `creer`, `modifier`, `nouvelleVersion`, `activer` | Routes `/regles-passage` |
| `ParametreService` | `lister`, `lire`, `applicable`, `creer`, `modifier`, `nouvelleVersion`, `activer` | Routes `/parametres-deliberation` |

M3 : `ReferentielService` gagne `anneeParId`, `cycleParId`, `niveauParId`, `filiereParId`, `specialiteParId`, `ueParId` (404 si inconnu) et `niveaux()`.

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `MoteurReglesTest` | Chaque opérateur (égalité au seuil comprise), valeur absente, chaque variable, seuil limite 42/41 pour `>=` 45, dérogeable sans seuil, ET et OU avec la liste des échecs |
| `ReglePassageTest` | Validations des conditions et de la portée, précision, révision d'un brouillon par rang, règle active non modifiable, nouvelle version (T09) |
| `ParametreDeliberationTest` | Note éliminatoire, portée, A2 niveau > cycle > école, jeu actif figé ou non, nouvelle version |
| `RegleServiceImplTest`, `ParametreServiceImplTest`, `ResolutionServiceImplTest` | Services : normalisation, A8, archivage avant activation, versions, `niveauxAppliques`, A2 spécialité > filière > général, `AUCUN_PARAMETRE_ACTIF` |
| `ReglesParametresIntegrationTest` | PostgreSQL : 401, 403, lecture seule de `DOSSIER_CONSULTER`, cycle de vie complet d'une règle et d'un jeu, codes d'erreur, A2 de bout en bout, `/applicable`, journal, isolation SJI/SJM |

## Écarts avec le SPEC.md
Voir la décision 0007 : statut à trois valeurs au lieu de `active`, routes `PUT` et champs du front-office, signatures simplifiées de `ResolutionService`. Le champ `deliberations` compte les délibérations qui figent la version.
