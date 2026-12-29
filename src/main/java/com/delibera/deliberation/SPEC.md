# M7 – Délibération et jury : spécifications

> **Sources** : cahier d'analyse v2.3 (§3.4 CU04 à CU08, CU14, CU17 ; §3.5 ; §4.2.4 ; §4.2.5 ; §4.2.7 ; §5.4, §5.6 à §5.8, §5.10, §5.11), cahier de conception (version en ligne de fin novembre 2026 : §4.2.2, §6.1.5, §6.1.6, §6.1.8, cycle de vie, algorithme A1), cahier des charges technique (BF09 à BF13, BF18, BF22, BNF03, BNF04, BNF06), Project Scope (T08, T09).
> **Maquettes Figma** : [Écrans – Suivi de la délibération](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=26-2) · [Écrans – Dossiers étudiants](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=116-9665) · [Écrans – Préparation et clôture de la délibération](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=131-17412) · [Écrans – Composition des jurys (CU17)](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=163-29647) · [Réclamations (section « Procès-verbaux, réclamations et règles de passage »)](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=138-24000) · [Écrans – Délibérations précédentes](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=200-33948) · [Écrans – Sélecteur de délibération](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=215-40903).
> **Prototype Figma** : [suivi → dossier → décision → clôture → PV](https://www.figma.com/proto/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=26-3&starting-point-node-id=26%3A3).
> Ce fichier est la référence pour développer le module. Les éléments marqués **[Proposition]** ne figurent pas dans les cahiers : faites-les valider par l'équipe avant de les implémenter.

## 1. Rôle

**Seul orchestrateur d'une délibération.** Le module gère :
- la création et le cycle de vie de la délibération ;
- la composition du jury ;
- la pré-délibération : il charge les données, appelle M6 et enregistre les situations ;
- les cas critiques, les décisions et les relèvements du jury ;
- la validation, la clôture et l'enregistrement des acquis ;
- la publication ;
- les réclamations et la réouverture.

**La plateforme propose, le jury décide.**

Paquetage : `com.delibera.deliberation`.

## 2. Exigences couvertes

| Code | Exigence |
| --- | --- |
| BF09, BF10 | Pré-délibérer et repérer les cas critiques (calcul délégué à M6). |
| BF12 | Confirmer, modifier ou rejeter une proposition, individuellement ou en lot ; relever une note d'EC **sans écraser la note d'origine**, avec un motif obligatoire et un recalcul immédiat ; validation finale par le président. |
| BF13 | Valider la délibération, puis générer le PV en séance (M8). |
| BF18 | Réclamations dans un délai paramétré après publication ; toute correction après signature passe par une réouverture tracée. |
| BF22 | Désigner pour chaque délibération un président et des membres ; leurs droits ne valent que pour elle. |
| BNF03 | Journaliser décisions, relèvements, réouvertures. |
| BNF04 | Délibération clôturée non modifiable, sauf réouverture tracée ; nouvelle version de situation à chaque recalcul. |
| BNF06 | Pré-délibération de 500 étudiants en moins de 30 s ; recalcul et PV en moins de 5 s. |

## 3. Acteurs et permissions

| Cas | Acteur | Permission |
| --- | --- | --- |
| CU04 Créer la délibération et lancer la pré-délibération | Gestionnaire académique | `PREDELIB_LANCER` (périmètre : le niveau) |
| CU17 Constituer le jury | Administrateur d'école | `JURY_CONSTITUER` |
| CU05 Examiner les cas critiques | Membre ou président **de ce jury**, gestionnaire, auditeur | `DOSSIER_CONSULTER` |
| CU06 Statuer sur un dossier, relever une note | Membre ou président **de ce jury** | `DOSSIER_STATUER` |
| CU08 Valider et clôturer | Président **de ce jury** | `DELIB_VALIDER` |
| CU14 Enregistrer et instruire une réclamation | Gestionnaire académique | `RECLAMATION_TRAITER` |
| CU14 Autoriser la réouverture | Président **de ce jury** | `REOUVERTURE_AUTORISER` |

Les droits de jury viennent de `MembreJury` et ne valent que pour la délibération concernée (algorithme A8, M1). Les méthodes du jury vérifient la permission dans le service, par rôle ou par qualité de jury (décision 0019).

Ouverture de la séance : président du jury (`DELIB_VALIDER`) ou gestionnaire (`PREDELIB_LANCER`). Publication : gestionnaire (`PV_GENERER`). Décision 0019.

## 4. Cycle de vie d'une délibération

```mermaid
stateDiagram-v2
  [*] --> EN_PREPARATION : creer (annee, niveau)
  EN_PREPARATION --> PRE_DELIBEREE : lancerPreDeliberation
  PRE_DELIBEREE --> PRE_DELIBEREE : nouvel import, nouveau calcul
  PRE_DELIBEREE --> EN_SEANCE : ouvrirSeance [jury constitue]
  EN_SEANCE --> EN_SEANCE : decisions, relevements
  EN_SEANCE --> CLOTUREE : valider [aucun dossier en attente]
  CLOTUREE --> ROUVERTE : rouvrir [reclamation fondee, accord du president]
  ROUVERTE --> CLOTUREE : valider [aucun dossier en attente]
  CLOTUREE --> [*] : archivage de l'annee
```

- Une délibération ne se modifie que dans les états `EN_PREPARATION`, `PRE_DELIBEREE`, `EN_SEANCE` et `ROUVERTE` (`estModifiable()`).
- Chaque transition vérifie sa condition et est journalisée.
- La publication a lieu dans l'état `CLOTUREE` et ouvre le délai de réclamation.
- La délibération suit la session normale **et** le rattrapage : les notes RAT sont importées avant l'ouverture de la séance (M5, CU07). Ensuite, seule une réouverture permet de corriger une note.

## 5. Cas d'utilisation

### CU04 – Lancer la pré-délibération

- **Préconditions** :
  - les notes de la session normale et du rattrapage sont importées ;
  - un jeu de paramètres est actif pour le niveau ;
  - chaque étudiant est couvert par au moins une règle active.
- **Scénario principal** :
  1. Le gestionnaire crée la délibération (année, niveau). Le système affiche les paramètres et les règles actifs (versions, seuils limites) et le nombre d'inscrits.
  2. Il lance le calcul (algorithme A1). Le système retient les inscriptions annuelles de l'année et du niveau, calcule chaque situation (M6), enregistre la version 1 avec sa proposition, et affiche les propositions avec leur explication. Il permet de filtrer par état.
- **Scénarios alternatifs** :
  - Aucun paramètre actif : calcul bloqué pour le niveau.
  - Aucune règle ne couvre un étudiant : dossier bloqué, gestionnaire informé.
  - Notes manquantes : dossier « incomplet ».
  - Notes RAT arrivées après le lancement : nouveau lancement, qui crée une nouvelle version des situations.
- **Postcondition** :
  - chaque étudiant a une situation et une proposition ;
  - les versions actives des paramètres et des règles (seuils limites compris) sont **retenues** sur la délibération ; elles ne sont **figées** qu'à l'ouverture de la séance, refusée si elles ont changé depuis le dernier lancement (décision 0041) ;
  - chaque situation garde la règle qui lui a été appliquée.

### CU17 – Constituer le jury

- **Préconditions** : la délibération existe et n'est pas clôturée.
- **Scénario** : l'administrateur choisit **exactement un président** et **au moins un membre** parmi les comptes actifs de l'école. Le système enregistre la composition, la journalise et avertit les personnes désignées par courriel (M10).
- **Refus** : aucun président, ou plusieurs ; délibération clôturée (la composition ne change plus, sauf réouverture).
- **Implémentation** (lot 2, décision 0020) : la composition est remplacée en entier (`PUT .../jury`) ; une personne déjà désignée garde sa date. Seules les personnes nouvellement désignées, ou dont la qualité change, reçoivent le courriel `DESIGNATION_JURY`. Refus : `JURY_INVALIDE` (422).
- La composition figure sur le PV.

### CU05 – Examiner les cas critiques

- **Préconditions** : la pré-délibération est terminée ; l'utilisateur est désigné dans ce jury.
- **Scénario** :
  1. Le système liste les étudiants `A_DELIBERER`, situés entre le seuil limite de leur règle et le seuil. Pour chacun : règle appliquée, seuil, seuil limite, écart.
  2. Il affiche les options de relèvement classées (EC, note actuelle, note cible, points ajoutés, crédits obtenus) et les UE prioritaires.
  3. Le membre filtre par filière ou par écart.
- Aucune option : le dossier est signalé et reste à trancher.
- Le seuil limite ne se modifie pas en séance : il fait partie de la règle figée.
- Aucune donnée n'est modifiée.

### CU06 – Statuer sur un dossier

- **Préconditions** : la délibération est en cours (non clôturée).
- **Avec un relèvement** :
  1. Le membre choisit une option (par exemple Algorithmique 2 de 8,5 à 10), saisit le motif et valide.
  2. Le système crée la `DecisionJury` et le `RelevementNote`, puis recalcule la situation dans une **nouvelle version** (45 crédits, proposition `ADMIS`). L'ancienne version reste consultable.
  3. Il journalise l'opération.
- **Sans relèvement** : le jury décide `ADMIS`, `AJOURNE` ou `SOUS_CONDITION`. Pour `SOUS_CONDITION`, il choisit les UE exigées parmi les UE non validées ; la plateforme propose les UE prioritaires.
- **Refus** :
  - motif absent (`MOTIF_OBLIGATOIRE`) ;
  - UE exigées sans `SOUS_CONDITION`, ou l'inverse ;
  - délibération clôturée.
- Deux décisions simultanées sur le même dossier : erreur **409** (verrou), et le client recharge le dossier.
- La décision peut aussi porter sur un lot de propositions (BF12) : confirmation des propositions sélectionnées, jamais `A_DELIBERER` (décision 0019).
- **Implémentation** (lot 3, décision 0021) : le jury peut changer toute proposition, motif obligatoire ; un relèvement (EC non validé, hausse, au plus 20) recalcule la situation dans une nouvelle version sans créer de décision ; le client renvoie le `verrou` de la situation (409 si elle a changé) ; seul un membre du jury statue, en séance ou après réouverture.

### CU08 – Valider la délibération

- **Préconditions** : tous les dossiers `A_DELIBERER` ont reçu une décision. Sinon, le système les liste et refuse la clôture.
- **Scénario** :
  1. Le président demande la validation ; le système affiche la synthèse.
  2. Le président confirme. Le système gèle la délibération (`CLOTUREE`), enregistre les **acquis** (`AcquisEC`, origine `DELIBERATION`, un seul par étudiant et par EC) et génère le PV et les listes (M8) pour signature sur place.
  3. La date de signature et le signataire sont ensuite enregistrés.
- Une erreur découverte après la clôture ne se corrige que par une réouverture (CU14).
- **Implémentation** (lot 4, décision 0022) : un inscrit sans situation bloque aussi la validation (`DOSSIERS_EN_ATTENTE`) ; synthèse (`GET .../synthese`) ; M7 clôture sans PV et expose les données du PV (`GET .../pv/donnees`, décision 0019) ; acquis des EC validés, quelle que soit la décision.

### CU14 – Traiter une réclamation

- **Préconditions** : la délibération est clôturée **et publiée**.
- **Scénario** :
  1. Le gestionnaire enregistre la réclamation (étudiant, EC ou décision contestée, objet, motif). Le système vérifie le délai : date de dépôt ≤ date de publication + `delaiReclamationJours`.
  2. Si l'erreur est confirmée, le gestionnaire demande la réouverture (`REOUVERTURE_DEMANDEE`) et le **président l'autorise** (`REOUVERTURE`). Les deux sont journalisées (motif, date, auteur), et la délibération passe à `ROUVERTE`.
  3. La correction est saisie (nouvelle note importée, ou relèvement). Le système recalcule une nouvelle version de la situation, sur laquelle le jury statue de nouveau.
  4. Le système génère un nouveau PV et de nouvelles listes, puis clôt la réclamation.
- **Hors délai** : réclamation enregistrée puis close avec le statut `HORS_DELAI`. **Non fondée** : close avec le statut `REJETEE`.
- **Implémentation** (lot 5, décision 0023) : réouverture toujours liée à une réclamation ; correction par relèvement ou par recalcul après import d'une note corrigée (`POST /situations/{id}/recalcul`) ; la nouvelle clôture réaligne les acquis de la délibération (ajout et retrait) ; M8 générera le nouveau PV à partir des données du PV, la réclamation se clôt sans l'attendre.

## 6. Modèle de données

Toutes les entités héritent de `EntiteEcole`.

### Deliberation

| Attribut | Type | Règle |
| --- | --- | --- |
| `statut` | `StatutDeliberation` | Cycle de vie (section 4) |
| `dateSeance` | `LocalDateTime` | |
| `dateCloture` | `LocalDateTime` | |
| `datePublication` | `LocalDate` | Point de départ du délai de réclamation |

Méthodes :
- `ouvrirSeance()`, `cloturer()`, `publier(LocalDate date)`, `rouvrir(String motif)` ;
- `estModifiable() : boolean`.

Associations :
- se tient en une `AnneeAcademique` et concerne un `Niveau` ;
- **fige** un `ParametreDeliberation` (1) et des `ReglePassage` (1..*), dans leur version ;
- examine des `SituationAcademique` (composition) ;
- réunit des `MembreJury` (composition, 1..*) ;
- consigne des `ProcesVerbal` ;
- est contestée par des `Reclamation` ;
- accorde des `AcquisEC`.

`Deliberation` **ne porte pas de seuil limite** : chaque situation lit celui de la règle qui lui est appliquée. Verrouillage optimiste (`verrou`).

### MembreJury

`qualite : QualiteJury` (`PRESIDENT`, `MEMBRE`), `dateDesignation : LocalDate`, `estPresident() : boolean`. Il désigne un `Utilisateur` (M1). Il prend des `DecisionJury` et peut signer des `ProcesVerbal`.

### DecisionJury

| Attribut | Type | Règle |
| --- | --- | --- |
| `etat` | `EtatDecision` | |
| `motif` | `String` | Obligatoire |
| `dateDecision` | `LocalDateTime` | |

Méthode : `estDifferenteDe(PropositionDecision p) : boolean`.

Associations : statue sur une `PropositionDecision` (0..1 par proposition) ; prise par un `MembreJury` ; ordonne des `RelevementNote` ; **exige** des `MaquetteUE` (0..*), seulement pour `SOUS_CONDITION`.

Verrouillage optimiste (`verrou`).

### RelevementNote

`ancienneValeur : BigDecimal`, `nouvelleValeur : BigDecimal`, `motif : String`, `dateRelevement : LocalDateTime`. Il modifie un `ResultatEC` (M6), **jamais une `Note`**.

### Reclamation

| Attribut | Type |
| --- | --- |
| `numero` | `String` (unique dans l'école) |
| `objet`, `motif` | `String` |
| `dateDepot` | `LocalDate` |
| `statut` | `StatutReclamation` |
| `issue` | `String` |

Méthodes :
- `estDansLeDelai(LocalDate publication, int delaiJours) : boolean`
- `instruire()`
- `cloturer(StatutReclamation statut, String issue)`

Associations : conteste une `Deliberation` ; déposée par un `Etudiant` ; porte sur un `ResultatEC` (0..1) ; enregistrée par un `Utilisateur`.

### Énumérations

| Énumération | Valeurs |
| --- | --- |
| `StatutDeliberation` | `EN_PREPARATION`, `PRE_DELIBEREE`, `EN_SEANCE`, `CLOTUREE`, `ROUVERTE` |
| `QualiteJury` | `PRESIDENT`, `MEMBRE` |
| `StatutReclamation` | `RECUE`, `EN_INSTRUCTION`, `ACCEPTEE`, `REJETEE`, `HORS_DELAI` |
| `EtatDecision` | Défini dans M6 (six états) |

## 7. Contraintes d'intégrité

```
context DecisionJury inv ueExigees:
  (self.etat = EtatDecision::SOUS_CONDITION) = self.maquetteUE->notEmpty()
  and self.maquetteUE->forAll(m |
    self.propositionDecision.situationAcademique.resultatUE
      ->exists(r | r.maquetteUE = m and not r.valide))

context SituationAcademique inv regleAppliquee:          -- voir M6
  self.deliberation.reglePassage->includes(self.reglePassage) ...
```

Autres règles :
- **Jury** : exactement un président, au moins un membre, tous comptes actifs de l'école.
- **Une délibération par année et par niveau** dans l'école : toutes les filières du niveau y sont, filtrables (décision 0019).
- **Une seule situation en vigueur** par inscription et par délibération. Les versions précédentes restent consultables.
- Une décision porte sur la proposition d'une **version** de situation. Après une réouverture, l'ancienne décision reste attachée à l'ancienne version.
- **SOUS CONDITION** : l'étudiant reprend l'année suivante les UE exigées ; leurs EC non validés deviennent des dettes.

## 8. Algorithme A1 – Pré-délibération d'un niveau

```text
FONCTION lancerPreDeliberation(d : Deliberation)
  EXIGER d.statut DANS {EN_PREPARATION, PRE_DELIBEREE}
  inscriptions <- inscriptions annuelles de d.annee pour d.niveau
  CHARGER EN MEMOIRE, par requetes groupees : maquettes, enseignements, notes actives
          (session normale et rattrapage), acquis anterieurs et dettes ouvertes   // evite une requete par etudiant
  // a chaque lancement avant la seance (decision 0041)
  d.parametres <- parametresApplicables(d.annee, d.niveau)                        // A2, version retenue
  d.regles <- regles actives partant de d.niveau, toutes portees         // versions retenues, figees a la seance
  POUR CHAQUE ia DANS inscriptions FAIRE                                 // par lots de 50, en parallele
    r <- regleApplicable(ia, d)                                          // A2
    SI r = NUL ALORS signaler(ia, "aucune regle ne couvre l'etudiant") ; CONTINUER
    s <- calculerSituation(ia, d, avecRattrapage = VRAI)                 // A3 et A4
    s.regleAppliquee <- r
    s.proposition <- proposer(s, r, d)                                   // A5
    SI s.proposition.etat = A_DELIBERER ALORS
      c <- condition de credits derogeable qui a echoue
      s.proposition.options <- optionsRelevement(s, c)                   // A6
      s.proposition.uesPrioritaires <- uesPrioritaires(s, c)             // A7
    FIN SI
    enregistrer s comme version en vigueur ; la version precedente reste consultable
  FIN POUR
  d.statut <- PRE_DELIBEREE
  journaliser("PRE_DELIBERATION", d)
FIN
```

Toutes les données étant chargées en mémoire, chaque situation se calcule sans accès à la base, et l'enregistrement se fait par lots (Hibernate `batch_size` 50, identifiants par séquence). En cas de calcul parallèle, chaque fil reçoit l'école par `ContexteEcole.executerPour`.

Implémentation (lot 1, décision 0019) : les lots de 50 sont calculés l'un après l'autre (`SituationService.enregistrerTout`, décision 0018), dans une seule transaction. Les dettes antérieures viennent de la plus récente délibération clôturée d'une année antérieure (lot 4, décision 0022). Le rapport de lancement donne le nombre de situations par état, les dossiers incomplets et les étudiants sans règle.

## 9. Interfaces de service (cahier de conception, §6.1.8)

```java
public interface DeliberationService {
    Deliberation creer(Long anneeId, Long niveauId);
    void constituerJury(Long deliberationId, Long presidentId, List<Long> membreIds);
    void lancerPreDeliberation(Long deliberationId);
    DecisionJury statuer(Long propositionId, EtatDecision etat, String motif, List<Long> uesExigees);
    SituationAcademique relever(Long resultatEcId, BigDecimal nouvelleNote, String motif);
    ProcesVerbal valider(Long deliberationId);
    void publier(Long deliberationId);
    void rouvrir(Long deliberationId, Long reclamationId, String motif);
}
public interface ReclamationService {
    Reclamation enregistrer(Long deliberationId, Long etudiantId, Long resultatEcId, String objet, String motif);
    void cloturer(Long reclamationId, StatutReclamation statut, String issue);
    void demanderReouverture(Long reclamationId, String motif);   // [Proposition] réclamation EN_INSTRUCTION ; demande visible du président
}
```

**[Proposition]** À ajouter :
- `ouvrirSeance(Long deliberationId)` : transition `PRE_DELIBEREE` → `EN_SEANCE` ;
- méthodes de lecture pour CU05 : situations filtrées, cas critiques, dossier d'un étudiant avec ses versions.

## 10. API REST [Proposition]

| Verbe | Route | Permission |
| --- | --- | --- |
| GET, POST | `/api/v1/deliberations?statut=&anneeId=&anneeStatut=&cycleId=&niveauId=&presidentId=` | Lecture : `DOSSIER_CONSULTER` ou `JURY_CONSTITUER` (décision 0030) ; création : `PREDELIB_LANCER` |
| GET | `/api/v1/deliberations/{id}` (jury avec `compteActif` ; conditions des règles figées, `delaiReclamationJours`, `finDelaiReclamation`, `reouverture` : décision 0033) | `DOSSIER_CONSULTER` ou `JURY_CONSTITUER` (décision 0030) |
| GET | `/api/v1/deliberations/{id}/comptes-designables` (comptes actifs de l'école) | `JURY_CONSTITUER` (décision 0030) |
| PUT | `/api/v1/deliberations/{id}/jury` | `JURY_CONSTITUER` |
| POST | `/api/v1/deliberations/{id}/pre-deliberation` | `PREDELIB_LANCER` |
| POST | `/api/v1/deliberations/{id}/seance` | Président du jury (`DELIB_VALIDER`) ou `PREDELIB_LANCER` (décision 0019) |
| GET | `/api/v1/deliberations/{id}/situations?etat=&filiere=&ecart=` | `DOSSIER_CONSULTER` |
| GET | `/api/v1/deliberations/{id}/cas-critiques` | `DOSSIER_CONSULTER` |
| GET | `/api/v1/situations/{id}` (dossier, versions, options, UE prioritaires) | `DOSSIER_CONSULTER` |
| GET | `/api/v1/situations/{id}/versions/{numero}` | `DOSSIER_CONSULTER` |
| POST | `/api/v1/propositions/{id}/decision` (avec le `verrou`) | `DOSSIER_STATUER` |
| POST | `/api/v1/deliberations/{id}/decisions` (propositions, motif commun) | `DOSSIER_STATUER` (décision 0019) |
| POST | `/api/v1/resultats-ec/{id}/relevement` (avec le `verrou` de la situation) | `DOSSIER_STATUER` |
| GET | `/api/v1/deliberations/{id}/synthese` | `DOSSIER_CONSULTER` (décision 0022) |
| GET | `/api/v1/deliberations/{id}/controles` (« Prêt à clôturer ? », décision 0046) | `DOSSIER_CONSULTER` ou `PV_GENERER` |
| GET, POST | `/api/v1/deliberations/{id}/simulation` (seuils simulés, décision 0047) | `DOSSIER_CONSULTER` (jury par ses droits), en séance |
| POST | `/api/v1/deliberations/{id}/validation` | `DELIB_VALIDER` |
| POST | `/api/v1/deliberations/{id}/publication` | `PV_GENERER` (décision 0019) |
| GET | `/api/v1/deliberations/{id}/pv/donnees` | `PV_GENERER` (décisions 0019, 0022) |
| GET, POST | `/api/v1/deliberations/{id}/reclamations` | `RECLAMATION_TRAITER` |
| POST | `/api/v1/reclamations/{id}/cloture` | `RECLAMATION_TRAITER` |
| POST | `/api/v1/reclamations/{id}/demande-reouverture` (motif) | `RECLAMATION_TRAITER` |
| POST | `/api/v1/deliberations/{id}/reouverture` (réclamation, motif) | `REOUVERTURE_AUTORISER` |
| POST | `/api/v1/situations/{id}/recalcul` (motif, `verrou`) | Membre du jury ou `PREDELIB_LANCER` (décision 0023) |
| GET | `/api/v1/deliberations/{id}/rattrapage` (notes attendues et saisies) | `RATTRAPAGE_SAISIR` ou `DOSSIER_CONSULTER`, jury compris (décision 0032) |
| POST | `/api/v1/deliberations/{id}/rattrapage/notes` (plusieurs notes, toutes ou aucune) | `RATTRAPAGE_SAISIR`, avant la séance (décision 0032) |
| POST | `/api/v1/deliberations/{id}/rattrapage/notes/{noteId}/confirmation`, `.../exclusion` | `RATTRAPAGE_SAISIR`, avant la séance (décision 0032) |

**Délibérations précédentes [Proposition]** (Figma, section « Écrans – Délibérations précédentes ») :
- La liste lit `GET /api/v1/deliberations?statut=CLOTUREE` sur toutes les années. Chaque ligne donne aussi la date de clôture, le président, le nombre de délibérés et d'admis, et la version du PV en vigueur. Le client groupe par année et indique si l'année est ouverte, clôturée ou archivée (M3).
- Une délibération couvre la session normale et le rattrapage : il n'y a pas de filtre par session.
- Un utilisateur qui n'a que des droits de jury ne voit que les délibérations de ses jurys (A8).
- `GET /api/v1/deliberations/{id}` ajoute, pour une délibération clôturée, le nombre de dossiers par décision du jury et la date de la dernière réouverture.
- `versions` de `GET /api/v1/situations/{id}` : numéro, date, cause (pré-délibération, notes de rattrapage, relèvement, réouverture), crédits annuels et proposition. `GET .../versions/{numero}` renvoie le détail d'une version antérieure. Toutes sont en lecture seule.

**Sélecteur de délibération [Proposition]** (Figma, section « Sélecteur de délibération ») :
- Le sélecteur de la barre latérale lit `GET /api/v1/deliberations?anneeStatut=OUVERTE,CLOTUREE` : les délibérations des années ouvertes et clôturées. Celles des années archivées restent dans « Délibérations précédentes ».
- Chaque ligne donne l'année (identifiant, libellé, statut), le niveau et son cycle, le statut de la délibération, la date de clôture et la qualité de l'utilisateur dans le jury (`PRESIDENT`, `MEMBRE`, ou rien). Tri : année la plus récente d'abord, puis ordre des niveaux.
- Même filtrage que la liste : délibérations du périmètre de l'utilisateur et de ses jurys (A8).
- Une délibération couvre la session normale et le rattrapage : pas de regroupement par session.

Codes d'erreur à prévoir :

| Code | Statut HTTP |
| --- | --- |
| `DELIBERATION_NON_MODIFIABLE` | 422 |
| `DOSSIERS_EN_ATTENTE` | 422, avec la liste des dossiers |
| `NOTES_SIGNALEES` | 422 : notes de rattrapage signalées non traitées, à l'ouverture de la séance (décision 0046) |
| `JURY_INACTIF` | 422 : membre du jury au compte désactivé ou détaché, à la validation (décision 0046) |
| `PV_NON_SIGNE` | 422 : dernière version du PV non signée ou périmée, à la publication (décision 0046) |
| `CONDITION_INCONNUE` | 422 : condition simulée hors des règles figées (décision 0047) |
| `MOTIF_OBLIGATOIRE` | 422 |
| `UE_EXIGEES_INCOHERENTES` | 422 |
| `JURY_INVALIDE` | 422 |
| `AUCUN_PARAMETRE_ACTIF` | 422 |
| `RECLAMATION_HORS_DELAI` | 422 |
| `MODIFICATION_CONCURRENTE` | 409 |
| `RATTRAPAGE_CLOS`, `NOTE_NON_SIGNALEE` | 422 (décision 0032) |

## 11. Dépendances

| Vers | Pour |
| --- | --- |
| M6 Calcul | Situations, propositions, options, UE prioritaires (`CalculService`, `MoteurReglesService`, `CasCritiquesService`) ; persistance des résultats |
| M4 Règles | `ResolutionService` (A2) ; règles et paramètres à figer |
| M5 Import | Inscriptions et notes (chargement groupé) ; création des `AcquisEC` à la clôture |
| M3 Référentiel | Année, niveau, maquettes |
| M1 Sécurité | Comptes actifs de l'école, pour composer le jury |
| M8 Documents | Génération du PV et des listes à la validation (`DocumentService`) |
| M10 Notifications | Avis de désignation dans un jury |
| M9 Audit | Toutes les transitions, décisions, relèvements et réouvertures |

Appelé par : M1 (appartenance au jury, A8), M5 (statut de la délibération, CU07), M8 (données du PV).

## 12. Journal d'audit

`DELIBERATION_CREEE`, `JURY_CONSTITUE`, `PRE_DELIBERATION`, `SEANCE_OUVERTE`, `DECISION_JURY` (ancienne proposition et nouvelle décision, T08), `RELEVEMENT_NOTE` (ancienne et nouvelle valeur, motif), `DELIBERATION_CLOTUREE`, `ACQUIS_ENREGISTRES`, `RESULTATS_PUBLIES`, `RECLAMATION_ENREGISTREE`, `REOUVERTURE_DEMANDEE` (réclamation, motif, gestionnaire), `REOUVERTURE` (motif, président), `RECLAMATION_CLOTUREE`.

Chaque entrée de ce module renseigne `deliberationId`, `resume` (matricule et nom de l'étudiant, objet) et, s'il y en a un, `motif` (M9) **[Proposition]**.

Les noms `PRE_DELIBERATION` et `REFUS_ACCES` viennent du cahier ; les autres sont une **[Proposition]**.

## 13. Tests d'acceptation

**Cycle de vie et jury**
- Transitions permises et refusées : par exemple, une décision sur une délibération `CLOTUREE` est refusée.
- Jury sans président, ou avec deux présidents : refus.
- Un membre du jury d'une autre délibération reçoit 403.

**Pré-délibération (CU04)**
- 500 étudiants en moins de 30 s (test de performance).
- Versions des paramètres et des règles figées.
- Étudiant sans règle : signalé.
- Second lancement : nouvelle version des situations.

**Décisions (CU06)**
- Relèvement de l'exemple de Paul (8,5 → 10, motif) : version 2 en vigueur, 45 crédits, proposition `ADMIS` ; la version 1 reste consultable ; la note d'origine est intacte.
- Motif absent : refus.
- `SOUS_CONDITION` sans UE exigée, ou avec une UE validée : refus.
- Deux décisions simultanées : la seconde reçoit 409.

**Validation et réclamations (CU08, CU14)**
- Validation avec des dossiers `A_DELIBERER` sans décision : refus, avec la liste des dossiers.
- Validation correcte : `CLOTUREE`, acquis créés une seule fois par EC, PV généré.
- Réclamation hors délai : `HORS_DELAI`.
- Réouverture : `ROUVERTE`, nouvelle version, nouveau PV ; l'ancien PV est conservé.

**Project Scope**
- **T08** : une modification manuelle du jury enregistre la décision et laisse une trace d'audit avec l'utilisateur, la date, l'ancienne proposition et la nouvelle décision.
- **T09** : une règle modifiée après une délibération : la délibération garde la version historique.

## 14. Questions ouvertes

Les questions 1 à 5 sont tranchées par la décision 0019 :

1. ~~Qui ouvre la séance ?~~ Le président du jury (`DELIB_VALIDER`) ou le gestionnaire (`PREDELIB_LANCER`).
2. ~~Qui publie les résultats ?~~ Le gestionnaire, avec `PV_GENERER`.
3. ~~Décision en lot (BF12) ?~~ Le jury confirme d'un coup les propositions sélectionnées, avec un motif commun, jamais un dossier `A_DELIBERER`. Les propositions hors `A_DELIBERER` valent décision à la clôture.
4. ~~Dépendances M7 ↔ M8 ?~~ M7 clôture sans PV et prépare un `record` des données du PV, que M8 utilisera. Le jury est contrôlé par M1 (A8, `permissionsJury`) à partir des membres de M7.
5. ~~Plusieurs délibérations par niveau ?~~ Non : une par année et par niveau ; filtre par filière.

Nouvelle question (lot 2) :

6. ~~Retirer du jury une personne qui a déjà statué ?~~ Refusé (`JURY_INVALIDE`), décision 0021.
7. ~~Un inscrit sans situation bloque-t-il la validation ?~~ Oui (`DOSSIERS_EN_ATTENTE`), décision 0022.
8. ~~Acquis après une nouvelle clôture ?~~ Réalignés sur les situations en vigueur (ajout et retrait), décision 0023.
9. ~~Note corrigée pendant la réouverture ?~~ Recalcul du dossier (`POST /situations/{id}/recalcul`), décision 0023.
10. ~~Réouverture sans réclamation ?~~ Non, toujours liée à une réclamation, décision 0023.
11. ~~Qui enregistre une réclamation ?~~ Le gestionnaire seul, décision 0023.


- Décision 0048 : un étudiant dépose sa réclamation sur le portail (`ReclamationService.deposerParEtudiant`), pendant le délai seulement (`RECLAMATION_HORS_DELAI`), sans auteur parmi le personnel (`deposeeParEtudiant`).
