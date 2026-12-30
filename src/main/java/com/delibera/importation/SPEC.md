# M5 – Import : spécifications

> **Sources** : cahier d'analyse v2.3 (§3.4 CU03 et CU07, §4.1, §4.2.2, §4.2.4, §4.2.7, §5.5, §5.9), cahier de conception (version en ligne de fin novembre 2026 : §2.2, §2.3, §6.1.3, §6.1.5, §6.1.8), cahier des charges technique (BF05, BF11, BNF04, BNF11).
> **Maquettes Figma** : [Écrans – Import des données](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=122-14419) · [Rattrapage – saisie des notes (section « Préparation et clôture »)](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=133-18472).
> **Prototype Figma** : [import des notes → pré-délibération](https://www.figma.com/proto/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=122-14421&starting-point-node-id=122%3A14421).
> État de l'implémentation : [`README.md`](README.md).
> Ce fichier est la référence pour développer le module. Les éléments marqués **[Proposition]** ne figurent pas dans les cahiers : faites-les valider par l'équipe avant de les implémenter.

## 1. Rôle

Seule porte d'entrée des données dans la plateforme, qui ne se connecte jamais au système d'information des écoles (BNF11). Le module :
- lit les fichiers Excel (`.xlsx`) ou CSV (UTF-8) selon des modèles téléchargeables ;
- propose la correspondance des colonnes et contrôle la cohérence de chaque ligne ;
- produit un rapport d'anomalies ;
- enregistre les données avec leur provenance (`ImportFichier`), **sans jamais écraser une note**.

Il gère les étudiants et leurs inscriptions, et les notes de la session normale et du rattrapage.

Paquetage : `com.delibera.importation`. Le nom n'est pas `import`, mot réservé de Java.

## 2. Exigences couvertes

| Code | Exigence |
| --- | --- |
| BF05 | Importer des fichiers Excel ou CSV selon des modèles standard : étudiants et inscriptions annuelles, maquette de l'année (UE, EC, crédits), inscriptions aux enseignements, notes par évaluation avec leur statut, acquis des années antérieures (2 à 3 ans) et équivalences. Écran de correspondance des colonnes et rapport d'anomalies. |
| BF11 | Importer les résultats de rattrapage, avant la délibération. |
| BNF04 | Les notes d'origine ne sont jamais écrasées. |
| BNF11 | Aucune connexion au système de l'école ; modèles d'import documentés, compatibles avec un export de la base existante (tables `data`, `evaluation`, `type_evaluation`, `enseignement`). |

## 3. Acteurs et permissions

| Cas | Acteur | Permission |
| --- | --- | --- |
| CU03 Importer les données | Gestionnaire académique | `DONNEES_IMPORTER` (périmètre : le niveau ou le cycle des données) |
| CU07 Saisir les résultats de rattrapage | Gestionnaire académique | `RATTRAPAGE_SAISIR` (périmètre : le niveau) |
| Saisir ou corriger une note à la main | Gestionnaire académique | `NOTE_SAISIR` (périmètre : le niveau) ; `RATTRAPAGE_SAISIR` pour une note RAT (décision 0009) |
| Consulter étudiants et inscriptions | Gestionnaire, jury, auditeur | `DOSSIER_CONSULTER` **[Proposition]** |

## 4. Cas d'utilisation

### CU03 – Importer les données

- **Préconditions** : l'année académique est `OUVERTE`.
- **Scénario principal** :
  1. Le gestionnaire choisit le type de données et l'année, et télécharge au besoin le modèle.
  2. Il téléverse un fichier `.xlsx` ou `.csv`.
  3. Le système propose la correspondance entre les colonnes du fichier et le modèle (**aperçu**). Le gestionnaire la valide.
  4. Le système contrôle la cohérence de chaque ligne (section 7), enregistre les lignes valides avec la référence du fichier, et affiche le nombre de lignes importées et d'anomalies.
- **Scénarios alternatifs** :
  - Anomalies : le système les liste ; le gestionnaire corrige les cellules dans l'aperçu (décision 0049), corrige le fichier ou exclut les lignes.
  - Fichier d'une année antérieure : les données sont rattachées à cette année, pour les crédits cumulés.
  - Format non reconnu : refus, avec proposition du modèle à télécharger.
  - Même fichier déjà importé (même empreinte SHA-256) : signalé au gestionnaire.
  - Note pour une délibération clôturée : ligne rejetée (anomalie `DELIBERATION_CLOTUREE`). La note ne peut être corrigée qu'après réouverture de la délibération (CU14) (décision 0009).
  - Aperçu non validé dans les 24 heures : l'import en attente est supprimé ; le gestionnaire téléverse à nouveau le fichier (décision 0009).
- **Postcondition** : données enregistrées avec leur fichier source ; aucune note écrasée ; rapport disponible.

### CU07 – Saisir les résultats de rattrapage

- **Préconditions** :
  - les notes de la session normale sont importées ;
  - l'école a organisé le rattrapage et en a établi la liste, **hors plateforme** ;
  - la délibération du niveau n'est **pas encore en séance**.
- **Scénario principal** : le gestionnaire choisit l'année, le niveau et la session de rattrapage, puis téléverse le fichier des notes RAT (type `NOTES_RATTRAPAGE`). Le système contrôle chaque ligne comme pour CU03, enregistre les notes dans la session de rattrapage et affiche le rapport.
- **Scénarios alternatifs** :
  - Note RAT sur un EC déjà acquis en session normale : la note est enregistrée et **signalée** sur l'écran « Résultats de rattrapage » de la délibération (M7), sans bloquer l'import. Le gestionnaire la confirme (elle compte, journal `NOTE_RAT_CONFIRMEE`) ou l'exclut (désactivée sans remplaçante, le calcul reprend la session normale, journal `NOTE_RAT_EXCLUE`). Sans action, elle remplace la SN comme toute note RAT (décision 0032).
  - Saisie au tableau : le gestionnaire saisit aussi les notes RAT attendues sur cet écran, plusieurs à la fois (décision 0032).
  - Pré-délibération déjà lancée : elle doit être relancée (M7) pour intégrer ces notes.
  - Délibération en séance ou clôturée : **import refusé**. Une correction passe par une réclamation (CU14).
- **Effet au calcul** : à la pré-délibération, chaque note RAT remplace la SN de son EC (mode `REMPLACE_SN`, algorithme A3).

### Saisie manuelle d'une note (décision 0009)

- **Acteur** : gestionnaire académique, avec `NOTE_SAISIR` (`RATTRAPAGE_SAISIR` pour une note RAT).
- **Préconditions** : l'étudiant est inscrit à l'enseignement de l'évaluation ; la délibération du niveau n'est pas clôturée (ou elle a été rouverte, CU14). Pour une note RAT, les préconditions de CU07 s'appliquent.
- **Scénario principal** : le gestionnaire choisit l'étudiant et l'évaluation, saisit la valeur et le statut. Le système applique les contrôles d'une ligne d'import (section 7) et enregistre une note d'origine `SAISIE`.
- **Correction** : s'il existe déjà une note active pour cette évaluation, elle n'est jamais modifiée : `remplacerPar` la désactive et la relie à la nouvelle (BNF04), et le remplacement est journalisé (`NOTE_REMPLACEE`).
- **Refus** : délibération clôturée sans réouverture (`DELIBERATION_CLOTUREE`).

## 5. Types de données importables

| `TypeDonneesImport` | Contenu | Entités alimentées |
| --- | --- | --- |
| `ETUDIANTS_INSCRIPTIONS` | Étudiants et inscriptions annuelles : matricule, nom, prénom, niveau, filière, spécialité, classe, statut | `Etudiant`, `InscriptionAnnuelle` |
| `MAQUETTE` | UE, EC, crédits, types d'évaluation et pourcentages de l'année | `UE`, `EC`, `MaquetteUE`, `Enseignement`, `TypeEvaluation` (M3) |
| `INSCRIPTIONS_PEDAGOGIQUES` | Inscription de chaque étudiant aux enseignements (motif `NORMAL` ou `DETTE`) | `InscriptionPedagogique` |
| `NOTES` | Notes de la session normale (CC, TP, SN) par évaluation, avec leur statut | `Evaluation` (M3), `Note` |
| `NOTES_RATTRAPAGE` | Notes RAT de la session de rattrapage (CU07) | `Evaluation` (M3), `Note` |
| `ACQUIS` | EC acquis les années antérieures, et équivalences accordées | `AcquisEC` |

Les colonnes reprennent la structure des tables de Saint Jean (`data`, `evaluation`, `type_evaluation`, `enseignement`), pour qu'un simple export suffise. Les codes métier (`matricule`, `codeUE`, `codeEC`, codes de niveau et de filière) servent de clés de rattachement. **Modèles provisoires (décision 0009)** : l'équipe fixe les colonnes de chaque modèle sans attendre les exports de SJI ; l'écran de correspondance des colonnes absorbe les écarts. Les modèles seront ajustés à la réception des exports anonymisés.

## 6. Modèle de données

Toutes les entités héritent de `EntiteEcole`.

### ImportFichier

| Attribut | Type | Règle |
| --- | --- | --- |
| `nomFichier` | `String` | |
| `typeDonnees` | `TypeDonneesImport` | |
| `dateImport` | `LocalDateTime` | |
| `nbLignes`, `nbAnomalies` | `int` | |
| `empreinteSha256` | `String` | Signale un second import du même fichier |
| `contenu` | `byte[]` (`BYTEA`) | Fichier en attente entre l'aperçu et la validation ; effacé après validation (décision 0009) |
| `statut` | `StatutImport` (`EN_ATTENTE`, `VALIDE`) | Un import `EN_ATTENTE` de plus de 24 heures est supprimé (décision 0009) |
| `nbCorrections` | `int` | Cellules corrigées dans l'aperçu ; gardé après la validation (décision 0049) |

Ses corrections (`CorrectionImport` : ligne, position de colonne, valeur) remplacent les cellules du fichier jusqu'à la validation, puis sont effacées avec le contenu (décision 0049).

Méthodes : `valider() : RapportImport`, `rapport() : RapportImport`.

Il concerne une `AnneeAcademique`. Il alimente (0..1 – 0..*) : `Etudiant`, `InscriptionAnnuelle`, `InscriptionPedagogique`, `Note`, `AcquisEC`, `MaquetteUE`.

### Etudiant

`matricule : String` (unique dans l'école), `nom : String`, `prenom : String`, `getNomComplet() : String`. Il est accueilli par une `Ecole` et n'a pas de lien direct à une classe.

### InscriptionAnnuelle

| Attribut | Type |
| --- | --- |
| `dateInscription` | `LocalDate` |
| `statut` | `StatutInscription` (`NOUVEAU`, `PASSANT`, `REDOUBLANT`) |

Méthode : `getEnseignementsSuivis() : List<Enseignement>`.

Associations :
- effectuée par un étudiant ;
- concerne une année ;
- place en un niveau ;
- rattache à une filière ;
- oriente éventuellement vers une spécialité et affecte éventuellement à une classe ;
- comprend des `InscriptionPedagogique` (composition, 1..*).

**Une seule inscription annuelle par étudiant et par année.** Elle définit la population de chaque délibération.

### InscriptionPedagogique

`motif : MotifInscriptionEC` (`NORMAL`, `DETTE`), `getNotesActives() : List<Note>`. Elle porte sur un `Enseignement`, reçoit des `Note` et peut rattraper une `Dette` (M6).

**Lien vers la dette (décision 0010)** : colonne `dette_id` nullable, **sans clé étrangère** tant que M6 n'existe pas. Une inscription de motif `DETTE` est acceptée sans contrôle du lien ; M6 ajoutera la contrainte et reliera les inscriptions déjà importées. Décision 0017 : la clé étrangère existe depuis V20 (M6) ; le rattachement à l'import et le contrôle du motif `DETTE` viendront avec M7. Décision 0024 : rattachés à l'import (anomalie `DETTE_INCONNUE` si l'étudiant a un historique sans cette dette) et, pour les reprises importées avant la clôture de l'année précédente, à la pré-délibération.

### Note

| Attribut | Type | Règle |
| --- | --- | --- |
| `valeur` | `BigDecimal` | Entre 0 et 20, deux décimales ; nulle si le statut n'est pas `PRESENT` **[Proposition]** |
| `statut` | `StatutNote` | `PRESENT`, `ABSENT`, `ABSENT_JUSTIFIE`, `FRAUDE`, `DISPENSE` |
| `dateSaisie` | `LocalDateTime` | |
| `origine` | `OrigineNote` | `IMPORT` ou `SAISIE` |
| `active` | `boolean` | Une seule note active par inscription et par évaluation |

Méthode : `remplacerPar(Note nouvelle)` désactive l'ancienne note et la relie à la nouvelle. **Une note n'est jamais modifiée ni supprimée.**

Associations : reçue par une `InscriptionPedagogique` ; produite par une `Evaluation` ; « remplacer » (réflexive, 0..1) ; alimentée par un `ImportFichier`.

### AcquisEC

`credits : int`, `origine : OrigineAcquis` (`DELIBERATION`, `IMPORT_HISTORIQUE`, `EQUIVALENCE`), `dateAcquisition : LocalDate`.

- Détenu par un étudiant, il porte sur un EC et date d'une année.
- Il est accordé par une délibération (M7, à la clôture) ou alimenté par un import.
- **Unique par étudiant et par EC** : un EC n'est crédité qu'une fois (T10).

### Énumérations

| Énumération | Valeurs |
| --- | --- |
| `TypeDonneesImport` | `ETUDIANTS_INSCRIPTIONS`, `MAQUETTE`, `INSCRIPTIONS_PEDAGOGIQUES`, `NOTES`, `NOTES_RATTRAPAGE`, `ACQUIS` |
| `StatutInscription` | `NOUVEAU`, `PASSANT`, `REDOUBLANT` |
| `MotifInscriptionEC` | `NORMAL`, `DETTE` |
| `StatutNote` | `PRESENT`, `ABSENT`, `ABSENT_JUSTIFIE`, `FRAUDE`, `DISPENSE` |
| `OrigineNote` | `IMPORT`, `SAISIE` |
| `OrigineAcquis` | `DELIBERATION`, `IMPORT_HISTORIQUE`, `EQUIVALENCE` |

## 7. Contrôles de cohérence (une anomalie par ligne fautive)

**Rattachement et inscription**
- L'étudiant, l'EC, l'UE, le niveau et la filière doivent exister dans l'école : codes connus.
- La filière de l'inscription annuelle couvre son niveau, et la spécialité appartient à cette filière.
- L'étudiant doit être inscrit à l'enseignement de la note.

**Valeurs**
- La note est comprise entre 0 et 20, sinon elle doit avoir un statut d'absence.
- Le type d'évaluation et la session sont reconnus. Une note RAT n'appartient qu'à une session de rattrapage, et réciproquement.
- Une UE ne peut pas avoir de crédits nuls (maquette).

**Fichier**
- Pas de doublon dans le fichier : même étudiant et même évaluation.

Contraintes d'intégrité de l'analyse (§4.2.2, §4.2.7) :

```
context InscriptionAnnuelle inv:
  self.filiere.niveau->includes(self.niveau)
  and (self.specialite->notEmpty() implies self.specialite.filiere = self.filiere)

context InscriptionAnnuelle inv memeEcole:
  self.anneeAcademique.ecole = self.etudiant.ecole and self.niveau.cycle.ecole = self.etudiant.ecole

context InscriptionPedagogique inv inscriptionCoherente:
  let ia = self.inscriptionAnnuelle, m = self.enseignement.maquetteUE in
  m.semestre.anneeAcademique = ia.anneeAcademique
  and (self.motif = MotifInscriptionEC::NORMAL implies
         m.niveau = ia.niveau and m.filiere->includes(ia.filiere)
         and (m.specialite->notEmpty() implies m.specialite->includes(ia.specialite)))
  and (self.motif = MotifInscriptionEC::DETTE implies
         self.dette->notEmpty() and self.dette.ec = self.enseignement.ec
         and self.dette.situationAcademique.inscriptionAnnuelle.etudiant = ia.etudiant)

context Note inv:
  self.evaluation.typeEvaluation.enseignement = self.inscriptionPedagogique.enseignement

context InscriptionAnnuelle inv: self.inscriptionPedagogique->isUnique(enseignement)
context InscriptionPedagogique inv: self.note->select(n | n.active)->isUnique(evaluation)
context Note inv:
  self.noteRemplacee->notEmpty() implies
    self.noteRemplacee.evaluation = self.evaluation
    and self.noteRemplacee.inscriptionPedagogique = self.inscriptionPedagogique
    and not self.noteRemplacee.active
```

## 8. Interfaces de service (cahier de conception, §6.1.8)

```java
// CU03 ; CU07 avec le type NOTES_RATTRAPAGE
public interface ImportService {
    ApercuImport analyser(MultipartFile fichier, TypeDonneesImport type, Long anneeId);
    RapportImport importer(Long importId, Map<String, String> colonnes, Set<Integer> lignesExclues);
}

// Saisie manuelle (décision 0009) [Proposition] pour la signature
public interface SaisieNoteService {
    NoteResume saisir(Long inscriptionPedagogiqueId, Long evaluationId, BigDecimal valeur, StatutNote statut);
}
```

- `ApercuImport` (`record`) : identifiant de l'import, colonnes détectées, correspondance proposée, premières lignes, anomalies déjà détectées, empreinte déjà connue ou non.
- `RapportImport` (`record`) : lignes lues, importées et exclues, liste des anomalies (ligne, colonne, code, message).
- Le fichier téléversé reste en attente entre `analyser` et `importer` : son contenu est stocké en base (`ImportFichier.contenu`), isolé par école. Une tâche planifiée (`@Scheduled`) supprime les imports en attente depuis plus de 24 heures ; après validation, le contenu est effacé et seules les métadonnées restent (décision 0009).
- Tout l'import d'un fichier est **atomique** : soit toutes les lignes retenues sont enregistrées, soit aucune.
- Lecture (décision 0010) : `org.dhatim:fastexcel-reader` pour `.xlsx` (déjà présent en portée `test`, passé en portée par défaut), Apache Commons CSV pour `.csv` (UTF-8, BOM toléré, séparateur `;` ou `,` détecté). Pas d'Apache POI.
- Les évaluations des notes sont obtenues par `ReferentielService.evaluation(...)` (M3), qui renvoie l'évaluation existante ou la crée (décision 0010).

**[Proposition]** Service de lecture utilisé par M6 et M7 :

```java
public interface InscriptionService {
    List<InscriptionAnnuelle> inscriptions(Long anneeId, Long niveauId);   // avec IP, notes actives (A1)
    List<AcquisEC> acquis(Collection<Long> etudiantIds);
    void enregistrerAcquis(List<AcquisEC> acquis);                       // appelé par M7 à la clôture
}
```

## 9. API REST [Proposition]

| Verbe | Route | Permission |
| --- | --- | --- |
| GET | `/api/v1/imports/modeles/{type}` | `DONNEES_IMPORTER` ou `RATTRAPAGE_SAISIR` |
| POST | `/api/v1/imports` (multipart : `fichier`, `type`, `anneeId`) → aperçu | `DONNEES_IMPORTER` (`RATTRAPAGE_SAISIR` pour `NOTES_RATTRAPAGE`) |
| POST | `/api/v1/imports/{id}/validation` (correspondance, lignes exclues) → rapport | Idem |
| GET | `/api/v1/imports/{id}/lignes?anomalies=&correspondance=colonne:en-tête` → lignes corrigées, paginées (décision 0049) | Idem |
| PATCH | `/api/v1/imports/{id}/lignes` (corrections, correspondance) → aperçu recontrôlé (décision 0049) | Idem |
| GET | `/api/v1/imports`, `/api/v1/imports/{id}` | Idem |
| POST | `/api/v1/notes` (inscription pédagogique, évaluation, valeur, statut) → note créée | `NOTE_SAISIR` (`RATTRAPAGE_SAISIR` pour une note RAT) (décision 0009) |
| GET | `/api/v1/etudiants`, `/api/v1/etudiants/{id}` | `DOSSIER_CONSULTER` |
| GET | `/api/v1/inscriptions-annuelles?anneeId=&niveauId=` | `DOSSIER_CONSULTER` |

Taille maximale d'un fichier : 10 Mo (`spring.servlet.multipart` dans `application.yml`).

## 10. Dépendances

| Vers | Pour |
| --- | --- |
| M3 Référentiel | Résoudre les codes (niveaux, filières, UE, EC, sessions) ; trouver ou créer les évaluations (`ReferentielService.evaluation`, décision 0010) ; créer la maquette importée |
| M7 Délibération | Savoir si la délibération du niveau est en séance ou clôturée (refus de CU07, des notes après clôture et de la saisie manuelle, décision 0009). Tant que M7 n'existe pas, aucune délibération n'est clôturée. |
| M9 Audit | Chaque import, et chaque note remplacée |

Appelé par : M6 (inscriptions, notes, acquis : lecture) et M7 (population de la délibération ; acquis créés à la clôture).

## 11. Journal d'audit

`IMPORT_ANALYSE`, `IMPORT_CORRIGE` (position des cellules corrigées, jamais leur valeur, décision 0049), `IMPORT_VALIDE` (type, fichier, empreinte, lignes et anomalies), `NOTE_SAISIE` (saisie manuelle d'une première note, décision 0009), `NOTE_REMPLACEE` (ancienne et nouvelle valeur, origine `IMPORT` ou `SAISIE`, BNF03), `IMPORT_REFUSE` **[Proposition]**.

## 12. Tests d'acceptation

- Import valide d'un fichier `.xlsx` puis d'un `.csv` équivalent : mêmes données enregistrées, provenance conservée.
- Anomalies :
  - étudiant inconnu ;
  - étudiant non inscrit à l'enseignement ;
  - EC inconnu ;
  - note hors de 0 à 20 sans statut ;
  - filière qui ne couvre pas le niveau ;
  - note RAT dans une session normale.
- Lignes exclues : non enregistrées ; les autres le sont.
- Second import d'une note différente sur la même évaluation : l'ancienne devient inactive et reste en base, reliée à la nouvelle. Jamais d'écrasement. Une note identique est ignorée (décision 0012).
- Second import du même fichier : signalé par l'empreinte.
- CU07 :
  - délibération en séance : import refusé ;
  - note RAT sur un EC validé en session normale : ligne signalée.
- Une seule inscription annuelle par étudiant et par année.
- Note d'une délibération clôturée : ligne rejetée (`DELIBERATION_CLOTUREE`) ; acceptée après réouverture (décision 0009).
- Import en attente depuis plus de 24 heures : supprimé par la purge ; son identifiant n'est plus validable. Après validation, `contenu` est vide (décision 0009).
- Saisie manuelle : sans `NOTE_SAISIR`, 403 ; correction d'une note existante : l'ancienne reste en base, inactive, reliée à la nouvelle d'origine `SAISIE` ; refus si la délibération est clôturée (décision 0009).
- Un `AcquisEC` déjà présent pour un étudiant et un EC n'est pas dupliqué (T10).
- Isolation : un import de SJI ne peut rattacher aucune ligne à un objet de SJM, même avec un code identique.

## 13. Questions ouvertes

Tranchées le 18/12/2026 (décision [0009](../../../../../../docs/decisions/0009-import-modeles-fichier-cloture-saisie.md)) :

1. ~~Exports anonymisés des tables de SJI pour fixer les colonnes des modèles.~~ Modèles provisoires, ajustés à la réception des exports (les exports restent à demander aux scolarités).
2. ~~Où et combien de temps conserver le fichier téléversé ?~~ En base (`BYTEA`), 24 heures.
3. ~~Note corrigée par import après une délibération clôturée ?~~ Refusée, sauf réouverture (CU14).
4. ~~Saisie manuelle de notes : quel cas d'utilisation ?~~ Toute correction, avec la permission `NOTE_SAISIR`.

Découverte pendant le socle (18/12/2026), à trancher :

5. ~~CU03 exige une année `OUVERTE`, mais son scénario alternatif accepte un « fichier d'une année antérieure » (acquis, crédits cumulés). Le socle exige pour l'instant une année ouverte pour tous les types : faut-il accepter le type `ACQUIS` sur une année clôturée ou archivée ?~~ Tranchée le 18/12/2026 (décision [0012](../../../../../../docs/decisions/0012-import-notes-et-acquis.md)) : l'import se fait sur l'année ouverte, chaque ligne porte l'année d'acquisition (colonne `annee`), qui peut être antérieure et clôturée.

Découvertes pendant le lot 2 (18/12/2026), à trancher (choix provisoires dans le README) :

6. Un étudiant déjà connu revient avec un autre nom ou prénom : faut-il corriger son nom (et comment le journaliser), ou signaler la ligne ? Provisoirement, la ligne est signalée `ETUDIANT_DIFFERENT` et l'étudiant n'est pas modifié.
7. Une inscription annuelle existe déjà pour l'étudiant et l'année : faut-il permettre à un import de la corriger (changement de filière, de classe), tant qu'aucune note n'y est rattachée ? Provisoirement, la ligne est signalée `INSCRIPTION_EXISTANTE`.
8. `GET /etudiants` ne vérifie que `DOSSIER_CONSULTER` : un utilisateur limité à un niveau voit tous les étudiants de l'école. Faut-il restreindre la recherche aux étudiants inscrits dans son périmètre ?

Découvertes pendant le lot 3, tranchées le 18/12/2026 (décision [0011](../../../../../../docs/decisions/0011-import-maquette-inscriptions-pedagogiques.md)) :

9. ~~Import de la maquette : une UE ou un EC inconnus sont-ils ajoutés au catalogue par l'import, ou faut-il les saisir d'abord dans M3 ? Et une UE déjà programmée peut-elle être modifiée par un import (tant qu'aucune note n'y est rattachée) ? ~~ UE et EC inconnus ajoutés au catalogue ; UE déjà programmée signalée `MAQUETTE_EXISTANTE`, jamais modifiée par un import.
10. ~~Le modèle provisoire de la maquette n'a pas de colonne pour une UE optionnelle ni pour le libellé d'une évaluation (deux CC d'un même EC, par exemple). ~~ Colonnes facultatives `libelle_evaluation` (le type par défaut) et `obligatoire` (`OUI` par défaut).
11. ~~Inscription `DETTE` : comment désigner l'enseignement quand l'EC est programmé dans plusieurs UE ou semestres de l'année, et faut-il exiger qu'il soit d'un niveau antérieur à celui de l'étudiant ? ~~ Niveau antérieur exigé (même cycle, numéro inférieur) ; plusieurs candidats : `ENSEIGNEMENT_AMBIGU`.

Découvertes pendant le lot 4, tranchées le 18/12/2026 (décision [0012](../../../../../../docs/decisions/0012-import-notes-et-acquis.md)) :

12. ~~Un EC peut prévoir plusieurs évaluations de même nature (deux CC, décision 0011). Comment une ligne de notes désigne-t-elle la bonne ?~~ Par la colonne `evaluation` (libellé du type d'évaluation de la maquette) ; sinon `TYPE_EVALUATION_AMBIGU`.
13. ~~Libellé et date de l'`Evaluation` : provisoirement, le libellé vient de la colonne `evaluation` (par défaut celui du type d'évaluation) et la date est celle de la première ligne qui crée l'évaluation ; une date différente sur une ligne suivante est ignorée. Faut-il la signaler ?~~ Une date différente pour la même évaluation dans le fichier est signalée `DATE_EVALUATION_INCOHERENTE`.
14. ~~Une note réimportée identique à la note active (même valeur, même statut) la remplace-t-elle (trace d'un nouvel import, journal `NOTE_REMPLACEE`), ou est-elle ignorée ?~~ Ignorée : pas de nouvelle note ni de journal ; la ligne compte comme importée.
15. ~~Statuts `FRAUDE` et `DISPENSE` : la note est-elle toujours sans valeur (comme pour une absence), ou une fraude peut-elle porter un 0 ?~~ Jamais de valeur hors `PRESENT`.

Découvertes pendant le lot 5a, tranchées le 18/12/2026 (décision [0013](../../../../../../docs/decisions/0013-acquis-et-regles-de-calcul.md)) :

16. ~~Un acquis s'importe-t-il pour un étudiant sans inscription annuelle sur l'année de l'import ?~~ Non : inscription exigée.
17. ~~Année d'acquisition : provisoirement, toute année de l'école jusqu'à celle de l'import comprise (une équivalence peut être accordée l'année en cours) ; une année postérieure est signalée `ANNEE_POSTERIEURE`.~~ Égale admise pour une `EQUIVALENCE` seulement ; un acquis historique porte sur une année antérieure (`ANNEE_NON_ANTERIEURE`).
18. ~~Crédits d'un acquis : provisoirement, ceux de l'EC dans la maquette de l'année d'acquisition quand Delibera l'a (`CREDITS_INCOHERENTS` sinon) ; sans maquette, ceux du fichier. Faut-il exiger une maquette, ou laisser des crédits différents pour une équivalence ?~~ Crédits du fichier acceptés sans maquette.
19. ~~Date d'acquisition absente : provisoirement, la fin de l'année d'acquisition.~~ Fin de l'année d'acquisition.

Découverte pendant le lot 5b (18/12/2026), à trancher (choix provisoire dans le README) :

20. La saisie manuelle porte sur une évaluation déjà créée par l'import des notes. Faut-il permettre de saisir une note sur une évaluation qui n'existe pas encore (type d'évaluation, session et libellé), comme le fait l'import ?

Découverte pendant le client web de l'import (21/12/2026), reportée :

21. ~~CU07 veut qu'une note RAT sur un EC déjà validé en session normale soit signalée, pour que le gestionnaire la confirme ou l'exclue. L'API n'a ni code d'anomalie ni avertissement pour ce cas (et une anomalie bloque sa ligne, sans confirmation possible).~~ Décidé le 22/12/2026 (décision 0032) : l'import enregistre la note ; l'écran « Résultats de rattrapage » de la délibération la signale, et le gestionnaire la confirme ou l'exclut avant la séance.
