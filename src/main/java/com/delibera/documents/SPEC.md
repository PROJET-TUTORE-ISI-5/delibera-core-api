# M8 – Documents et statistiques : spécifications

> **Sources** : cahier d'analyse v2.3 (§3.1 BF13 et BF14, §3.4 CU08, §4.2.5, §5.10), cahier de conception (version en ligne de fin novembre 2026 : §2.2, §2.3, §4.2.1, §5.2, §6.1.6, §6.1.8), cahier des charges technique (BF13, BF14, BNF06), maquettes Figma (section « Modèles des documents générés (PDF A4 et XLSX) »).
> **Maquettes Figma** : [Procès-verbaux (section « Procès-verbaux, réclamations et règles de passage »)](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=137-23086) · [Écrans – Statistiques](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=75-2798) · [Modèles des documents générés (PDF A4 et XLSX)](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=222-43459).
> Ce fichier est la référence pour développer le module. Les éléments marqués **[Proposition]** ne figurent pas dans les cahiers : faites-les valider par l'équipe avant de les implémenter.

## 1. Rôle

Seul module qui produit des documents. Il génère :
- le procès-verbal (PV) de délibération, au **modèle officiel de chaque école** ;
- les listes par décision ;
- les relevés de situation ;
- les statistiques par niveau, filière et année, avec leurs exports.

Paquetage : `com.delibera.documents`.

## 2. Exigences couvertes

| Code | Exigence |
| --- | --- |
| BF13 | Générer le PV **pendant la séance**, selon les modèles existants, avec la raison de chaque décision du jury, prêt à signer. Une régénération produit un **nouveau PV sans supprimer le précédent** ; le signataire et la date de signature sont enregistrés. Listes par décision dès la clôture. |
| BF14 | Statistiques : taux d'admission, répartition des décisions par niveau, formation et année. |
| BNF06 | Génération du PV en moins de 5 s. |

## 3. Acteurs et permissions

| Cas | Acteur | Permission |
| --- | --- | --- |
| CU09 Générer le PV et les listes | Gestionnaire académique, président du jury | `PV_GENERER` (le président seulement pour sa délibération) |
| Enregistrer la signature du PV | Président du jury | `PV_GENERER` *(validé le 21/12/2026, décision 0025)* |
| CU10 Consulter les statistiques | Administrateur d'école, gestionnaire, président, auditeur | `STATS_CONSULTER` |

## 4. Cas d'utilisation

Le cahier d'analyse ne détaille ni CU09 ni CU10. Déroulés déduits de BF13, BF14 et de la séquence de CU08, validés avec les décisions 0025 à 0028 (21/12/2026).

### CU09 – Générer le PV et les listes

1. ~~À la validation (CU08), M7 demande le PV.~~ Le gestionnaire ou le président demande le PV ; M8 le génère en PDF avec le modèle de l'école *(décidé le 21/12/2026 : à la demande, décision 0025)*. Il se signe pendant la séance ou après la clôture ; hors séance et avant la clôture (délibération pré-délibérée ou rouverte), c'est un projet, qui ne se signe pas *(décidé le 21/12/2026)*.
2. Le PV contient :
   - école, année, niveau ;
   - composition du jury (président et membres) ;
   - pour chaque étudiant, le résultat retenu et, pour chaque décision du jury, son motif ;
   - les relèvements de note ;
   - la version des règles appliquées.
3. Le PV reçoit un numéro unique dans l'école et son empreinte SHA-256. Le numéro est partagé par les versions successives du PV d'une délibération ; une seconde empreinte, celle du contenu, est imprimée en pied de page (section 6) *(validé le 21/12/2026, décision 0025)*.
4. Le président signe sur place. Le système enregistre le signataire et la date de signature. Un PV signé ne se modifie plus : son empreinte le prouve.
5. Listes par décision (`ADMIS`, `ADMIS_APRES_RATTRAPAGE`, `SOUS_CONDITION`, `AJOURNE`, `BLOQUE_POUR_DETTE`) en PDF et XLSX, dès la clôture. La liste des admis réunit `ADMIS` et `ADMIS_APRES_RATTRAPAGE` *(décidé le 21/12/2026, décision 0025)*. Quatre listes, générées à la demande sans être stockées, pour une délibération clôturée (décision 0026, validée le 21/12/2026).
6. Après une réouverture (CU14), un nouveau PV est généré ; **l'ancien reste conservé**. Le nouveau PV garde le numéro et prend la version suivante (« PV n° SJI-PV-2026-0042, version 2 ») *(validé le 21/12/2026, décision 0025)*.

### CU10 – Consulter les statistiques

- Taux d'admission et répartition des résultats retenus, par niveau, filière et année, avec des filtres.
- Taux d'admission : (`ADMIS` + `ADMIS_APRES_RATTRAPAGE`) / délibérés. Les admis sous condition, les ajournés et les bloqués pour dette n'y entrent pas (validé le 21/12/2026, décision 0028). Délibérés : résultat retenu autre que « à délibérer » ; seules les délibérations pré-délibérées ou au-delà comptent, et l'accès se décide délibération par délibération (décision 0028).
- Export XLSX (structure : section « Modèles des documents » ci-dessous).
- Sur une délibération en cours, les statistiques sont **provisoires** et signalées comme telles (séquence de CU04).

### Modèles des documents

Maquettes : Figma, section « Modèles des documents générés (PDF A4 et XLSX) ». Elles servent de modèle par défaut tant que le modèle officiel de l'école (R7) n'est pas fourni ; le modèle `.jrxml` de chaque école reprend ensuite sa propre mise en page.

Règles communes aux PDF :
- A4 portrait, corps de texte de 9,5 à 11 pt, lisible imprimé en noir et blanc ;
- en-tête : logo et nom de l'école (M2 ; à défaut de logo, le sigle sur fond de couleur), cycle, niveau et année, référence du document à droite ;
- pied de page : école, référence et version, « généré par Délibéra », date de génération, « Page n / N ».

| Document | Contenu |
| --- | --- |
| PV de délibération | Numéro et version ; règle de passage appliquée (code, version, seuil, seuil limite) ; séances (clôture, réouvertures) ; composition du jury ; synthèse par décision ; résultats retenus par matricule (n°, matricule, nom, crédits, décision), un astérisque signalant une décision du jury ou un relèvement. **Annexe** : décisions du jury avec la proposition d'origine et le motif ; relèvements (EC, note avant et après, date) ; réouvertures (date, auteur de l'autorisation, réclamation, version précédente conservée). Zones de signature du président et des membres. Empreinte du contenu, abrégée, en pied de page. |
| Liste par décision | Titre et effectif ; délibération et date de clôture ; ordre alphabétique (nom, puis prénom) ; n°, matricule, nom et prénom, crédits validés, observation. La **liste des admis** réunit `ADMIS` et `ADMIS_APRES_RATTRAPAGE`, avec l'observation « Après rattrapage ». Pied de page : « Liste arrêtée à la clôture du … (PV version n) ». |
| Relevé de situation | Identité de l'étudiant (nom, matricule, niveau, filière, année) ; délibération et PV ; version de la situation et sa date ; synthèse (crédits de l'année, crédits cumulés, crédits en dette, moyenne annuelle, décision du jury et sa date) ; UE par semestre (code, intitulé, crédits obtenus sur crédits de l'UE, moyenne, résultat : validée, validée après rattrapage, non validée, partielle avec EC capitalisés), sous-totaux par semestre et total de l'année ; motif quand la décision fait suite à une réclamation ; détail des crédits en dette. Mention : « Document d'information · seul le PV signé fait foi ». |
| Export des statistiques (XLSX) | Une feuille par vue de l'écran Statistiques : « Synthèse », « Par niveau », « Par filière », « Décisions du jury ». Titre et source en lignes 1 et 2, en-têtes figés, nombres enregistrés comme nombres, taux calculés par formule. Aucune donnée nominative, sauf dans « Décisions du jury » (matricule, décision, motif), incluse seulement si l'utilisateur a aussi `DOSSIER_CONSULTER`. |

## 5. Modèle de données

### ProcesVerbal (hérite de `EntiteEcole`)

| Attribut | Type | Règle |
| --- | --- | --- |
| `numero` | `String` | Unique dans l'école, partagé par les versions du PV d'une même délibération. Format : `<sigle>-PV-<année de la première génération>-<compteur de l'école sur 4 chiffres>`, par exemple `SJI-PV-2026-0042` (décision 0025) |
| `version` | `int` | 1 au premier PV, puis + 1 à chaque régénération ; (`numero`, `version`) unique dans l'école (décision 0025) |
| `dateGeneration` | `LocalDateTime` | |
| `dateSignature` | `LocalDateTime` | Nulle tant que non signé |
| `cheminFichier` | `String` | Emplacement du PDF dans le stockage des documents |
| `empreinteSha256` | `String` | Empreinte du PDF : preuve qu'un PV signé n'a pas été modifié |
| `empreinteContenu` | `String` | Empreinte des données du PV, imprimée en pied de page (section 6), sans la date de publication (décision 0025) |

Méthodes : `signer(MembreJury signataire, LocalDateTime date)`, `estSigne() : boolean`.

Associations : consigne une `Deliberation` (M7, 0..* PV par délibération) ; signé par un `MembreJury` (0..1).

### Types non persistés (`record`)

`Document` (nom, type MIME, contenu ou emplacement), `Statistiques`, `FiltreStatistiques` (année, niveau, filière, délibération).

## 6. Règles techniques

- ~~JasperReports, avec un modèle `.jrxml` par école ; exports XLSX avec Apache POI.~~ *Décidé le 21/12/2026 (décision 0025)* : un **modèle Thymeleaf par école** (`modeles-documents/<SIGLE>/<document>.html`, à défaut le modèle par défaut tiré des maquettes), versionné dans Git, rendu en PDF par **OpenHTMLtoPDF** ; exports XLSX avec **fastexcel**. Les modèles reproduisent la mise en page officielle de chaque école (référence R7).
- **Stockage des PDF** hors de la base, dans un volume sauvegardé chaque nuit avec la base, chemin `<école>/<délibération>/<numéro>-v<version>.pdf` *(décidé le 21/12/2026, décision 0025)*.
- **Génération à la demande** *(décidé le 21/12/2026)* : le PV se génère par `POST /deliberations/{id}/proces-verbaux`, pendant la séance (projet, non signable) ou après la clôture ; la clôture n'en génère pas.
- **Un PV signé est immuable.** Une correction produit un nouveau PV (même numéro, version suivante ; décision 0025).
- **Empreintes** (décision 0025) : un PDF ne peut pas contenir sa propre empreinte. `empreinteContenu` se calcule avant la mise en page, sur les données du PV sous une forme canonique (jury, résultats, décisions, motifs, relèvements, version des règles) ; imprimée, abrégée, en pied de page, elle relie le papier signé aux données. `empreinteSha256` est celle du fichier PDF : enregistrée en base, elle s'affiche dans l'application.
- **Relevé de situation** : il se génère pour une version donnée de la situation (par défaut, celle en vigueur). Les sous-totaux par semestre sont agrégés à la mise en page à partir des résultats d'UE (sommes des crédits, moyenne pondérée par les crédits), sans recalcul des notes (décision 0027).
- **Contenu** : aucune donnée inutile. Pas de mot de passe ni de jeton ; les documents ne contiennent que les identités et résultats nécessaires.
- **Performance** : le PV se génère en moins de 5 s, à partir des données déjà calculées. Aucun recalcul dans M8.

## 7. Interfaces de service (cahier de conception, §6.1.8)

```java
public interface DocumentService {
    ProcesVerbal genererPV(Long deliberationId);
    List<Document> genererListes(Long deliberationId);
    Statistiques statistiques(FiltreStatistiques filtre);
}
```

Implémenté (`DocumentService`) : `genererPV`, `procesVerbaux`, `fichierPV`, `signerPV`, `listes(deliberationId, etat, format)`, `releve(situationId, version)`, `statistiques(anneeId, niveauId, filiereId)`, `statistiquesRattrapage(…)` et `statistiquesJury(…)` (décision 0031), `exporterStatistiques(anneeId, niveauId, filiereId)`. Les PV et les listes sont des fichiers (`FichierDocument`), non des entités `Document`.

## 8. API REST

Routes validées avec les décisions 0025 (PV), 0026 (listes), 0027 (relevé), 0028 (statistiques) et 0031 (onglets « UE et rattrapage » et « Décisions du jury »).

| Verbe | Route | Permission |
| --- | --- | --- |
| POST | `/api/v1/deliberations/{id}/proces-verbaux` | `PV_GENERER` |
| GET | `/api/v1/deliberations/{id}/proces-verbaux` | `PV_GENERER` ou `DOSSIER_CONSULTER` |
| GET | `/api/v1/proces-verbaux/{id}/fichier` (PDF) | Idem |
| POST | `/api/v1/proces-verbaux/{id}/signature` | `PV_GENERER` (président de la délibération) |
| GET | `/api/v1/deliberations/{id}/listes?etat=&format=pdf\|xlsx` | `PV_GENERER` |
| GET | `/api/v1/situations/{id}/releve?version=` (PDF ; sans `version`, celle en vigueur) | `DOSSIER_CONSULTER` (ou membre du jury) |
| GET | `/api/v1/statistiques?anneeId=&niveauId=&filiereId=` | `STATS_CONSULTER` |
| GET | `/api/v1/statistiques/rattrapage?anneeId=&niveauId=&filiereId=` | `STATS_CONSULTER` (décision 0031) |
| GET | `/api/v1/statistiques/jury?anneeId=&niveauId=&filiereId=` | `STATS_CONSULTER` (décision 0031) |
| GET | `/api/v1/statistiques/export?anneeId=&niveauId=&filiereId=` (XLSX) | `STATS_CONSULTER` ; feuille « Décisions du jury » seulement avec `DOSSIER_CONSULTER` |

## 9. Dépendances

| Vers | Pour |
| --- | --- |
| M7 Délibération | Données préparées par M7 : `DonneesPV`, `DonneesReleve`, `ResultatsDeliberation`, `PorteeDeliberation` (décisions 0022, 0025, 0027, 0028). Pas de dépendance circulaire : M7 n'appelle pas M8. |
| M3 Référentiel | Libellés des niveaux, filières, UE et EC |
| M9 Audit | Génération et signature des PV |

Appelé par : les contrôleurs de M8 seulement. Le PV se génère à la demande, pas à la clôture (décision 0025).

## 10. Journal d'audit

`PV_GENERE` (numéro, empreinte), `PV_SIGNE` (signataire, date) (décision 0025), `STATISTIQUES_EXPORTEES` (décision 0028), `LISTES_GENEREES` (décision 0026).

## 11. Tests d'acceptation

- Le PV contient la composition du jury et le motif de chaque décision du jury.
- Régénération : un nouveau PV, avec le même numéro et la version suivante (décision 0025), et l'ancien PV reste disponible.
- Signature : signataire et date enregistrés. Un PV signé ne peut plus être modifié, et son empreinte correspond au fichier.
- L'empreinte du contenu imprimée sur le PV se recalcule à l'identique à partir des données de la délibération (décision 0025).
- Génération en moins de 5 s pour une délibération de 500 étudiants.
- Les listes par décision correspondent aux résultats retenus de la version en vigueur. La liste des admis contient les `ADMIS` et les `ADMIS_APRES_RATTRAPAGE`, par ordre alphabétique.
- Le relevé d'une version antérieure de la situation affiche les données de cette version.
- Export XLSX : les taux sont des formules ; sans `DOSSIER_CONSULTER`, pas de feuille « Décisions du jury ».
- Statistiques : taux d'admission juste sur un jeu de données connu ; filtres par niveau, filière et année.
- Isolation : PV et statistiques d'une autre école inaccessibles.

## 12. Questions ouvertes

1. **Modèles officiels de PV de SJI et SJM** (référence R7) : à obtenir auprès des scolarités. Ils sont indispensables pour les modèles JasperReports. En attendant, les maquettes Figma servent de modèle par défaut.
2. ~~Format du numéro de PV~~ : `SJI-PV-2026-0042` (sigle, année de la première génération, compteur de l'école), avec une version par régénération (validé le 21/12/2026).
3. ~~Pour éviter la dépendance circulaire avec M7 : M7 transmet-il un `record` avec toutes les données du PV, au lieu de l'identifiant de la délibération ?~~ M7 prépare `DonneesPV` (décision 0022) ; M8 les lit et M7 n'appelle pas M8 (décision 0025).
4. ~~Liste exacte des indicateurs statistiques attendus par les écoles, au-delà du taux d'admission et de la répartition des décisions.~~ *Décidé le 21/12/2026 (décision 0028)* : effectif, délibérés, admis, taux d'admission, répartition et décisions du jury suffisent pour l'instant ; d'autres s'ajouteront à la demande des écoles.
5. ~~La liste des admis doit-elle signaler une admission par décision du jury (observation « Décision du jury », comme dans la maquette) ?~~ Non : seulement « Après rattrapage » (décidé le 21/12/2026, décision 0025).
6. ~~Signature~~ *Décidé le 21/12/2026 (décision 0025)* : seul le président signe, la dernière version seulement, en séance ou après la clôture, données inchangées ; une nouvelle version est refusée tant que la version signée correspond aux données. Numéro `<sigle>-PV-<année>-<compteur>` validé (question 2) ; l'empreinte du contenu exclut la date de publication.
7. ~~Relevé (décision 0027) : « validée après rattrapage » n'est pas affichée, faute de savoir, dans les résultats enregistrés, si une UE n'a été validée que grâce au rattrapage. Faut-il l'enregistrer par UE au calcul (M6) ?~~ *Décidé le 21/12/2026* : non, pas pour l'instant ; le relevé affiche « Validée », « Partielle (EC capitalisés) », « Non validée » ou « Incomplète ».
