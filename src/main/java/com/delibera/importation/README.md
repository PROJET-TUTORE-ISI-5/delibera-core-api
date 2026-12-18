# M5 – Import

## Rôle
Seule porte d'entrée des données (BNF11) : le gestionnaire téléverse un classeur `.xlsx` ou un fichier `.csv`, vérifie la correspondance des colonnes et les anomalies **avant tout enregistrement**, puis valide (CU03 ; CU07 pour les notes de rattrapage). Une note n'est jamais écrasée (BNF04).

Spécification : [`SPEC.md`](SPEC.md). Décisions : [`0009`](../../../../../../docs/decisions/0009-import-modeles-fichier-cloture-saisie.md) (modèles provisoires, fichier en attente, notes après clôture, saisie manuelle), [`0010`](../../../../../../docs/decisions/0010-import-lecture-evaluation-dette.md) (bibliothèques de lecture, `Evaluation`, dette).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Socle : modèles téléchargeables, lecture `.xlsx`/`.csv`, correspondance des colonnes, aperçu, validation atomique, historique, purge des aperçus expirés | CU03, CU07 | Terminée | feature/importation-socle |
| Étudiants et inscriptions annuelles : import (`ETUDIANTS_INSCRIPTIONS`), consultation | CU03 | Terminée | feature/importation-etudiants |
| Maquette, inscriptions aux enseignements | CU03 | À faire (lot 3) | |
| Notes de la session normale et du rattrapage, `Evaluation` (M3), refus après clôture | CU03, CU07 | À faire (lot 4) | |
| Acquis et équivalences, saisie manuelle (`NOTE_SAISIR`) | CU03 | À faire (lot 5) | |

Tant qu'un type de données n'a pas de traitement (lots 3 à 5), son fichier s'analyse (aperçu, anomalies de valeurs obligatoires) mais sa validation répond `TYPE_NON_DISPONIBLE`.

## Routes de l'API
401 sans jeton ; 403 sans la permission du type de données. Toutes les erreurs suivent `ProblemDetail` avec un champ `code`.

| Verbe | Route | Permission | Réponse | Erreurs |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/imports/modeles/{type}?format=XLSX\|CSV` | celle du type | 200, pièce jointe `modele-<type>.xlsx` ou `.csv` | 400 |
| POST | `/api/v1/imports` (multipart : `fichier`, `type`, `anneeId`) | celle du type | 201 + `Location`, aperçu | 400, 404 (année), 413, 422 `ANNEE_NON_OUVERTE`, `FORMAT_NON_RECONNU`, `FICHIER_ILLISIBLE`, `FICHIER_VIDE`, `ENTETES_INVALIDES` |
| POST | `/api/v1/imports/{id}/validation` (`correspondance`, `lignesExclues`) | celle du type de l'import | 200, rapport | 404 (inconnu ou expiré), 409 `IMPORT_DEJA_VALIDE`, 422 `ANNEE_NON_OUVERTE`, `CORRESPONDANCE_INVALIDE`, `COLONNE_OBLIGATOIRE_ABSENTE`, `TYPE_NON_DISPONIBLE` |
| GET | `/api/v1/imports?type=&anneeId=` (paginé, récents d'abord) | `DONNEES_IMPORTER` ou `RATTRAPAGE_SAISIR` | 200, imports des types autorisés | |
| GET | `/api/v1/imports/{id}` | celle du type de l'import | 200 | 404 |
| GET | `/api/v1/etudiants?q=` (paginé, ordre alphabétique) | `DOSSIER_CONSULTER` | 200, étudiants de l'école | |
| GET | `/api/v1/etudiants/{id}` | `DOSSIER_CONSULTER` | 200, fiche avec les inscriptions (récentes d'abord) | 404 |
| GET | `/api/v1/inscriptions-annuelles?anneeId=&niveauId=` (paginé) | `DOSSIER_CONSULTER` sur le niveau (A8) | 200, population de l'année et du niveau | 400, 403, 404 |

Permission du type : `DONNEES_IMPORTER`, sauf `NOTES_RATTRAPAGE` qui exige `RATTRAPAGE_SAISIR` (`AutorisationsImport`, appelé dans `@PreAuthorize` : un refus est journalisé `REFUS_ACCES`).

## Modèle
Migrations `V13__creer_table_import_fichier.sql` et `V14__creer_tables_etudiant_inscription.sql`.

- **`ImportFichier`** (`EntiteEcole`) : année (clé étrangère composée `(id, ecole_id)` vers `annee_academique`), `typeDonnees`, `statut` (`EN_ATTENTE` → `VALIDE`), `nomFichier` (sans chemin, 255 caractères), `empreinteSha256`, `contenu` (`bytea`, seulement en attente), `dateImport`, `dateValidation`, `nbLignes`, `nbAnomalies`, `nbImportees`, `nbExclues`. `expireLe()`, `verifierValidable(maintenant)`, `valider(...)`.
- **`TypeDonneesImport`** : six types, chacun avec son libellé, sa permission et les colonnes de son modèle (`ColonneModele` : nom, description, obligatoire, exemple fictif, alias). Modèles **provisoires** (décision 0009).
- **`Etudiant`** (`EntiteEcole`) : `matricule` (30 caractères, unique dans l'école, non modifiable), `nom`, `prenom` (100 caractères), `importId` (provenance, nul pour une saisie). `getNomComplet()` : prénom puis nom.
- **`InscriptionAnnuelle`** (`EntiteEcole`) : étudiant, année, niveau, filière, spécialité et classe facultatives (associations vers M3, clés étrangères composées `(id, ecole_id)`), `statut` (`StatutInscription` : `NOUVEAU`, `PASSANT`, `REDOUBLANT`), `dateInscription` facultative, `importId`. `verifier(annee, placement)` applique les invariants de la section 7 du SPEC. Une seule par étudiant et par année (contrainte unique).
- **Contraintes en base** : contenu présent si et seulement si en attente, date de validation si et seulement si validé, compteurs positifs, type et statut dans leurs listes.
- Les listes et le détail passent par une projection (`ResumeImport`) : le contenu des fichiers n'est jamais chargé hors de l'aperçu et de la validation.

## Règles métier appliquées
- Préconditions de CU03 et CU07 : l'année existe dans l'école et elle est `OUVERTE`, à l'aperçu comme à la validation.
- Lecture (décision 0010) : `.xlsx` reconnu à sa signature ZIP, première feuille ; `.csv` en UTF-8 (BOM toléré), séparateur `;` ou `,` détecté sur la ligne d'en-tête. La première ligne non vide donne les en-têtes, uniques et non vides ; les lignes vides sont ignorées ; chaque ligne garde son numéro dans le fichier.
- Correspondance proposée : nom de la colonne ou alias, sans tenir compte de la casse, des accents, des espaces ni de la ponctuation. Le gestionnaire peut la remplacer ; elle est vérifiée (colonnes du modèle, en-têtes du fichier, un en-tête par colonne, colonnes obligatoires présentes).
- Aperçu : 20 premières lignes, colonnes obligatoires manquantes, anomalies (valeur obligatoire vide, puis contrôles du type), fichier déjà importé (même empreinte SHA-256 qu'un import validé de l'école).
- Validation : les lignes exclues et les lignes en anomalie ne sont pas enregistrées ; tout le reste l'est en une seule transaction (atomicité). Le contenu du fichier est ensuite effacé.
- Aperçu gardé 24 heures (décision 0009) : au-delà, la validation répond 404 ; la purge (`PurgeImports`, chaque heure à la 7e minute, `delibera.importation.purge`) supprime les imports en attente expirés de toutes les écoles.
- Isolation : filtre `EntiteEcole` (BNF12) ; un import ou une année d'une autre école donne 404. Le filtre ne s'appliquant pas à un objet déjà présent dans la session Hibernate, les services vérifient aussi l'école de l'import, de l'année, du niveau et de l'étudiant qu'ils chargent par identifiant. Les lignes d'un fichier ne se rattachent qu'au référentiel de l'école (codes résolus dans l'école seulement).

### Étudiants et inscriptions annuelles (lot 2)
- Rattachement : l'étudiant par son matricule ; niveau, filière et spécialité par leur code ; la classe par son libellé dans l'année de l'import (une classe n'a pas de code dans M3). Codes et libellés sont rapprochés sans tenir compte de la casse ni des espaces autour.
- Contrôles de chaque ligne (section 7 du SPEC) : codes connus dans l'école, filière couvrant le niveau, spécialité de la filière, classe de la même année, du même niveau, de la même filière et de la même spécialité ; statut reconnu ; date lisible (AAAA-MM-JJ, JJ/MM/AAAA ou date de cellule Excel) ; longueurs ; matricule en double dans le fichier.
- Étudiant déjà connu : repris tel quel, jamais modifié. Si le nom ou le prénom du fichier diffère (sans tenir compte de la casse ni des accents), la ligne est signalée `ETUDIANT_DIFFERENT` : le matricule désigne peut-être une autre personne. **[Proposition]**
- Inscription existante pour l'année : ligne signalée `INSCRIPTION_EXISTANTE`, l'inscription n'est jamais modifiée par un import. **[Proposition]**
- Périmètre (A8) : `DONNEES_IMPORTER` est vérifiée sur le niveau de chaque ligne, une fois par niveau ; hors périmètre, la ligne est signalée `HORS_PERIMETRE` (et le refus journalisé `REFUS_ACCES`), les autres lignes restent importables.

## Codes d'erreur
| Code | Statut HTTP | Situation |
| --- | --- | --- |
| `ANNEE_NON_OUVERTE` | 422 | Année en préparation, clôturée ou archivée |
| `FORMAT_NON_RECONNU` | 422 | Ni classeur `.xlsx`, ni fichier `.csv` |
| `FICHIER_ILLISIBLE` | 422 | Classeur abîmé, CSV mal formé ou pas en UTF-8 |
| `FICHIER_VIDE` | 422 | Aucune ligne de données après l'en-tête |
| `ENTETES_INVALIDES` | 422 | En-tête vide ou en double |
| `CORRESPONDANCE_INVALIDE` | 422 | Colonne inconnue du modèle, en-tête absent du fichier ou utilisé deux fois |
| `COLONNE_OBLIGATOIRE_ABSENTE` | 422 | Colonne obligatoire sans en-tête correspondant |
| `TYPE_NON_DISPONIBLE` | 422 | Type de données pas encore enregistrable |
| `IMPORT_DEJA_VALIDE` | 409 | Second envoi de la validation |
| `RESSOURCE_INTROUVABLE` | 404 | Année ou import inconnus dans l'école, aperçu expiré |

Codes d'anomalie de ligne (dans l'aperçu et le rapport, pas des erreurs HTTP) :

| Code | Type de données | Situation |
| --- | --- | --- |
| `VALEUR_OBLIGATOIRE` | Tous | Colonne obligatoire vide |
| `NIVEAU_INCONNU`, `FILIERE_INCONNUE`, `SPECIALITE_INCONNUE` | Étudiants | Code inconnu dans l'école |
| `CLASSE_INCONNUE` | Étudiants | Libellé de classe inconnu pour l'année |
| `FILIERE_NE_COUVRE_PAS_NIVEAU`, `SPECIALITE_HORS_FILIERE`, `CLASSE_INCOHERENTE` | Étudiants | Placement incohérent |
| `STATUT_INSCRIPTION_INCONNU`, `DATE_INVALIDE`, `VALEUR_TROP_LONGUE` | Étudiants | Valeur illisible ou trop longue |
| `DOUBLON_FICHIER` | Étudiants | Matricule déjà présent plus haut dans le fichier |
| `ETUDIANT_DIFFERENT` | Étudiants | Matricule connu, mais pour un autre nom |
| `INSCRIPTION_EXISTANTE` | Étudiants | Étudiant déjà inscrit pour l'année |
| `HORS_PERIMETRE` | Étudiants | Niveau hors du périmètre d'import de l'utilisateur |

## Journal d'audit
`IMPORT_ANALYSE` (aperçu produit) et `IMPORT_VALIDE` (avant et après), sur l'entité `ImportFichier` : métadonnées seulement, jamais le contenu du fichier ni une note.

## Interfaces de service
| Interface | Méthodes | Appelant |
| --- | --- | --- |
| `ImportService` | `analyser`, `importer`, `lister`, `lire`, `modele` | Routes `/imports` |
| `TraitementImport` (interne) | `type`, `controler`, `enregistrer` | `ImportServiceImpl` ; une implémentation par type de données : `TraitementEtudiants` (lot 2), lots 3 à 5 à venir |
| `EtudiantService` | `rechercher`, `lire`, `inscriptions` | Routes `/etudiants`, `/inscriptions-annuelles` |

M3 : `ReferentielService` gagne `filieres()`, `specialites()` et `classes(anneeId)`, listes complètes de l'école pour rattacher les lignes d'un fichier en une seule lecture.

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `LectureFichierTest` | CSV `;` et `,`, BOM, guillemets, lignes vides et numéros de ligne ; classeur, lignes courtes ; format inconnu, CSV non UTF-8, classeur abîmé, fichier vide, en-têtes vides ou en double |
| `CorrespondanceColonnesTest` | Rapprochement sans casse ni accents, alias, colonnes manquantes, vérification d'une correspondance choisie, rangement des valeurs ; noms des colonnes de chaque modèle |
| `ImportFichierTest` | Expiration à 24 heures, validation qui efface le contenu, seconde validation refusée, copie défensive du contenu |
| `ImportServiceImplTest` | Aperçu (correspondance, anomalies, empreinte, journal), année non ouverte, type sans traitement, validation avec lignes exclues et en anomalie, correspondance choisie, import inconnu ou expiré, nom de fichier |
| `ModelesImportTest` | Chaque modèle, en `.xlsx` et en `.csv`, se relit avec ses colonnes et son exemple |
| `AutorisationsImportTest`, `PurgeImportsTest` | Permission selon le type ; limite de la purge |
| `ImportControllerTest` | 401 sans jeton, 201 et `Location`, 400, validation, historique, téléchargement du modèle |
| `ImportIntegrationTest` | PostgreSQL : 401, 403 selon le type (`RATTRAPAGE_SAISIR`), aperçu en attente et journal, année non ouverte, format inconnu, type pas encore enregistrable, isolation SJI/SJM, purge native |
| `InscriptionAnnuelleTest` | Filière couvrant le niveau, spécialité de la filière, classe cohérente, provenance |
| `TraitementEtudiantsTest` | Lignes cohérentes ; chaque anomalie sur sa colonne ; étudiant connu (même personne, autre nom, déjà inscrit) ; périmètre vérifié une fois par niveau ; enregistrement (étudiants créés ou repris, inscriptions, provenance) ; dates |
| `EtudiantServiceImplTest`, `EtudiantControllerTest` | Recherche, étudiant d'une autre école, population hors périmètre (403) ou d'une autre école (404) ; 401, 400, réponses |
| `EtudiantsImportIntegrationTest` | PostgreSQL : CSV importé avec provenance et consulté (recherche, fiche, population), réimport en classeur sans doublon, 403 sans `DOSSIER_CONSULTER`, chaque école rattachée à son référentiel, isolation SJI/SJM. Le refus de périmètre est couvert par les tests unitaires : il est journalisé dans sa propre transaction, qui ne voit pas les écoles du test |

## Écarts avec le SPEC.md
- Routes de la section 9 du SPEC (marquées [Proposition]) implémentées telles quelles, avec la recherche `q` sur `/etudiants`. `/inscriptions-annuelles` exige `anneeId` et `niveauId` : le périmètre se vérifie sur le niveau. `/etudiants` ne vérifie que la permission (un étudiant n'a pas de niveau hors de ses inscriptions).
- L'aperçu répond 201 avec `Location` : il crée l'import en attente.
- `ImportFichier` porte aussi `statut`, `contenu`, `dateValidation`, `nbImportees` et `nbExclues` (décision 0009).
- Le contrôle de périmètre (A8) par niveau se fait ligne à ligne dans chaque traitement : le socle ne connaît pas le niveau des données.
- La colonne `classe` du modèle des étudiants porte le libellé de la classe (M3 ne donne pas de code aux classes).
- `InscriptionService` (lecture pour M6 et M7, [Proposition] du SPEC) n'existe pas encore : il viendra avec ses appelants.
