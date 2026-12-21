# M8 – Documents et statistiques

## Rôle
Seul module qui produit des documents : procès-verbaux de délibération au modèle de chaque école, listes par décision, relevés de situation, statistiques.

Spécification : [`SPEC.md`](SPEC.md). Décision : [`0025`](../../../../../../docs/decisions/0025-documents-pv-rendu-stockage-signature.md) (rendu Thymeleaf et OpenHTMLtoPDF, stockage sur disque, versions, empreintes, signature).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Lot 1 : PV (génération, versions, empreintes, stockage, téléchargement, signature) | CU09 | Terminée | feature/documents-pv |
| Lot 2 : listes par décision (PDF, XLSX) | CU09 | À faire | |
| Lot 3 : relevé de situation | CU09 | À faire | |
| Lot 4 : statistiques et export XLSX | CU10 | À faire | |

## Routes de l'API
| Verbe | Route | Permission |
| --- | --- | --- |
| POST | `/api/v1/deliberations/{id}/proces-verbaux` | `PV_GENERER` sur le niveau, ou président du jury |
| GET | `/api/v1/deliberations/{id}/proces-verbaux` | `PV_GENERER` ou `DOSSIER_CONSULTER` (rôle ou jury) |
| GET | `/api/v1/proces-verbaux/{id}/fichier` (PDF) | Idem |
| POST | `/api/v1/proces-verbaux/{id}/signature` | `PV_GENERER`, président du jury de la délibération |

## Fonctionnement
- **Données** : M8 lit `ClotureService.donneesPV` (M7), sans recalcul. M7 n'appelle pas M8. `DeliberationService.portee` donne la cible du contrôle d'accès (A8) et le président.
- **Génération** (`DocumentServiceImpl.genererPV`) :
  - après la pré-délibération ; avant la clôture, la version est un **projet**, marqué sur le PDF ;
  - numéro attribué à la première version (`<sigle>-PV-<année>-<compteur>`), repris par les suivantes ; version + 1 à chaque génération ;
  - refusée (`PV_DEJA_SIGNE`) si la dernière version est signée et que les données n'ont pas changé ;
  - journal `PV_GENERE` (numéro, version, empreintes).
- **Rendu** (`RenduPdf`) : modèle Thymeleaf `modeles-documents/pv.html`, ou `modeles-documents/<SIGLE>/pv.html` s'il existe, converti par OpenHTMLtoPDF. `FormatsDocument` affiche les dates (UTC en base) dans le fuseau de l'école, et les notes avec une virgule.
- **Empreintes** (`Empreintes`) : SHA-256 du fichier, vérifié à chaque téléchargement (`PV_ALTERE`) ; SHA-256 des données du PV en JSON, sans la date de publication, imprimé abrégé en pied de page.
- **Stockage** (`StockageDocuments`) : dossier `delibera.documents.dossier` (`DELIBERA_DOSSIER_DOCUMENTS`, `/var/lib/delibera/documents` dans l'image Docker). Écriture sous un nom temporaire puis renommage ; un fichier existant n'est jamais remplacé ; un chemin qui sort du dossier est refusé.
- **Signature** (`signerPV`) : président du jury, dernière version, délibération clôturée, données inchangées depuis la génération, fichier intact. Journal `PV_SIGNE`.

## Configuration
| Propriété | Variable | Défaut |
| --- | --- | --- |
| `delibera.documents.dossier` | `DELIBERA_DOSSIER_DOCUMENTS` | `donnees/documents` (relatif au dossier de travail) |

## Tests
- `RenduPdfTest` : contenu du PV (jury, motifs, relèvements, règles, dates dans le fuseau de l'école, empreinte en pied de page) ; mention « PROJET » ; empreinte du contenu indépendante de la publication ; 500 étudiants en moins de 5 s (BNF06).
- `DeliberationIntegrationTest` (PostgreSQL) : projet pendant la séance, non signable ; version 2 après la clôture, même numéro ; signature par le président seulement, dernière version seulement, une fois ; `PV_DEJA_SIGNE` après la publication ; versions listées ; PDF conforme à son empreinte ; fichier modifié détecté (`PV_ALTERE`) ; journal ; version 2 permise après une réouverture et une nouvelle clôture.

## Points en suspens
- Modèles officiels des PV de SJI et SJM (question 1 du SPEC) : à placer dans `modeles-documents/<SIGLE>/pv.html`.
- Format du numéro de PV à valider avec les scolarités (question 2).
- Dépôt du logo de l'école : en attendant, le sigle sur fond de couleur.
- Compose et sauvegarde : monter le volume `/var/lib/delibera/documents` dans le dépôt d'infrastructure, et l'inclure dans la sauvegarde nocturne.
