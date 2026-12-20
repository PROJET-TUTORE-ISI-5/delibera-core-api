# M7 – Délibération et jury

## Rôle
Délibération d'une année et d'un niveau : création, pré-délibération (calcul de chaque situation par M6, versions figées des paramètres et des règles), jury, décisions et relèvements, validation, publication, réclamations et réouverture. La plateforme propose, le jury décide.

Spécification : [`SPEC.md`](SPEC.md). Décisions : [`0017`](../../../../../../docs/decisions/0017-calcul-persistance-deliberation-et-dettes.md) (clé étrangère des situations, dettes), [`0018`](../../../../../../docs/decisions/0018-calcul-performance-pre-deliberation.md) (enregistrement par lots), [`0019`](../../../../../../docs/decisions/0019-deliberation-cycle-de-vie-et-acces.md) (séance, publication, décision en lot, clôture sans PV, une délibération par niveau, accès du jury), [`0020`](../../../../../../docs/decisions/0020-deliberation-jury-et-droits-de-jury.md) (jury, droits de jury dans A8, courriel de désignation).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Lot 1 : délibération, cycle de vie, pré-délibération (A1), versions figées, consultation des situations | CU04 | Terminée | feature/deliberation-pre-deliberation |
| Lot 2 : jury (`MembreJury`), droits de jury (A8, `permissionsJury`), ouverture de la séance, courriel de désignation | CU17 | Terminée | feature/deliberation-jury |
| Lot 3 : décisions du jury, décisions en lot, relèvements et recalcul | CU05, CU06 | À faire | |
| Lot 4 : validation, clôture, acquis, données du PV, publication, dettes antérieures | CU08 | À faire | |
| Lot 5 : réclamations et réouverture | CU14 | À faire | |

## Routes de l'API
| Verbe | Route | Permission |
| --- | --- | --- |
| GET | `/api/v1/deliberations?anneeId=&niveauId=&statut=` | Compte d'école (403 pour la plateforme) ; seules celles où l'utilisateur a `DOSSIER_CONSULTER` (rôle sur le niveau, ou membre du jury) sont listées |
| POST | `/api/v1/deliberations` (année, niveau) | `PREDELIB_LANCER` sur le niveau |
| GET | `/api/v1/deliberations/{id}` (avec le jury) | `DOSSIER_CONSULTER` sur le niveau, ou membre du jury |
| PUT | `/api/v1/deliberations/{id}/jury` (président, membres) | `JURY_CONSTITUER` sur le niveau |
| POST | `/api/v1/deliberations/{id}/seance` | Président du jury (`DELIB_VALIDER`) ou `PREDELIB_LANCER` sur le niveau |
| POST | `/api/v1/deliberations/{id}/pre-deliberation` | `PREDELIB_LANCER` sur le niveau |
| GET | `/api/v1/deliberations/{id}/situations?etat=` | `DOSSIER_CONSULTER` sur le niveau, ou membre du jury |

## Modèle
Migrations `V21__creer_table_deliberation.sql` et `V22__creer_table_membre_jury.sql`.
- **`Deliberation`** (`deliberation`, `EntiteEcole`) : année, niveau, `statut` (`StatutDeliberation`), jeu de paramètres figé, règles figées (`deliberation_regle`), dates de pré-délibération, de séance, de clôture et de publication, `verrou`. Une par année et par niveau (`uk_deliberation_annee_niveau`). Méthodes : `figer(parametres, regles)` (premier lancement seulement), `exigerLancable()`, `marquerPreDeliberee(date)`, `regleApplicable(filiere, specialite)` (A2 sur les règles figées), `estModifiable()`.
- **`MembreJury`** (`membre_jury`) : délibération, compte désigné (`utilisateurId`, M1), `qualite` (`QualiteJury` de M1 : `PRESIDENT` ou `MEMBRE`), `dateDesignation`. `Deliberation.constituerJury(president, membres, date)` remplace la composition et rend les personnes à prévenir ; `estJuryConstitue()`, `membre(utilisateurId)`, `ouvrirSeance(date)`.
- V21 ajoute la clé étrangère `situation_academique.deliberation_id` → `deliberation` (décision 0017).

## Règles appliquées
- Création : année `OUVERTE` (`ANNEE_NON_OUVERTE`), une seule par année et par niveau (`DELIBERATION_EXISTANTE`, 409).
- Pré-délibération (A1), relançable tant que la séance n'est pas ouverte (`TRANSITION_INTERDITE`), jamais sur une délibération clôturée (`DELIBERATION_NON_MODIFIABLE`) :
  - au premier lancement, fige le jeu de paramètres applicable (A2, `AUCUN_PARAMETRE_ACTIF` sinon) et toutes les règles actives du niveau ; un relancement garde ces versions (T09) ;
  - charge en quatre requêtes groupées les inscriptions, inscriptions pédagogiques, notes actives et acquis ;
  - pour chaque inscrit, choisit la règle figée la plus précise ; sans règle, l'étudiant est signalé et n'a pas de situation ;
  - calcule la situation (A3, A4), la proposition (A5), et pour un dossier à délibérer les options et UE prioritaires (A6, A7) ;
  - enregistre les situations par lots de 50 (`enregistrerTout`), chacune comme nouvelle version en vigueur ;
  - journalise `PRE_DELIBERATION` (nombre par état, incomplets, sans règle, versions figées).
- Création journalisée `DELIBERATION_CREEE`.
- Jury (CU17) : exactement un président, au moins un membre, chacun une fois, comptes actifs de l'école (`JURY_INVALIDE`) ; tant que la délibération n'est pas clôturée. Journal `JURY_CONSTITUE` (composition avant et après) ; courriel `DESIGNATION_JURY` aux personnes nouvellement désignées ou dont la qualité change.
- Droits de jury (A8) : un membre a `DOSSIER_CONSULTER` et `DOSSIER_STATUER`, le président aussi `DELIB_VALIDER`, `PV_GENERER`, `REOUVERTURE_AUTORISER` et `STATS_CONSULTER`, sur cette seule délibération.
- Séance : `PRE_DELIBEREE` → `EN_SEANCE` (`TRANSITION_INTERDITE` sinon), jury constitué (`JURY_INVALIDE`). Journal `SEANCE_OUVERTE`. La pré-délibération ne se relance plus ensuite.

## Tests
- `DeliberationIntegrationTest` (PostgreSQL) : création, unicité, 403 sans permission, pré-délibération (ADMIS, à délibérer, étudiant sans règle), versions figées après archivage de la règle (T09), version 2 au relancement, journal ; jury (compte désactivé refusé, courriels, un membre ne voit que sa délibération et reçoit 403 sur une autre), séance ouverte par le président, refusée au membre, au gestionnaire sans jury.
- `DeliberationTest` : cycle de vie, versions figées, règles du jury, ouverture de la séance.
- `ControleAccesServiceImplTest` (M1) : droits de jury limités à la délibération, panne du journal.

## Reste à faire
- `GET /api/v1/moi` : liste des jurys de l'utilisateur (toujours vide).
- Retrait d'un membre qui a déjà statué (question 6, lot 3).
- Dettes antérieures (dernière délibération clôturée) et rattachement des dettes importées (M5) : lot 4.
- Test de performance de la pré-délibération complète (500 étudiants) et diagnostic du regroupement JDBC (décision 0018).
