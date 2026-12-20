# M7 – Délibération et jury

## Rôle
Délibération d'une année et d'un niveau : création, pré-délibération (calcul de chaque situation par M6, versions figées des paramètres et des règles), jury, décisions et relèvements, validation, publication, réclamations et réouverture. La plateforme propose, le jury décide.

Spécification : [`SPEC.md`](SPEC.md). Décisions : [`0017`](../../../../../../docs/decisions/0017-calcul-persistance-deliberation-et-dettes.md) (clé étrangère des situations, dettes), [`0018`](../../../../../../docs/decisions/0018-calcul-performance-pre-deliberation.md) (enregistrement par lots), [`0019`](../../../../../../docs/decisions/0019-deliberation-cycle-de-vie-et-acces.md) (séance, publication, décision en lot, clôture sans PV, une délibération par niveau, accès du jury).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Lot 1 : délibération, cycle de vie, pré-délibération (A1), versions figées, consultation des situations | CU04 | Terminée | feature/deliberation-pre-deliberation |
| Lot 2 : jury (`MembreJury`), droits de jury (A8, `permissionsJury`), ouverture de la séance | CU17 | À faire | |
| Lot 3 : décisions du jury, décisions en lot, relèvements et recalcul | CU05, CU06 | À faire | |
| Lot 4 : validation, clôture, acquis, données du PV, publication, dettes antérieures | CU08 | À faire | |
| Lot 5 : réclamations et réouverture | CU14 | À faire | |

## Routes de l'API
| Verbe | Route | Permission |
| --- | --- | --- |
| GET | `/api/v1/deliberations?anneeId=&niveauId=&statut=` | `DOSSIER_CONSULTER` (403 sans elle) ; seules celles des niveaux du périmètre sont listées. Ouverte au jury avec le lot 2 |
| POST | `/api/v1/deliberations` (année, niveau) | `PREDELIB_LANCER` sur le niveau |
| GET | `/api/v1/deliberations/{id}` | `DOSSIER_CONSULTER` sur le niveau |
| POST | `/api/v1/deliberations/{id}/pre-deliberation` | `PREDELIB_LANCER` sur le niveau |
| GET | `/api/v1/deliberations/{id}/situations?etat=` | `DOSSIER_CONSULTER` sur le niveau |

## Modèle
Migration `V21__creer_table_deliberation.sql`.
- **`Deliberation`** (`deliberation`, `EntiteEcole`) : année, niveau, `statut` (`StatutDeliberation`), jeu de paramètres figé, règles figées (`deliberation_regle`), dates de pré-délibération, de séance, de clôture et de publication, `verrou`. Une par année et par niveau (`uk_deliberation_annee_niveau`). Méthodes : `figer(parametres, regles)` (premier lancement seulement), `exigerLancable()`, `marquerPreDeliberee(date)`, `regleApplicable(filiere, specialite)` (A2 sur les règles figées), `estModifiable()`.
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

## Tests
- `DeliberationIntegrationTest` (PostgreSQL) : création, unicité, 403 sans permission, pré-délibération (ADMIS, à délibérer, étudiant sans règle), versions figées après archivage de la règle (T09), version 2 au relancement, journal.
- `DeliberationTest` : cycle de vie et versions figées.

## Reste à faire
- Dettes antérieures (dernière délibération clôturée) et rattachement des dettes importées (M5) : lot 4.
- Test de performance de la pré-délibération complète (500 étudiants) et diagnostic du regroupement JDBC (décision 0018).
