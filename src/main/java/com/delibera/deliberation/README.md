# M7 – Délibération et jury

## Rôle
Délibération d'une année et d'un niveau : création, pré-délibération (calcul de chaque situation par M6, versions figées des paramètres et des règles), jury, décisions et relèvements, validation, publication, réclamations et réouverture. La plateforme propose, le jury décide.

Spécification : [`SPEC.md`](SPEC.md). Décisions : [`0017`](../../../../../../docs/decisions/0017-calcul-persistance-deliberation-et-dettes.md) (clé étrangère des situations, dettes), [`0018`](../../../../../../docs/decisions/0018-calcul-performance-pre-deliberation.md) (enregistrement par lots), [`0019`](../../../../../../docs/decisions/0019-deliberation-cycle-de-vie-et-acces.md) (séance, publication, décision en lot, clôture sans PV, une délibération par niveau, accès du jury), [`0020`](../../../../../../docs/decisions/0020-deliberation-jury-et-droits-de-jury.md) (jury, droits de jury dans A8, courriel de désignation), [`0021`](../../../../../../docs/decisions/0021-deliberation-decisions-et-relevements.md) (décisions, relèvements, concurrence), [`0022`](../../../../../../docs/decisions/0022-deliberation-cloture-et-publication.md) (validation, acquis, publication, données du PV, dettes antérieures), [`0023`](../../../../../../docs/decisions/0023-deliberation-reclamations-et-reouverture.md) (réclamations, réouverture, recalcul, acquis réalignés), [`0025`](../../../../../../docs/decisions/0025-documents-pv-rendu-stockage-signature.md) (M8 lit les données du PV et la portée, M7 n'appelle pas M8), [`0024`](../../../../../../docs/decisions/0024-import-rattachement-des-dettes.md) (reprises rattachées à leur dette).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Lot 1 : délibération, cycle de vie, pré-délibération (A1), versions figées, consultation des situations | CU04 | Terminée | feature/deliberation-pre-deliberation |
| Lot 2 : jury (`MembreJury`), droits de jury (A8, `permissionsJury`), ouverture de la séance, courriel de désignation | CU17 | Terminée | feature/deliberation-jury |
| Lot 3 : dossier d'un étudiant, décisions du jury, confirmation en lot, relèvements et recalcul | CU05, CU06 | Terminée | feature/deliberation-decisions |
| Lot 4 : synthèse, validation, clôture, acquis, données du PV, publication, dettes antérieures | CU08 | Terminée | feature/deliberation-cloture |
| Lot 5 : réclamations, réouverture, recalcul, nouvelle clôture | CU14 | Terminée | feature/deliberation-reclamations |
| Résultats de rattrapage : notes attendues, saisie au tableau, notes signalées confirmées ou exclues (décision 0032) | CU07 | Terminée | feature/rattrapage-notes |

## Routes de l'API
| Verbe | Route | Permission |
| --- | --- | --- |
| GET | `/api/v1/deliberations?anneeId=&niveauId=&statut=` | Compte d'école (403 pour la plateforme) ; seules celles où l'utilisateur a `DOSSIER_CONSULTER` (rôle sur le niveau, ou membre du jury) sont listées |
| POST | `/api/v1/deliberations` (année, niveau) | `PREDELIB_LANCER` sur le niveau |
| GET | `/api/v1/deliberations/{id}` (avec le jury ; conditions des règles figées, délai et fin du délai de réclamation, dernière réouverture : décision 0033) | `DOSSIER_CONSULTER` sur le niveau, ou membre du jury |
| PUT | `/api/v1/deliberations/{id}/jury` (président, membres) | `JURY_CONSTITUER` sur le niveau |
| POST | `/api/v1/deliberations/{id}/seance` | Président du jury (`DELIB_VALIDER`) ou `PREDELIB_LANCER` sur le niveau |
| POST | `/api/v1/deliberations/{id}/pre-deliberation` | `PREDELIB_LANCER` sur le niveau |
| GET | `/api/v1/deliberations/{id}/situations?etat=` (avec `etatDecide`, `etatRetenu`, `verrou`) | `DOSSIER_CONSULTER` sur le niveau, ou membre du jury |
| GET | `/api/v1/situations/{id}` (dossier d'une version) | `DOSSIER_CONSULTER` sur le niveau, ou membre du jury |
| POST | `/api/v1/propositions/{id}/decision` (état, motif, UE exigées, `verrou`) | `DOSSIER_STATUER`, membre du jury |
| POST | `/api/v1/deliberations/{id}/decisions` (propositions, motif commun) | `DOSSIER_STATUER`, membre du jury |
| POST | `/api/v1/resultats-ec/{id}/relevement` (nouvelle note, motif, `verrou`) | `DOSSIER_STATUER`, membre du jury |
| GET | `/api/v1/deliberations/{id}/synthese` | `DOSSIER_CONSULTER` sur le niveau, ou membre du jury |
| POST | `/api/v1/deliberations/{id}/validation` | `DELIB_VALIDER` (président du jury) |
| POST | `/api/v1/deliberations/{id}/publication` | `PV_GENERER` |
| GET | `/api/v1/deliberations/{id}/pv/donnees` (avec les réouvertures) | `PV_GENERER` |
| GET | `/api/v1/deliberations/{id}/reclamations` | `RECLAMATION_TRAITER` ou `REOUVERTURE_AUTORISER` (président) |
| POST | `/api/v1/deliberations/{id}/reclamations` (inscription, EC facultatif, objet, motif) | `RECLAMATION_TRAITER` |
| POST | `/api/v1/reclamations/{id}/demande-reouverture` (motif) | `RECLAMATION_TRAITER` |
| POST | `/api/v1/deliberations/{id}/reouverture` (réclamation, motif) | `REOUVERTURE_AUTORISER` (président du jury) |
| POST | `/api/v1/reclamations/{id}/cloture` (ACCEPTEE ou REJETEE, issue) | `RECLAMATION_TRAITER` |
| POST | `/api/v1/situations/{id}/recalcul` (motif, `verrou`) | Membre du jury (`DOSSIER_STATUER`) ou `PREDELIB_LANCER` |
| GET | `/api/v1/deliberations/{id}/rattrapage` | `RATTRAPAGE_SAISIR` ou `DOSSIER_CONSULTER` (jury compris) |
| POST | `/api/v1/deliberations/{id}/rattrapage/notes` (`notes` : inscription pédagogique, valeur, statut ; 500 au plus) | `RATTRAPAGE_SAISIR`, avant la séance |
| POST | `/api/v1/deliberations/{id}/rattrapage/notes/{noteId}/confirmation`, `.../exclusion` | `RATTRAPAGE_SAISIR`, avant la séance |

## Modèle
Migrations `V21__creer_table_deliberation.sql`, `V22__creer_table_membre_jury.sql`, `V23__creer_tables_decisions.sql` et `V24__creer_table_reclamation.sql`.
- **`Deliberation`** (`deliberation`, `EntiteEcole`) : année, niveau, `statut` (`StatutDeliberation`), jeu de paramètres figé, règles figées (`deliberation_regle`), dates de pré-délibération, de séance, de clôture et de publication, `verrou`. Une par année et par niveau (`uk_deliberation_annee_niveau`). Méthodes : `retenirVersions(parametres, regles)` (à chaque lancement avant la séance), `exigerVersionsAJour(...)` (à l'ouverture de la séance), `estFigee()` (séance ouverte ou au-delà, décision 0041), `exigerLancable()`, `marquerPreDeliberee(date)`, `regleApplicable(filiere, specialite)` (A2 sur les règles figées), `estModifiable()`.
- **`MembreJury`** (`membre_jury`) : délibération, compte désigné (`utilisateurId`, M1), `qualite` (`QualiteJury` de M1 : `PRESIDENT` ou `MEMBRE`), `dateDesignation`. `Deliberation.constituerJury(president, membres, date)` remplace la composition et rend les personnes à prévenir ; `estJuryConstitue()`, `membre(utilisateurId)`, `ouvrirSeance(date)`.
- **`DecisionJury`** (`decision_jury`, une par proposition) : proposition, membre du jury, `etat`, `motif`, `dateDecision`, UE exigées (`decision_jury_ue`) ; `modifier(...)`, `estDifferenteDe(proposition)`.
- **`Reclamation`** (`reclamation`) : numéro (`REC-<année>-<nnnn>`), délibération, inscription de l'étudiant, résultat d'EC contesté (facultatif), objet, motif, date de dépôt, `statut` (`StatutReclamation` : `RECUE`, `EN_INSTRUCTION`, `ACCEPTEE`, `REJETEE`, `HORS_DELAI`), issue, date de clôture, auteur ; demande de réouverture et autorisation (motif, date, auteur). Méthodes : `estDansLeDelai`, `demanderReouverture`, `autoriserReouverture` (rouvre la délibération), `cloturer`.
- `Deliberation.rouvrir(date)` : `CLOTUREE` et publiée → `ROUVERTE`, `dateReouverture`.
- **`RelevementNote`** (`relevement_note`) : délibération, résultat d'EC relevé (de sa version), inscription pédagogique, membre, ancienne et nouvelle valeur, motif, date.
- V21 ajoute la clé étrangère `situation_academique.deliberation_id` → `deliberation` (décision 0017).

## Règles appliquées
- Création : année `OUVERTE` (`ANNEE_NON_OUVERTE`), une seule par année et par niveau (`DELIBERATION_EXISTANTE`, 409).
- Pré-délibération (A1), relançable tant que la séance n'est pas ouverte (`TRANSITION_INTERDITE`), jamais sur une délibération clôturée (`DELIBERATION_NON_MODIFIABLE`) :
  - à chaque lancement, retient le jeu de paramètres applicable (A2, `AUCUN_PARAMETRE_ACTIF` sinon) et toutes les règles actives du niveau ; elles ne sont figées qu'à l'ouverture de la séance, refusée (`PRE_DELIBERATION_A_RELANCER`) si elles ont changé depuis (décision 0041) ;
  - charge en quatre requêtes groupées les inscriptions, inscriptions pédagogiques, notes actives et acquis ;
  - pour chaque inscrit, choisit la règle figée la plus précise ; sans règle, l'étudiant est signalé et n'a pas de situation ;
  - calcule la situation (A3, A4), la proposition (A5), et pour un dossier à délibérer les options et UE prioritaires (A6, A7) ;
  - enregistre les situations par lots de 50 (`enregistrerTout`), chacune comme nouvelle version en vigueur ;
  - rattache les reprises (motif `DETTE`) encore sans lien à la dette ouverte du même EC, et liste celles qui restent sans dette (décision 0024) ;
  - journalise `PRE_DELIBERATION` (nombre par état, incomplets, sans règle, reprises, versions figées).
- Création journalisée `DELIBERATION_CREEE`.
- Jury (CU17) : exactement un président, au moins un membre, chacun une fois, comptes actifs de l'école (`JURY_INVALIDE`) ; tant que la délibération n'est pas clôturée. Journal `JURY_CONSTITUE` (composition avant et après) ; courriel `DESIGNATION_JURY` aux personnes nouvellement désignées ou dont la qualité change.
- Droits de jury (A8) : un membre a `DOSSIER_CONSULTER` et `DOSSIER_STATUER`, le président aussi `DELIB_VALIDER`, `PV_GENERER`, `REOUVERTURE_AUTORISER` et `STATS_CONSULTER`, sur cette seule délibération.
- Décisions (CU06, décision 0021) : seul un membre du jury, en séance ou après réouverture (`TRANSITION_INTERDITE`) ; sur la proposition de la version en vigueur, avec le `verrou` lu (409 `MODIFICATION_CONCURRENTE` sinon) ; `ADMIS`, `AJOURNE`, `SOUS_CONDITION` (UE non validées exigées, `UE_EXIGEES_INCOHERENTES`) ou confirmation de la proposition (`DECISION_INVALIDE` sinon) ; motif obligatoire ; une seconde décision remplace la première. Journal `DECISION_JURY` (proposition et décision, T08). Résultat retenu : la décision, sinon la proposition.
- Confirmation en lot : propositions en vigueur, non `A_DELIBERER`, sans décision ; motif commun ; tout ou rien.
- Relèvement : EC non validé, nouvelle note plus haute, au plus 20 (`RELEVEMENT_INVALIDE`), motif ; recalcul avec toutes les notes relevées de l'étudiant et la règle figée ; nouvelle version en vigueur, l'ancienne reste consultable ; journal `RELEVEMENT_NOTE`.
- Une personne qui a statué ou relevé une note ne peut pas être retirée du jury (`JURY_INVALIDE`).
- Validation (CU08, décision 0022) : en séance ou après réouverture ; refusée (`DOSSIERS_EN_ATTENTE`) s'il reste un dossier à délibérer sans décision ou un inscrit sans situation ; sinon `CLOTUREE`. Les EC validés des situations en vigueur deviennent des acquis (`DELIBERATION`), sauf ceux déjà acquis. Journal `DELIBERATION_CLOTUREE`.
- Publication : délibération clôturée, une fois (`TRANSITION_INTERDITE`) ; ouvre le délai de réclamation ; journal `RESULTATS_PUBLIES`. Une nouvelle clôture demande une nouvelle publication.
- Résultats retenus pour les statistiques (`ClotureService.resultats`, décision 0028) : délibérations figées, sans contrôle d'accès (M8 vérifie STATS_CONSULTER).
- Données du relevé (`DossierService.donneesReleve`, décision 0027) : une version de la situation, UE par semestre, dettes, décision du jury sans son motif, réclamation à l'origine de la version ; DOSSIER_CONSULTER.
- Portée (`DeliberationService.portee`) : niveau, cycle, statut et président, sans contrôle d'accès, pour M8 qui vérifie lui-même la permission (décision 0025).
- Données du PV (`DonneesPV`) : règles figées, jury, synthèse, résultats retenus par ordre alphabétique avec astérisque (décision différente ou relèvement), annexes des décisions et relèvements. M8 les mettra en page.
- Dettes antérieures : celles de la situation en vigueur dans la plus récente délibération clôturée d'une année antérieure où l'étudiant a une situation, même sans dette (A1, A4, décision 0024) ; M6 retire celles reprises ou acquises. M7 les fournit aussi à l'import (port `DettesOuvertes` de M5).
- Réclamations (CU14, décision 0023) : saisies par le gestionnaire après la publication ; hors délai (publication + `delaiReclamationJours`), closes aussitôt `HORS_DELAI`. Réouverture demandée par le gestionnaire sur une réclamation reçue, autorisée par le président : `ROUVERTE`. Acceptée seulement après la réouverture et une nouvelle clôture ; rejetée à tout moment ; issue obligatoire.
- Réouverture : le jury statue, relève ou recalcule (`POST /situations/{id}/recalcul`, après l'import d'une note corrigée) ; un recalcul ignore les acquis accordés par la délibération elle-même. La nouvelle clôture réaligne les acquis (ajout, retrait) et demande une nouvelle publication.
- Séance : `PRE_DELIBEREE` → `EN_SEANCE` (`TRANSITION_INTERDITE` sinon), jury constitué (`JURY_INVALIDE`). Journal `SEANCE_OUVERTE`. La pré-délibération ne se relance plus ensuite.

## Tests
- `DeliberationIntegrationTest` (PostgreSQL) : création, unicité, 403 sans permission, pré-délibération (ADMIS, à délibérer, étudiant sans règle), versions figées après archivage de la règle (T09), version 2 au relancement, journal ; jury (compte désactivé refusé, courriels, un membre ne voit que sa délibération et reçoit 403 sur une autre), séance ouverte par le président, refusée au membre, au gestionnaire sans jury.
- `DeliberationTest` : cycle de vie, versions figées, règles du jury, ouverture de la séance.
- `DeliberationIntegrationTest` (lot 3) : dossier avec options et UE prioritaires ; relèvement refusé (hors jury, note plus basse, sans motif, EC validé) puis accepté (version 2 `ADMIS`, note d'origine intacte, version 1 consultable) ; décision refusée sur la version 1 (409), sans motif, en `SOUS_CONDITION` sans UE, puis acceptée ; verrou périmé (409) ; confirmation en lot ; membre qui a statué non retirable ; décision refusée avant la séance.
- `DeliberationIntegrationTest` (lot 4) : synthèse et validation refusée (dossier à délibérer, inscrit sans situation, membre sans `DELIB_VALIDER`) ; clôture par le président (3 acquis, journal), décision et seconde validation refusées ensuite ; données du PV (403 sans `PV_GENERER`, ordre alphabétique, astérisque, annexe) ; publication unique ; dette d'une délibération clôturée de l'année précédente reportée.
- `DeliberationIntegrationTest` (lot 5) : réclamation sur un EC, réouverture refusée sans demande et au membre, autorisée par le président ; acceptation refusée avant la nouvelle clôture ; notes corrigées puis recalcul (Bruno `ADMIS`, Alice à délibérer puis ajournée) ; nouvelle clôture (1 acquis ajouté, 1 retiré) ; réclamation acceptée, PV avec la réouverture ; réclamation refusée avant publication, close `HORS_DELAI` après le délai, 403 sans `RECLAMATION_TRAITER`.
- `DeliberationIntegrationTest` (dettes, décision 0024) : la dette remboursée l'an dernier ne revient pas de l'année d'avant ; la pré-délibération rattache une reprise à sa dette (validée, la dette n'est plus reportée) et signale une reprise sans historique.
- `DeliberationIntegrationTest` (`/moi`) : le président et le membre voient leur jury (qualité, année, niveau, statut), le gestionnaire aucun.
- `DeliberationIntegrationTest` (repères, décision 0033) : conditions de la règle figée (seuil 7, seuil limite 4) et délai de 15 jours après la pré-délibération ; fin du délai à la publication + 15 jours ; délibération rouverte avec le numéro, le matricule et le motif de sa réclamation.
- `DeliberationIntegrationTest` (rattrapage, décision 0032) : rien d'attendu avant la pré-délibération ; puis la seule note attendue (EC non acquis en session normale) ; 403 sans permission et en saisie pour le consultant ; note hors 0 à 20 refusée sans rien enregistrer ; note sur un EC acquis signalée, confirmée puis exclue (journal) ; confirmation refusée pour une note non signalée ; la pré-délibération relancée retient la note (`ADMIS_APRES_RATTRAPAGE`) ; saisie refusée une fois la séance ouverte (`RATTRAPAGE_CLOS`).
- `ControleAccesServiceImplTest` (M1) : droits de jury limités à la délibération, panne du journal.

## Reste à faire
- Listes par décision et relevés (M8, lots 2 et 3) à partir de `DonneesPV` ; le PV est généré par M8 (lot 1, décision 0025).
- Test de performance de la pré-délibération complète (500 étudiants) et diagnostic du regroupement JDBC (décision 0018).
