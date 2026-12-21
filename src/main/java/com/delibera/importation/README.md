# M5 – Import

## Rôle
Seule porte d'entrée des données (BNF11) : le gestionnaire téléverse un classeur `.xlsx` ou un fichier `.csv`, vérifie la correspondance des colonnes et les anomalies **avant tout enregistrement**, puis valide (CU03 ; CU07 pour les notes de rattrapage). Une note n'est jamais écrasée (BNF04).

Spécification : [`SPEC.md`](SPEC.md). Décisions : [`0009`](../../../../../../docs/decisions/0009-import-modeles-fichier-cloture-saisie.md) (modèles provisoires, fichier en attente, notes après clôture, saisie manuelle), [`0010`](../../../../../../docs/decisions/0010-import-lecture-evaluation-dette.md) (bibliothèques de lecture, `Evaluation`, dette), [`0011`](../../../../../../docs/decisions/0011-import-maquette-inscriptions-pedagogiques.md) (maquette et inscriptions aux enseignements), [`0012`](../../../../../../docs/decisions/0012-import-notes-et-acquis.md) (notes et année des acquis), [`0013`](../../../../../../docs/decisions/0013-acquis-et-regles-de-calcul.md) (acquis).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Socle : modèles téléchargeables, lecture `.xlsx`/`.csv`, correspondance des colonnes, aperçu, validation atomique, historique, purge des aperçus expirés | CU03, CU07 | Terminée | feature/importation-socle |
| Étudiants et inscriptions annuelles : import (`ETUDIANTS_INSCRIPTIONS`), consultation | CU03 | Terminée | feature/importation-etudiants |
| Maquette (`MAQUETTE`), inscriptions aux enseignements (`INSCRIPTIONS_PEDAGOGIQUES`) | CU03 | Terminée | feature/importation-maquette |
| Notes de la session normale (`NOTES`) et du rattrapage (`NOTES_RATTRAPAGE`), `Evaluation` (M3), remplacement sans écrasement | CU03, CU07 | Terminée (refus après clôture : avec M7) | feature/importation-notes |
| Acquis des années antérieures et équivalences (`ACQUIS`), `AcquisEC` | CU03 | Terminée (lot 5a) | feature/importation-acquis |
| Lecture pour M6 et M7 (`InscriptionService`), saisie manuelle d'une note (`NOTE_SAISIR`, décision 0009) | CU03 | Terminée (lot 5b ; refus après clôture : avec M7) | feature/importation-lecture-saisie |

Chaque type de données a son traitement. Un type sans traitement s'analyserait (aperçu, anomalies de valeurs obligatoires) mais sa validation répondrait `TYPE_NON_DISPONIBLE`.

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
| POST | `/api/v1/notes` (inscription pédagogique, évaluation, valeur, statut) | `NOTE_SAISIR` sur le niveau (A8), `RATTRAPAGE_SAISIR` pour une évaluation de rattrapage | 201, note saisie ; 200, note identique à la note active, inchangée | 400, 403, 404, 422 (`ANNEE_NON_OUVERTE`, `NOTE_INCOHERENTE`, `NOTE_INVALIDE`) |

Permission du type : `DONNEES_IMPORTER`, sauf `NOTES_RATTRAPAGE` qui exige `RATTRAPAGE_SAISIR` (`AutorisationsImport`, appelé dans `@PreAuthorize` : un refus est journalisé `REFUS_ACCES`).

## Modèle
Migrations `V13__creer_table_import_fichier.sql`, `V14__creer_tables_etudiant_inscription.sql`, `V15__creer_table_inscription_pedagogique.sql`, `V17__creer_table_note.sql`, `V18__creer_table_acquis_ec.sql` et `V19__inserer_permission_note_saisir.sql` (`NOTE_SAISIR`, accordée au gestionnaire académique prédéfini) (la V16 crée la table `evaluation` de M3).

- **`ImportFichier`** (`EntiteEcole`) : année (clé étrangère composée `(id, ecole_id)` vers `annee_academique`), `typeDonnees`, `statut` (`EN_ATTENTE` → `VALIDE`), `nomFichier` (sans chemin, 255 caractères), `empreinteSha256`, `contenu` (`bytea`, seulement en attente), `dateImport`, `dateValidation`, `nbLignes`, `nbAnomalies`, `nbImportees`, `nbExclues`. `expireLe()`, `verifierValidable(maintenant)`, `valider(...)`.
- **`TypeDonneesImport`** : six types, chacun avec son libellé, sa permission et les colonnes de son modèle (`ColonneModele` : nom, description, obligatoire, exemple fictif, alias). Modèles **provisoires** (décision 0009).
- **`Etudiant`** (`EntiteEcole`) : `matricule` (30 caractères, unique dans l'école, non modifiable), `nom`, `prenom` (100 caractères), `importId` (provenance, nul pour une saisie). `getNomComplet()` : prénom puis nom.
- **`InscriptionAnnuelle`** (`EntiteEcole`) : étudiant, année, niveau, filière, spécialité et classe facultatives (associations vers M3, clés étrangères composées `(id, ecole_id)`), `statut` (`StatutInscription` : `NOUVEAU`, `PASSANT`, `REDOUBLANT`), `dateInscription` facultative, `importId`. `verifier(annee, placement)` applique les invariants de la section 7 du SPEC. Une seule par étudiant et par année (contrainte unique).
- **`InscriptionPedagogique`** (`EntiteEcole`) : inscription annuelle, enseignement de la maquette (M3, clés étrangères composées), `motif` (`MotifInscriptionEC` : `NORMAL`, `DETTE`), `detteId` (clé étrangère vers `dette` depuis V20, décisions 0010, 0017 et 0024 ; rattachée à l'import ou à la pré-délibération, `rattacherDette`), `importId`. `verifier(...)` applique l'invariant `inscriptionCoherente` (même année ; pour `NORMAL`, niveau de l'étudiant et UE ouverte à sa filière et à sa spécialité). Une seule par inscription annuelle et par enseignement (contrainte unique).
- **`Note`** (`EntiteEcole`) : inscription pédagogique, évaluation (M3), `valeur` (0 à 20, deux décimales, présente si et seulement si le statut est `PRESENT`), `statut` (`StatutNote` : `PRESENT`, `ABSENT`, `ABSENT_JUSTIFIE`, `FRAUDE`, `DISPENSE`), `dateSaisie`, `origine` (`OrigineNote` : `IMPORT`, `SAISIE`), `active`, `noteRemplacee`, `importId`. **Jamais modifiée ni supprimée** : `remplacerPar(nouvelle)` la rend inactive et la nouvelle la désigne. Une seule note active par inscription et par évaluation (index unique partiel), une note n'est remplacée qu'une fois.
- **`AcquisEC`** (`EntiteEcole`) : étudiant, EC (catalogue de M3), année d'acquisition, `credits` (positifs), `origine` (`OrigineAcquis` : `DELIBERATION`, `IMPORT_HISTORIQUE`, `EQUIVALENCE`), `dateAcquisition`, `importId`, `deliberationId` (délibération qui l'a accordé, V24, décision 0023). Un EC n'est crédité qu'une fois par étudiant (T10, contrainte unique). Jamais modifié ; seul un acquis accordé par une délibération peut être retiré, par une nouvelle clôture de celle-ci (décision 0023).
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
- Périmètre (A8) : `DONNEES_IMPORTER` est vérifiée sur le niveau de chaque ligne, une fois par niveau (`PerimetreImport`, commun aux traitements) ; hors périmètre, la ligne est signalée `HORS_PERIMETRE` (et le refus journalisé `REFUS_ACCES`), les autres lignes restent importables.

### Maquette (lot 3)
- Une ligne = un type d'évaluation d'un EC d'une UE, à un niveau, un semestre et pour une filière (spécialité facultative). Les lignes d'une même UE, d'un même niveau et d'un même semestre forment **une UE programmée** (`MaquetteUE`) : filières et spécialités réunies, un enseignement par EC, ses types d'évaluation.
- Rattachement : semestre de l'année par son libellé **ou son rang** (« S1 » ou « 1 ») ; niveau, filière, spécialité par leur code. UE et EC inconnus sont **ajoutés au catalogue** avec le libellé du fichier ; une UE ou un EC connus sont repris tels quels (le libellé du fichier est alors ignoré). Décision 0011.
- Colonnes facultatives (décision 0011) : `libelle_evaluation`, libellé de l'évaluation unique dans l'EC, par défaut le type (`CC`, `TP`, `SN`, `RAT`) ; `obligatoire`, `OUI` (défaut) ou `NON` pour une UE optionnelle, la même sur toutes les lignes de l'UE (`OBLIGATOIRE_INCOHERENT`, `OUI_NON_INVALIDE`). Pourcentage avec un point ou une virgule.
- Une UE programmée est enregistrée **entière ou pas du tout** : si l'une de ses lignes est en anomalie, les autres sont signalées `UE_INCOMPLETE`. Une ligne exclue à la validation retire son évaluation de l'UE, qui est contrôlée de nouveau sans elle. Les règles de M3 (pourcentages, crédits, filière couvrant le niveau, spécialité de la filière, EC en double…) sont signalées sur toutes les lignes de l'UE, avec le code de M3. **[Proposition]**
- Crédits ou évaluation différents d'une ligne à l'autre pour un même EC : `CREDITS_INCOHERENTS`, `EVALUATION_INCOHERENTE`.
- UE déjà programmée à ce niveau et à ce semestre : `MAQUETTE_EXISTANTE`, jamais modifiée par un import (la modification passe par M3). Décision 0011.
- Périmètre : sur le niveau de chaque ligne.

### Inscriptions aux enseignements (lot 3)
- Rattachement : l'inscription annuelle de l'étudiant pour l'année de l'import (par matricule), l'EC par son code dans la maquette de l'année.
- `NORMAL` : l'enseignement de l'EC dans une UE du niveau de l'étudiant, ouverte à sa filière et à sa spécialité (section 7 du SPEC). `DETTE` : l'enseignement de l'EC dans un **niveau antérieur** (même cycle, numéro inférieur à celui de l'étudiant, décision 0011) ; rattaché à la dette ouverte de l'étudiant pour cet EC, lue par M7 (port `DettesOuvertes`, décision 0024). Si l'étudiant a déjà une délibération clôturée sans cette dette : anomalie `DETTE_INCONNUE`. Sans historique dans Delibera, la reprise est acceptée sans lien ; la pré-délibération rattache plus tard les reprises restées sans lien.
- Aucun enseignement : `ENSEIGNEMENT_INTROUVABLE` ; plusieurs (EC programmé dans plusieurs UE ou semestres) : `ENSEIGNEMENT_AMBIGU`.
- Étudiant sans inscription pour l'année : `ETUDIANT_NON_INSCRIT` ; EC absent de la maquette : `EC_INCONNU` ; motif inconnu : `MOTIF_INCONNU` ; même étudiant et même enseignement plus haut dans le fichier : `DOUBLON_FICHIER` ; déjà inscrit : `INSCRIPTION_PEDAGOGIQUE_EXISTANTE` (jamais modifiée).
- Périmètre : sur le niveau de l'inscription annuelle de l'étudiant.

### Notes (lot 4)
- Un traitement par session : `NOTES` (session normale, `DONNEES_IMPORTER`) et `NOTES_RATTRAPAGE` (CU07, `RATTRAPAGE_SAISIR`). La session de l'année doit être définie dans M3 (`SESSION_ABSENTE` sinon).
- Rattachement : l'inscription de l'étudiant (par matricule) à l'enseignement de l'EC (par code) pour l'année de l'import ; le type d'évaluation de cet enseignement par sa nature (`CC`, `TP`, `SN` ; toujours `RAT` au rattrapage). S'il y en a plusieurs de même nature, la colonne `evaluation` désigne l'un d'eux par son libellé (décision 0012).
- Évaluation (M3) : celle du type, de la session et du libellé de la colonne `evaluation` (par défaut celui du type), créée au besoin par `ReferentielService.evaluation(...)` ; sa date est la première donnée dans le fichier ; une autre date pour la même évaluation est signalée `DATE_EVALUATION_INCOHERENTE` (décision 0012). La date d'une évaluation déjà en base n'est pas modifiée.
- Valeur : 0 à 20, deux décimales au plus, point ou virgule ; vide si le statut n'est pas `PRESENT`, y compris `FRAUDE` et `DISPENSE` (décision 0012).
- **Jamais d'écrasement** (BNF04) : une note active de la même inscription et de la même évaluation est remplacée — elle reste en base, inactive, désignée par la nouvelle — et chaque remplacement est journalisé `NOTE_REMPLACEE` (avant, après). Une note identique à la note active (même valeur à l'échelle près, même statut) est ignorée : ni nouvelle note ni journal, la ligne compte comme importée (décision 0012).
- Anomalies : `ETUDIANT_NON_INSCRIT`, `EC_INCONNU`, `NON_INSCRIT_ENSEIGNEMENT`, `ENSEIGNEMENT_AMBIGU`, `TYPE_EVALUATION_INCONNU`, `RAT_HORS_RATTRAPAGE` (note RAT dans le fichier de la session normale), `TYPE_EVALUATION_ABSENT` (nature non prévue par la maquette), `TYPE_EVALUATION_AMBIGU`, `NOTE_INVALIDE`, `NOMBRE_INVALIDE`, `STATUT_NOTE_INCONNU`, `DATE_INVALIDE`, `DATE_EVALUATION_INCOHERENTE`, `VALEUR_TROP_LONGUE`, `SESSION_ABSENTE`, `DOUBLON_FICHIER` (même étudiant et même évaluation), `HORS_PERIMETRE`.
- **Pas encore contrôlé** : délibération en séance ou clôturée (refus de CU07, `DELIBERATION_CLOTUREE`) — M7 n'existe pas, aucune délibération n'est clôturée (SPEC, section 10) ; note RAT sur un EC déjà validé en session normale — il faut le calcul de M6.

### Acquis (lot 5a)
- Le fichier s'importe sur l'année ouverte ; chaque ligne porte l'année d'acquisition (colonne `annee`), qui peut être antérieure et clôturée (décision 0012). Un acquis `IMPORT_HISTORIQUE` porte sur une année antérieure (`ANNEE_NON_ANTERIEURE` sinon) ; une `EQUIVALENCE` peut porter sur l'année de l'import ; une année postérieure : `ANNEE_POSTERIEURE` ; inconnue : `ANNEE_INCONNUE` (décision 0013).
- Étudiant : celui d'une inscription annuelle de l'année de l'import (`ETUDIANT_NON_INSCRIT` sinon) ; le périmètre se vérifie sur le niveau de cette inscription (décision 0013).
- EC : par son code dans le catalogue (`EC_INCONNU`), qu'il soit programmé ou non cette année.
- Crédits : entier positif (`NOMBRE_INVALIDE`, `CREDITS_INVALIDES`). Si la maquette de l'année d'acquisition programme l'EC, ses crédits (`CREDITS_INCOHERENTS` sinon) ; une année sans maquette dans Delibera n'est pas contrôlée (décision 0013).
- Origine : `IMPORT_HISTORIQUE` ou `EQUIVALENCE` ; `DELIBERATION` est réservée à la clôture (M7) : `ORIGINE_ACQUIS_INVALIDE`.
- Date : colonne `date_acquisition` (`DATE_INVALIDE`) ; sans date, la fin de l'année d'acquisition (décision 0013).
- Un EC déjà crédité à l'étudiant : `ACQUIS_EXISTANT` (jamais modifié) ; deux fois dans le fichier : `DOUBLON_FICHIER`.

### Saisie manuelle d'une note (lot 5b, décision 0009)
- Le gestionnaire choisit l'inscription pédagogique de l'étudiant et une évaluation **déjà créée** (par l'import des notes) : la saisie ne crée pas d'évaluation. **[Proposition]**
- Contrôles : inscription et évaluation de l'école (404 sinon), évaluation du même enseignement (`NOTE_INCOHERENTE`), valeur et statut (`NOTE_INVALIDE`), année de l'inscription ouverte (`ANNEE_NON_OUVERTE`), permission sur le niveau de l'étudiant.
- Une note active de la même évaluation n'est jamais modifiée : la nouvelle note (`origine = SAISIE`) la remplace et le remplacement est journalisé `NOTE_REMPLACEE` ; une première note est journalisée `NOTE_SAISIE`. Une note identique à la note active ne crée rien (200, comme à l'import, décision 0012).
- **Pas encore contrôlé** : délibération clôturée (`DELIBERATION_CLOTUREE`), avec M7.

### Lecture pour M6 et M7 (lot 5b)
`InscriptionService`, sans contrôle d'accès (l'appelant, M7, vérifie son utilisateur), par requêtes groupées (A1) : `inscriptions(anneeId, niveauId)`, `pedagogiques(inscriptionAnnuelleIds)` (avec enseignement, EC et types d'évaluation), `notesActives(inscriptionPedagogiqueIds)` (avec évaluation, type et session), `acquis(etudiantIds)`, `enregistrerAcquis(acquis)` (clôture de M7 ; `ACQUIS_EXISTANT`, 409, si un EC est déjà crédité), `acquisDeLaDeliberation(deliberationId)`, `retirerAcquis(acquis)` (acquis d'une délibération seulement, quand une nouvelle clôture ne les confirme plus).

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
| `NIVEAU_INCONNU`, `FILIERE_INCONNUE`, `SPECIALITE_INCONNUE` | Étudiants, maquette | Code inconnu dans l'école |
| `CLASSE_INCONNUE` | Étudiants | Libellé de classe inconnu pour l'année |
| `FILIERE_NE_COUVRE_PAS_NIVEAU`, `SPECIALITE_HORS_FILIERE`, `CLASSE_INCOHERENTE` | Étudiants | Placement incohérent |
| `STATUT_INSCRIPTION_INCONNU`, `DATE_INVALIDE` | Étudiants | Valeur illisible |
| `VALEUR_TROP_LONGUE` | Étudiants, maquette | Valeur trop longue pour la colonne |
| `DOUBLON_FICHIER` | Étudiants, inscriptions aux enseignements | Matricule (ou étudiant et enseignement) déjà présent plus haut dans le fichier |
| `ETUDIANT_DIFFERENT` | Étudiants | Matricule connu, mais pour un autre nom |
| `INSCRIPTION_EXISTANTE` | Étudiants | Étudiant déjà inscrit pour l'année |
| `SEMESTRE_INCONNU` | Maquette | Ni libellé ni rang d'un semestre de l'année |
| `TYPE_EVALUATION_INCONNU`, `NOMBRE_INVALIDE`, `OUI_NON_INVALIDE` | Maquette | Type autre que `CC`, `TP`, `SN`, `RAT` ; crédits ou pourcentage illisibles ; `obligatoire` autre que `OUI`/`NON` |
| `CREDITS_INCOHERENTS`, `EVALUATION_INCOHERENTE`, `OBLIGATOIRE_INCOHERENT` | Maquette | Un même EC ou une même UE décrits différemment d'une ligne à l'autre |
| `MAQUETTE_EXISTANTE` | Maquette | UE déjà programmée à ce niveau et à ce semestre |
| `UE_INCOMPLETE` | Maquette | Une autre ligne de l'UE est en anomalie |
| Codes de M3 (`POURCENTAGES_INVALIDES`, `CREDITS_INVALIDES`, `FILIERE_NE_COUVRE_PAS_NIVEAU`, `EC_EN_DOUBLE`…) | Maquette | Règle de la maquette non respectée |
| `ETUDIANT_NON_INSCRIT`, `EC_INCONNU`, `MOTIF_INCONNU` | Inscriptions aux enseignements | Pas d'inscription pour l'année, EC hors maquette, motif autre que `NORMAL`/`DETTE` |
| `DETTE_INCONNUE` | Inscriptions aux enseignements | Reprise d'un EC que la dernière délibération clôturée de l'étudiant ne lui doit pas (décision 0024) |
| `ENSEIGNEMENT_INTROUVABLE`, `ENSEIGNEMENT_AMBIGU` | Inscriptions aux enseignements | Aucun ou plusieurs enseignements possibles |
| `INSCRIPTION_PEDAGOGIQUE_EXISTANTE` | Inscriptions aux enseignements | Étudiant déjà inscrit à l'enseignement |
| `SESSION_ABSENTE` | Notes | Session normale ou de rattrapage non définie pour l'année (M3) |
| `NON_INSCRIT_ENSEIGNEMENT` | Notes | Étudiant non inscrit à l'enseignement de l'EC |
| `RAT_HORS_RATTRAPAGE`, `TYPE_EVALUATION_ABSENT`, `TYPE_EVALUATION_AMBIGU` | Notes | Note RAT hors rattrapage ; nature non prévue pour l'EC ; plusieurs évaluations de même nature sans libellé |
| `DATE_EVALUATION_INCOHERENTE` | Notes | Même évaluation avec une autre date plus haut dans le fichier |
| `NOTE_INVALIDE`, `STATUT_NOTE_INCONNU` | Notes | Valeur hors de 0 à 20, plus de deux décimales, manquante pour un présent ou donnée pour un absent ; statut inconnu |
| `ANNEE_INCONNUE`, `ANNEE_POSTERIEURE`, `ANNEE_NON_ANTERIEURE` | Acquis | Année d'acquisition inconnue, postérieure à l'année de l'import, ou égale pour un acquis historique |
| `CREDITS_INVALIDES`, `ORIGINE_ACQUIS_INVALIDE` | Acquis | Crédits nuls ou négatifs ; origine autre que `IMPORT_HISTORIQUE` ou `EQUIVALENCE` |
| `ACQUIS_EXISTANT` | Acquis | EC déjà crédité à l'étudiant (T10) |
| `HORS_PERIMETRE` | Tous | Niveau hors du périmètre d'import de l'utilisateur (`RATTRAPAGE_SAISIR` pour le rattrapage) |

## Journal d'audit
`IMPORT_ANALYSE` (aperçu produit) et `IMPORT_VALIDE` (avant et après), sur l'entité `ImportFichier` : métadonnées seulement, jamais le contenu du fichier. `NOTE_SAISIE` sur l'entité `Note` (première note saisie à la main) : sa trace. `NOTE_REMPLACEE` sur l'entité `Note` (ancienne note) : identifiant, valeur, statut et origine de l'ancienne et de la nouvelle note (BNF03).

## Interfaces de service
| Interface | Méthodes | Appelant |
| --- | --- | --- |
| `ImportService` | `analyser`, `importer`, `lister`, `lire`, `modele` | Routes `/imports` |
| `TraitementImport` (interne) | `type`, `controler`, `enregistrer` | `ImportServiceImpl` ; une implémentation par type de données : `TraitementEtudiants` (lot 2), `TraitementMaquette`, `TraitementInscriptionsPedagogiques` (lot 3), `TraitementNotes.Normale` et `TraitementNotes.Rattrapage` (lot 4), `TraitementAcquis` (lot 5a) |
| `EtudiantService` | `rechercher`, `lire`, `inscriptions` | Routes `/etudiants`, `/inscriptions-annuelles` |
| `SaisieNoteService` | `saisir` | Route `/notes` |
| `InscriptionService` | `inscriptions`, `pedagogiques`, `notesActives`, `acquis`, `enregistrerAcquis`, `acquisDeLaDeliberation`, `retirerAcquis` | M7 (pré-délibération, clôture), pour M6 |

M3 : `ReferentielService` gagne `filieres()`, `specialites()`, `classes(anneeId)`, `semestres(anneeId)`, `ues()`, `ecs()` et `maquettes(anneeId)`, listes complètes pour rattacher les lignes d'un fichier en une seule lecture, et `ajouter(UE)`, `ajouter(EC)`, `programmer(MaquetteUE)` pour enregistrer la maquette importée (mêmes conflits que les routes de M3, sans journal par UE : l'import est journalisé `IMPORT_VALIDE`). Lot 4 : `sessions(anneeId)` (sans erreur si aucune session) et `evaluation(type, session, libelle, date)` (existante ou créée, décision 0010). Lot 5a : `annees()` (années de l'école, sans erreur pour un code inconnu).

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
| `TraitementMaquetteTest` | Lignes cohérentes (semestre par rang, codes sans casse, virgule) ; UE programmée construite et enregistrée, UE et EC nouveaux ajoutés ; anomalies de ligne et `UE_INCOMPLETE` ; règles de M3, crédits incohérents, UE déjà programmée ; UE optionnelle, colonne `obligatoire` illisible ou incohérente ; périmètre |
| `TraitementInscriptionsPedagogiquesTest` | `NORMAL` et `DETTE` rattachés à leur enseignement et enregistrés ; chaque anomalie sur sa colonne ; dette sur un niveau antérieur seulement, dette ambiguë ; périmètre ; invariant `inscriptionCoherente` (`NORMAL` et `DETTE`) ; reprise rattachée à sa dette, `DETTE_INCONNUE` si l'historique ne la connaît pas, acceptée sans lien sans historique (décision 0024) |
| `EtudiantServiceImplTest`, `EtudiantControllerTest` | Recherche, étudiant d'une autre école, population hors périmètre (403) ou d'une autre école (404) ; 401, 400, réponses |
| `EtudiantsImportIntegrationTest` | PostgreSQL : CSV importé avec provenance et consulté (recherche, fiche, population), réimport en classeur sans doublon, 403 sans `DOSSIER_CONSULTER`, chaque école rattachée à son référentiel, isolation SJI/SJM. Le refus de périmètre est couvert par les tests unitaires : il est journalisé dans sa propre transaction, qui ne voit pas les écoles du test |
| `SaisieNoteServiceImplTest` | Première note journalisée `NOTE_SAISIE` ; correction qui remplace sans modifier, désactivation avant insertion ; note identique sans effet ; rattrapage soumis à `RATTRAPAGE_SAISIR` ; évaluation d'un autre enseignement, valeur invalide, autre école, année clôturée |
| `InscriptionServiceImplTest`, `NoteControllerTest` | Listes vides sans requête, acquis de la clôture enregistrés, EC déjà crédité refusé ; route : 401, 201, 200, 400 |
| `NoteTest` | Valeur selon le statut, même résultat (valeur à l'échelle près, statut), évaluation d'un autre enseignement refusée, remplacement qui désactive sans modifier |
| `TraitementNotesTest` | Notes enregistrées avec leur évaluation (créée une fois par type et libellé) ; chaque anomalie sur sa colonne ; note active remplacée sans écrasement, désactivation avant insertion, journal `NOTE_REMPLACEE` ; note identique ignorée ; date incohérente signalée, date de l'évaluation prise sur la première ligne qui en donne une ; rattrapage (RAT seulement, `RATTRAPAGE_SAISIR`) ; session absente |
| `TraitementAcquisTest` | Acquis enregistrés (année antérieure, équivalence, date par défaut) ; chaque anomalie sur sa colonne ; hors périmètre ; crédits positifs exigés par `AcquisEC` |
| `MaquetteImportIntegrationTest` | PostgreSQL : maquette importée (UE en anomalie écartée, UE et EC ajoutés), puis étudiants et inscriptions aux enseignements (`NORMAL`, `DETTE`), réimport sans doublon ; UE déjà programmée non réimportée ; notes de la session normale, correction qui remplace la note (ancienne inactive, journalisée) et note inchangée ignorée, notes de rattrapage ; note corrigée à la main (`POST /notes`), saisie identique sans effet, 403 sans `NOTE_SAISIR`, permission accordée au gestionnaire prédéfini (V19) ; acquis d'une année clôturée et équivalence importés sur l'année ouverte, crédits contraires à la maquette signalés, second import sans doublon |

## Écarts avec le SPEC.md
- Routes de la section 9 du SPEC (marquées [Proposition]) implémentées telles quelles, avec la recherche `q` sur `/etudiants`. `/inscriptions-annuelles` exige `anneeId` et `niveauId` : le périmètre se vérifie sur le niveau. `/etudiants` ne vérifie que la permission (un étudiant n'a pas de niveau hors de ses inscriptions).
- L'aperçu répond 201 avec `Location` : il crée l'import en attente.
- `ImportFichier` porte aussi `statut`, `contenu`, `dateValidation`, `nbImportees` et `nbExclues` (décision 0009).
- Le contrôle de périmètre (A8) par niveau se fait ligne à ligne dans chaque traitement : le socle ne connaît pas le niveau des données.
- La colonne `classe` du modèle des étudiants porte le libellé de la classe (M3 ne donne pas de code aux classes).
- `InscriptionService` ([Proposition] du SPEC) : la lecture des inscriptions pédagogiques et des notes actives est découpée en `pedagogiques` et `notesActives`, pour que M7 charge chaque niveau en quelques requêtes groupées (A1) ; les appelants (M7) viendront ensuite.
- La colonne `semestre` du modèle de la maquette porte le libellé ou le rang du semestre (M3 ne donne pas de code aux semestres) ; les colonnes facultatives `libelle_evaluation` et `obligatoire` sont ajoutées (décision 0011).
- `ReferentielService.evaluation(...)` reçoit le type d'évaluation et la session plutôt que leurs identifiants (SPEC de M3, section 7) : M5 les tient déjà.
- Une note se rattache à son inscription pédagogique et à son évaluation ; `InscriptionPedagogique.getNotesActives()` ([Proposition] du SPEC) est remplacée par `InscriptionService.notesActives(...)`.
- `SaisieNoteService.saisir` rend une `NoteSaisie` (au lieu de `NoteResume`), qui dit si la note a été créée.
