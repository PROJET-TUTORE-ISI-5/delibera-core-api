# M8 – Documents et statistiques

## Rôle
Seul module qui produit des documents : procès-verbaux de délibération au modèle de chaque école, listes par décision, relevés de situation, statistiques.

Spécification : [`SPEC.md`](SPEC.md). Décision : [`0025`](../../../../../../docs/decisions/0025-documents-pv-rendu-stockage-signature.md) (rendu Thymeleaf et OpenHTMLtoPDF, stockage sur disque, versions, empreintes, signature), [`0026`](../../../../../../docs/decisions/0026-documents-listes-par-decision.md) (listes par décision), [`0027`](../../../../../../docs/decisions/0027-documents-releve-de-situation.md) (relevé de situation), [`0028`](../../../../../../docs/decisions/0028-documents-statistiques.md) (statistiques).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Lot 1 : PV (génération, versions, empreintes, stockage, téléchargement, signature) | CU09 | Terminée | feature/documents-pv |
| Lot 2 : listes par décision (PDF, XLSX) | CU09 | Terminée | feature/documents-listes |
| Lot 3 : relevé de situation | CU09 | Terminée | feature/documents-releve |
| Lot 4 : statistiques et export XLSX | CU10 | Terminée | feature/documents-statistiques |

## Routes de l'API
| Verbe | Route | Permission |
| --- | --- | --- |
| POST | `/api/v1/deliberations/{id}/proces-verbaux` | `PV_GENERER` sur le niveau, ou président du jury |
| GET | `/api/v1/deliberations/{id}/proces-verbaux` | `PV_GENERER` ou `DOSSIER_CONSULTER` (rôle ou jury) |
| GET | `/api/v1/proces-verbaux/{id}/fichier` (PDF) | Idem |
| POST | `/api/v1/proces-verbaux/{id}/signature` | `PV_GENERER`, président du jury de la délibération |
| GET | `/api/v1/deliberations/{id}/listes?etat=&format=pdf\|xlsx` | `PV_GENERER` |
| GET | `/api/v1/situations/{id}/releve?version=` (PDF) | `DOSSIER_CONSULTER` sur le niveau, ou membre du jury |
| GET | `/api/v1/statistiques?anneeId=&niveauId=&filiereId=` | `STATS_CONSULTER` (par délibération) |
| GET | `/api/v1/statistiques/export?anneeId=&niveauId=&filiereId=` (XLSX) | `STATS_CONSULTER` ; feuille « Décisions du jury » avec `DOSSIER_CONSULTER` |

## Fonctionnement
- **Données** : M8 lit `ClotureService.donneesPV` (M7), sans recalcul. M7 n'appelle pas M8. `DeliberationService.portee` donne la cible du contrôle d'accès (A8) et le président.
- **Génération** (`DocumentServiceImpl.genererPV`) :
  - après la pré-délibération ; hors séance et avant la clôture (délibération pré-délibérée ou rouverte), la version est un **projet**, marqué sur le PDF ;
  - numéro attribué à la première version (`<sigle>-PV-<année>-<compteur>`), repris par les suivantes ; version + 1 à chaque génération ;
  - refusée (`PV_DEJA_SIGNE`) si la dernière version est signée et que les données n'ont pas changé ;
  - journal `PV_GENERE` (numéro, version, empreintes).
- **Rendu** (`RenduPdf`) : modèle Thymeleaf `modeles-documents/pv.html`, ou `modeles-documents/<SIGLE>/pv.html` s'il existe, converti par OpenHTMLtoPDF. `FormatsDocument` affiche les dates (UTC en base) dans le fuseau de l'école, et les notes avec une virgule.
- **Empreintes** (`Empreintes`) : SHA-256 du fichier, vérifié à chaque téléchargement (`PV_ALTERE`) ; SHA-256 des données du PV en JSON, sans la date de publication, imprimé abrégé en pied de page.
- **Stockage** (`StockageDocuments`) : dossier `delibera.documents.dossier` (`DELIBERA_DOSSIER_DOCUMENTS`, `/var/lib/delibera/documents` dans l'image Docker). En production, ce dossier est le volume `delibera-api-documents` (`deploy/compose.prod.yaml`), archivé chaque nuit avec la base par `delibera-api-sauvegarde` (dépôt infra). Écriture sous un nom temporaire puis renommage ; un fichier existant n'est jamais remplacé ; un chemin qui sort du dossier est refusé.
- **Listes par décision** (`listes`, décision 0026) : après la clôture seulement (`LISTES_INDISPONIBLES`). `ListesParDecision` regroupe les résultats retenus en quatre listes (admis avec les admis après rattrapage, admis sous condition avec les UE exigées, ajournés, bloqués pour dette), par ordre alphabétique. PDF (`modeles-documents/listes.html`, une section par liste) ou XLSX (`ClasseurListes`, une feuille par liste). Pied de page : clôture et dernière version signée du PV qui correspond aux données, sinon « PV non signé ». Non stockées ; journal `LISTES_GENEREES`.
- **Relevé de situation** (`releve`, décision 0027) : données `DossierService.donneesReleve` (M7), pour la version demandée (celle en vigueur par défaut). Identité, PV signé de référence, synthèse (résultat retenu, décision du jury et sa date, UE exigées, réclamation à l'origine de la version), UE par semestre (validée, partielle, non validée, incomplète) avec sous-totaux `TotauxReleve` (crédits, moyenne pondérée), dettes. Ni motif du jury, ni options, ni relèvements. Mention « Situation provisoire » avant la clôture. Non stocké.
- **Signature** (`signerPV`) : président du jury, dernière version, en séance ou après la clôture, données inchangées depuis la génération, fichier intact. Journal `PV_SIGNE`.

## Configuration
| Propriété | Variable | Défaut |
| --- | --- | --- |
| `delibera.documents.dossier` | `DELIBERA_DOSSIER_DOCUMENTS` | `donnees/documents` (relatif au dossier de travail) |

## Tests
- `RenduPdfTest` : contenu du PV (jury, motifs, relèvements, règles, dates dans le fuseau de l'école, empreinte en pied de page) ; mention « PROJET » ; empreinte du contenu indépendante de la publication ; 500 étudiants en moins de 5 s (BNF06).
- `ListesParDecisionTest` : regroupement (rattrapage dans les admis, UE exigées, dossier à délibérer exclu), PDF (une page par liste, aucune mention du jury) et XLSX (feuilles, en-têtes, nombres).
- **Statistiques** (`statistiques`, `exporterStatistiques`, décision 0028) : résultats retenus des délibérations figées (`ClotureService.resultats`, M7), limitées à celles où l'utilisateur a `STATS_CONSULTER`. `CalculStatistiques` : effectif, délibérés, admis, taux d'admission, répartition, décisions du jury ; synthèse, par délibération, par filière ; provisoire avant la clôture. `ClasseurStatistiques` : XLSX, taux par formule, feuille nominative « Décisions du jury » seulement avec `DOSSIER_CONSULTER`. Export journalisé (`STATISTIQUES_EXPORTEES`).
- `CalculStatistiquesTest` : taux, délibérés, provisoire, filtre de filière ; classeur (formule du taux, feuille nominative selon le droit).
- `DeliberationIntegrationTest` (statistiques) : provisoires en séance, sans matricule ; président par sa qualité ; 403 sans la permission ; export avec ou sans « Décisions du jury ».
- `TotauxReleveTest` : sous-totaux et moyenne pondérée, UE sans moyenne exclues.
- `DeliberationIntegrationTest` (relevé) : provisoire avant la clôture ; après, décision du jury sans son motif, UE partielle ; version inconnue (404), sans permission (403) ; après une réclamation, la version 2 la mentionne, la version 1 non.
- `DeliberationIntegrationTest` (listes) : refusées avant la clôture, sans `PV_GENERER`, pour `ADMIS_APRES_RATTRAPAGE` et un format inconnu ; PDF des ajournés sans le motif ; XLSX de toutes les listes renvoyant au PV signé ; journal.
- `DeliberationIntegrationTest` (PostgreSQL) : PV signé en séance par le président seulement, une fois ; `PV_DEJA_SIGNE` à résultats inchangés ; une décision du jury, puis la clôture, rendent la version signée dépassée ; nouvelle version signée après la clôture, toujours refusée après la publication ; versions listées ; PDF conforme à son empreinte ; fichier modifié détecté (`PV_ALTERE`) ; journal ; projet non signable pendant une réouverture, version signée après la nouvelle clôture.

## Points en suspens
- Modèles officiels des PV de SJI et SJM (question 1 du SPEC) : à placer dans `modeles-documents/<SIGLE>/pv.html`.
- Logo de l'école en tête des PV, des listes et des relevés, à la place du sigle (SVG dessiné par Batik) ; un document généré garde le logo de sa génération (décision 0034).
