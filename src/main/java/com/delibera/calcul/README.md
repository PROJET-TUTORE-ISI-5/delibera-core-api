# M6 – Calcul

## Rôle
Cœur du système : pour un étudiant, note de chaque EC, résultat de chaque UE, crédits annuels et cumulés, dettes EC par EC (lot 1) ; puis évaluation de la règle de passage, proposition de décision, options de relèvement et UE prioritaires (lots 2 et 3). Calcul **en mémoire, sans accès à la base** : M7 charge les données, contrôle l'accès et enregistre.

Spécification : [`SPEC.md`](SPEC.md). Décisions : [`0013`](../../../../../../docs/decisions/0013-acquis-et-regles-de-calcul.md) (absences, dettes, arrondi), [`0014`](../../../../../../docs/decisions/0014-calcul-entites-et-ordre-des-lots.md) (entités dans M6, calcul pur avant M7), [`0015`](../../../../../../docs/decisions/0015-calcul-notes-manquantes-cumul-moyenne.md) (notes manquantes, cumul, moyenne annuelle, dossier incomplet), [`0016`](../../../../../../docs/decisions/0016-calcul-ue-prioritaires-incompletes.md) (UE incomplètes et UE prioritaires), [`0017`](../../../../../../docs/decisions/0017-calcul-persistance-deliberation-et-dettes.md) (enregistrement avant M7, dettes), [`0018`](../../../../../../docs/decisions/0018-calcul-performance-pre-deliberation.md) (performances).

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Lot 1 : note d'un EC (A3), résultats d'UE, crédits et dettes (A4) | CU04, CU06 | Terminée | feature/calcul-notes-credits |
| Lot 2 : évaluation de la règle et proposition (A5), scénarios T01 à T07 et T10 | CU04 | Terminée | feature/calcul-proposition |
| Lot 3 : options de relèvement (A6) et UE prioritaires (A7) | CU05 | Terminée | feature/calcul-cas-critiques |
| Lot 4 : persistance (entités, migration V20, `SituationService`, clé étrangère `dette_id`) | CU04, CU06 | Terminée | feature/calcul-persistance |
| Lot 5 : performances (BNF06), enregistrement par lots `enregistrerTout` | CU04 | Terminée (32 s pour 500 étudiants, acceptées) | feature/calcul-performance |

## Routes de l'API
Aucune : M6 est appelé par M7, qui contrôle l'accès.

## Modèle
Migration `V20__creer_tables_calcul.sql`. Entités de `calcul.domaine` (`EntiteEcole`, clés étrangères composées `(id, ecole_id)`), calculées en mémoire par les services de calcul puis enregistrées par `SituationService` :
- **`SituationAcademique`** (`situation_academique`) : `deliberationId` (clé étrangère vers `deliberation` ajoutée par V21 de M7, décisions 0017 et 0019), inscription annuelle, `numeroVersion` (colonne `version`), `enVigueur` (index unique partiel : une seule par délibération et par inscription), `versionPrecedente`, `dateCalcul`, crédits, `detteTotale`, moyenne ; compose ses `ResultatUE`, ses `Dette` et sa `PropositionDecision`. `enregistrer(deliberationId, precedente, proposition, date)` fixe la version et retire la précédente de la vigueur.
- **`ResultatUE`**, **`ResultatEC`**, **`Dette`** (`dette`, clé étrangère `inscription_pedagogique.dette_id` vers elle) ; une dette antérieure toujours due est reportée (copiée) dans chaque situation.
- **`PropositionDecision`** (`proposition_decision`) : état, explication, règle, condition dérogée ; compose ses `OptionRelevement` et `UEPrioritaire` (`completer(options, ues)`). Les autres conditions non satisfaites ne sont pas enregistrées.

Détail des valeurs calculées :
- **`ResultatEC`** : inscription pédagogique, `noteEC` (calculée, jamais modifiée), `noteRelevee` (jury), `noteRetenue()`, `valide` (note retenue ≥ note de validation), `eliminatoire` (< note éliminatoire), `creditsAcquis`, `estIncomplet()` (notes manquantes).
- **`ResultatUE`** : maquette d'UE, résultats de ses EC, `complete` (l'étudiant suit tous ses enseignements), `moyenne`, `valide`, `creditsAcquis`.
- **`Dette`** : EC, crédits, niveau et année d'origine.
- **`SituationAcademique`** : inscription annuelle, résultats des UE, dettes, `creditsAnnuels`, `creditsCumules`, `moyenne`, `getDetteTotale()`, `estIncomplete()`, `versContexte()` (contexte d'évaluation de M4 : crédits, dettes par niveau, moyenne, UE validées).
- **`Arrondi`** : deux décimales, `HALF_UP`, une seule fois à la fin ; quotients intermédiaires en `DECIMAL64`.

- **`EtatDecision`** : `ADMIS`, `A_DELIBERER`, `AJOURNE`, `BLOQUE_POUR_DETTE`, `ADMIS_APRES_RATTRAPAGE`, `SOUS_CONDITION` (jamais proposé : décision du jury, M7).
- **`PropositionDecision`** : état proposé, explication, règle appliquée, conditions non satisfaites ; `conditionDerogee()` (condition de crédits dérogeable visée par A6 et A7, pour un dossier à délibérer).
- **`OptionRelevement`** : EC visé, note actuelle, note cible, points ajoutés, crédits obtenus (valeur de la variable de la condition après relèvement), rang.
- **`UEPrioritaire`** : UE, crédits apportés (crédits de ses EC encore non acquis), écart à la note de validation, rang.

## Règles appliquées
### Note d'un EC (A3)
- Moyenne des types d'évaluation (hors RAT) pondérée par leurs pourcentages, arrondie une seule fois.
- Plusieurs notes d'un même type : moyenne, ou meilleure note pour les CC si `combinaisonCC = MEILLEURE_NOTE`.
- Rattrapage (si demandé) : `REMPLACE_SN`, la note RAT remplace la SN même plus basse ; `MEILLEURE_NOTE`, la meilleure des deux.
- Statuts : `ABSENT` vaut 0 (`traitementAbsence = ZERO`) ou rend l'EC incomplet (`NON_EVALUE`) ; `ABSENT_JUSTIFIE` rend l'EC incomplet ; `FRAUDE` vaut 0 (décision 0013) ; `DISPENSE` retire la note et redistribue le poids du type.
- **Note manquante** pour un type d'évaluation : EC incomplet (décision 0015).
- **Toutes les évaluations dispensées** : EC incomplet, aucune note à calculer (décision 0015).
- Note RAT `DISPENSE` : ignorée, la SN compte (décision 0015).
- Note relevée par le jury : retenue pour la validation, la note calculée reste inchangée.

### Résultats d'UE, crédits, dettes (A4)
- UE : moyenne des notes retenues de ses EC, pondérée par leurs crédits (`PONDEREE_PAR_CREDITS`) ou arithmétique ; validée si complète, moyenne ≥ note de validation et aucun EC éliminatoire ; nulle et non validée si un EC est incomplet.
- Crédits : UE validée, tous ses crédits ; sinon les EC validés si `capitalisationEC`.
- Un EC déjà acquis (`AcquisEC`) n'est ni recrédité ni compté en dette (T10).
- Crédits annuels : EC du niveau de l'étudiant seulement ; une dette reprise et validée ne compte qu'au cumul (décision 0013).
- Crédits cumulés : tous les acquis de l'étudiant (un par EC) plus les nouveaux EC acquis ; `AcquisEC` ne porte pas de niveau, le cumul ne se limite donc pas au cycle (décision 0015).
- Dettes : chaque EC suivi sans crédit (niveau d'origine : celui de son UE), plus les dettes antérieures dont l'EC n'est ni acquis ni repris cette année. M7 lit les dettes antérieures dans la plus récente délibération clôturée d'une année antérieure (décision 0022).
- Moyenne annuelle : moyenne des UE du niveau de l'étudiant pondérée par leurs crédits, nulle si une UE est incomplète ; les UE de dettes reprises n'y comptent pas (décision 0015).

### Proposition (A5)
- Règle satisfaite : `ADMIS`, ou `ADMIS_APRES_RATTRAPAGE` si elle ne l'est pas sans les notes de rattrapage (second calcul en mémoire, non enregistré).
- Une condition non dérogeable échoue : `BLOQUE_POUR_DETTE` si c'est une dette de niveau, sinon `AJOURNE`.
- Une condition de crédits échoue sans seuil limite, ou en dessous : `AJOURNE` ; sinon `A_DELIBERER`.
- **Dossier incomplet** (notes manquantes) : `A_DELIBERER`, explication « dossier incomplet », sans décision automatique (décision 0015).
- Explication : chaque échec (« crédits annuels 42 < 45 »), son seuil limite, « condition non dérogeable », puis « règle CODE version N ».

### Options de relèvement (A6)
- Pour la condition de crédits dérogée, chaque EC de l'année, du niveau de l'étudiant, ni validé, ni acquis, ni incomplet est relevé seul à la note de validation, et aussi à la note éliminatoire s'il est éliminatoire.
- La situation est recalculée en mémoire avec cette note relevée ; l'option est retenue si la condition est alors satisfaite.
- Classement : points ajoutés croissants, puis crédits obtenus décroissants (puis code de l'EC, pour un ordre stable). Liste vide si aucun relèvement ne suffit seul : le jury peut relever plusieurs EC un par un.

### UE prioritaires (A7)
- Manque = valeur de la condition moins la valeur observée ; rien si rien ne manque.
- Candidates : UE non validées du niveau, avec une moyenne ; apport = crédits de leurs EC encore non acquis ; écart = note de validation moins moyenne (zéro si l'UE n'est bloquée que par un EC éliminatoire).
- Séparation et évaluation : la composition qui comble le manque avec le moins d'UE, à égalité le plus petit écart total ; rangs par écart croissant. Vide si aucune ne suffit.
- **UE incomplètes** (moyenne nulle) écartées des candidates (décision 0016).

## Interfaces de service
| Interface | Méthodes | Appelant |
| --- | --- | --- |
| `CalculService` | `calculerSituation(DossierEtudiant, Reglages, avecRattrapage)`, `calculerNoteEC(ip, notes, noteRelevee, Reglages, avecRattrapage)`, `calculerResultatUE(maquette, ecs, Reglages, complete)` | M7 (A1, recalcul après relèvement) ; A5 (second calcul sans rattrapage) |
| `MoteurReglesService` | `proposer(situation, regle, DossierEtudiant, Reglages)` | M7 (A1) |
| `SituationService` | `enregistrer(deliberationId, situation, proposition)`, `enregistrerTout(deliberationId, List<SituationCalculee>)` (lots de 50, A1 ; une seule lecture des versions en vigueur), `enVigueur(deliberationId, inscriptionAnnuelleId)`, `enVigueur(deliberationId)`, `versions(deliberationId, inscriptionAnnuelleId)`, `parId`, `deLaProposition`, `duResultatEC` (lot 3 de M7), `dettesEnVigueur(deliberationIds, etudiantIds)` (dettes antérieures, décision 0022), `deliberationsDesEtudiants(deliberationIds, etudiantIds)` (dernière délibération de chaque étudiant, décision 0024) | M7 seul (aucun contrôle de permission ici) |
| `CasCritiquesService` | `optionsRelevement(situation, condition, DossierEtudiant, Reglages)`, `uesPrioritaires(situation, condition, DossierEtudiant, Reglages)` | M7 (A1, CU05), pour un dossier à délibérer |

`DossierEtudiant` : inscription annuelle, inscriptions pédagogiques, notes actives, acquis, dettes antérieures, notes relevées ; M7 le construit à partir de `InscriptionService` (M5).

## Tests
| Classe | Couvre |
| --- | --- |
| `CalculServiceImplTest` | A3 : moyenne pondérée, rattrapage (`REMPLACE_SN`, `MEILLEURE_NOTE`, sans rattrapage), plusieurs CC, absences, fraude, dispense, note manquante, arrondi unique (9,995 → 10,00), note relevée. A4 : UE validée, capitalisation et dettes, EC éliminatoire, dette reprise (UE incomplète, cumul sans annuel, dette soldée), T10, situation incomplète |
| `ScenariosAcceptationTest` | De bout en bout (notes, A3, A4, A5) : T01, T02, T03 (et sous le seuil limite), T04, T05, T06 (avec et sans seuil limite), T07, T10, dossier incomplet, condition non dérogeable hors dette |
| `CasCritiquesServiceImplTest` | A6 : exemple de Paul (Algorithmique 2, 8,5 → 10, +1,5, 45 crédits, rang 1), EC éliminatoire à deux cibles, aucune option. A7 : une UE, moins d'UE malgré un écart plus grand, deux UE rangées par écart, aucune composition, rien ne manque, condition hors crédits |

| `SituationServiceIntegrationTest` | PostgreSQL (V20) : dossier à délibérer enregistré avec résultats, dette, proposition, option et UE prioritaire ; relèvement puis version 2 seule en vigueur, version 1 consultable, note calculée intacte ; clé étrangère `dette_id` ; lot refusé s'il contient deux fois le même étudiant |
| `PerformanceCalculIntegrationTest` | BNF06 sur PostgreSQL : 500 étudiants (10 UE de 3 EC), calcul, proposition, cas critiques et enregistrement par lots de 50 étudiants en moins de 40 s (objectif 30 s ; 14,5 s mesurées avec des lots JDBC de 500 et des INSERT réécrits, décisions 0018 et 0029) ; recalcul après relèvement en moins de 5 s (0,5 s) |

`DossierFictif` (tests) construit les dossiers fictifs UE par UE pour les scénarios et les cas critiques.

## Écarts avec le SPEC.md
- Les services reçoivent `Reglages`, la règle figée et un `DossierEtudiant` au lieu d'une `Deliberation` (décision 0014).
- `CasCritiquesService` reçoit aussi le `DossierEtudiant` et les `Reglages`, pour recalculer la situation après relèvement (A6) et exclure les EC acquis (A7).
- `calculerResultatUE` reçoit `complete` (A4 l'utilise, la signature du SPEC ne l'avait pas).
- Dettes : clé étrangère seulement, rattachement et contrôle des inscriptions `DETTE` avec M7 (décision 0017).
- Dépôts dans `calcul.repository` (convention du code) et non `calcul.depot`.
- À faire avec M7 : `getResultatRetenu()` (décision du jury), lecture des dettes ouvertes de la dernière délibération clôturée.
