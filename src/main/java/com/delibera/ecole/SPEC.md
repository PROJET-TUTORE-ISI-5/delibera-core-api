# M2 – Écoles clientes : spécifications

> **Sources** : cahier d'analyse v2.3 (§3.2.2, §3.4 CU15, §4.2.1, §4.2.7), cahier de conception (version en ligne de fin novembre 2026 : §2.1, §2.3, §6.1.1, §6.1.2), cahier des charges technique (BF19, BNF12, BNF13).
> **Maquettes Figma** : [Écrans – Paramètres de l’école](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=185-32015) · [Écrans – Console de la plateforme (CU15)](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=202-35899) · [Écrans – Barre supérieure et Mon compte](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=213-40275).
> Ce fichier est la référence pour développer le module. Les éléments marqués **[Proposition]** ne figurent pas dans les cahiers : faites-les valider par l'équipe avant de les implémenter.

## 1. Rôle

La plateforme est un service partagé (SaaS) : chaque école (SJI, SJM, puis toute autre) est un client autonome. Ce module crée les écoles, les suspend et les réactive, et crée leur premier administrateur. Il permet aussi à l'administrateur d'école de régler l'identité de son école (nom, sigle, logo), son fuseau horaire et l'exigence de double authentification **[Proposition]**. Il fournit aussi le contexte d'école de chaque requête : `ContexteEcole` et le filtre Hibernate, déjà en place dans `commun.isolation`.

Paquetage : `com.delibera.ecole`.

## 2. Exigences couvertes

| Code | Exigence |
| --- | --- |
| BF19 | Créer une école cliente et son premier administrateur, la suspendre ou la réactiver. Réservé à l'administrateur de la plateforme, qui n'accède pas aux notes. |
| BNF12 | Les données d'une école ne sont jamais visibles ni modifiables par les utilisateurs d'une autre école. |
| BNF13 | L'administrateur de la plateforme n'accède à aucune donnée académique. |

## 3. Acteurs et permissions

| Cas | Acteur | Permission |
| --- | --- | --- |
| CU15 Gérer les écoles clientes | Administrateur de la plateforme (compte sans école) | `ECOLE_GERER` |
| Paramétrer son école (nom, sigle, logo, fuseau, double authentification) | Administrateur d'école | `PARAM_GERER` **[Proposition]** |
| Lire son école (nom, sigle, logo, fuseau, double authentification) | Tout utilisateur d'une école | Authentifié **[Proposition]** |

`ECOLE_GERER` n'est jamais accordée à un rôle d'école (CU16).

**Pourquoi `PARAM_GERER`** : l'administrateur d'école la détient déjà pour les paramètres de délibération (CU13), et la liste des 18 permissions du cahier d'analyse reste inchangée. Elle ne donne accès qu'à **l'école du jeton**, par `/api/v1/ecoles/courante`. Le code, le statut et la date d'adhésion restent réservés à l'administrateur de la plateforme (`ECOLE_GERER`).

## 4. Cas d'utilisation

### CU15 – Gérer les écoles clientes

- **Préconditions** : l'acteur est authentifié comme administrateur de la plateforme.
- **Scénario principal** :
  1. Il crée l'école : code, nom et sigle ; logo facultatif ; fuseau horaire et exigence de double authentification (Figma, section « Écrans – Console de la plateforme (CU15) », création en deux étapes) **[Proposition pour le sigle et le logo]**.
  2. Il crée le compte de son administrateur d'école, qui reçoit ses accès par un lien d'activation (M1, M10).
  3. L'école est active : son administrateur peut paramétrer le référentiel et les paramètres (CU01, CU13), et ses gestionnaires saisir les règles de passage (CU02).
- **Scénarios alternatifs** :
  - Code déjà utilisé : refus (`CODE_ECOLE_DEJA_UTILISE`).
  - Code qui ne peut pas servir d'adresse (décision 0053) : de 2 à 20 lettres, chiffres ou « - », sans « - » au début ni à la fin (400) ; codes réservés `WWW`, `API`, `UI`, `APP`, `ADMIN`, `MAIL` refusés (`CODE_ECOLE_RESERVE`).
  - Logo refusé : mêmes règles et mêmes codes que pour l'administrateur d'école (`LOGO_FORMAT_INVALIDE`, `LOGO_TROP_VOLUMINEUX`). L'école peut être créée sans logo.
  - École suspendue : motif obligatoire (`MOTIF_OBLIGATOIRE`). Ses utilisateurs ne peuvent plus se connecter et leurs sessions sont révoquées **[Proposition]**. Ses données sont conservées.
  - École réactivée : ses utilisateurs peuvent de nouveau se connecter.
- **Postcondition** : l'école existe avec son premier administrateur ; ses données sont isolées de celles des autres écoles.

### Paramétrer son école [Proposition]

Écran : onglet « École » de « Règles et paramètres » (Figma, section « Écrans – Paramètres de l'école »).

- **Préconditions** : l'acteur est un utilisateur de l'école et détient `PARAM_GERER`.
- **Scénario principal** :
  1. Il modifie le nom, le sigle, le fuseau horaire ou l'exigence de double authentification, puis enregistre.
  2. Il remplace le logo en déposant un fichier. Le logo apparaît dans la barre supérieure et en tête des PV, des listes et des relevés (M8).
  3. Chaque modification est inscrite au journal d'audit, avec l'ancienne et la nouvelle valeur.
- **Scénarios alternatifs** :
  - Logo refusé (422) : ni PNG, ni JPEG, ni SVG (`LOGO_FORMAT_INVALIDE`), ou plus de 1 Mo (`LOGO_TROP_VOLUMINEUX`). Le logo actuel reste en place.
  - Activation de la double authentification : le client demande une confirmation et indique le nombre de comptes actifs de l'école. Les sessions en cours ne sont pas révoquées. Le code TOTP est demandé à la connexion suivante ; un compte sans secret TOTP passe d'abord par l'enrôlement (M1).
  - Désactivation : le code n'est plus demandé à partir de la connexion suivante. Les secrets TOTP déjà enregistrés sont conservés.
- **Postcondition** : les nouveaux réglages valent pour tous les utilisateurs de l'école, dès leur requête suivante (nom, sigle, logo, dates affichées) ou leur connexion suivante (double authentification).

## 5. Modèle de données

### Ecole

Hérite de `EntiteBase`, **et non** de `EntiteEcole` : c'est la racine de l'isolation.

| Attribut | Type | Règle |
| --- | --- | --- |
| `code` | `String` | **Unique sur toute la plateforme** (exemples : `SJI`, `SJM`). Donne l'adresse de l'espace web de l'école, `<code>.delibera.space` en minuscules (décision 0053). Un ancien code avec « _ » se corrige une seule fois (`PUT /api/v1/ecoles/{id}/code`) |
| `nom` | `String` | Obligatoire |
| `statut` | `StatutEcole` | `ACTIVE` ou `SUSPENDUE` |
| `dateAdhesion` | `LocalDate` | |
| `doubleAuthentification` | `boolean` | Exige le code TOTP à la connexion de ses utilisateurs |
| `fuseauHoraire` | `String` | Identifiant IANA, par exemple `Africa/Douala` ; sert à afficher les dates |
| `sigle` | `String` | Obligatoire, 2 à 12 caractères, saisi à la création. Affiché à côté du nom et en tête des PV **[Proposition]** |
| `cheminLogo` | `String` | Remplacé par l'entité `LogoEcole` (table `logo_ecole`, une ligne par école) : contenu, type, nom, taille, empreinte. Déposé à la création ou plus tard, par l'administrateur de la plateforme ou celui de l'école (décidé, décision 0034 : en base, et non dans le stockage des documents, qui dépend de M2) |

Méthodes :
- `activer() : void`
- `suspendre(String motif) : void`
- `estActive() : boolean`
- `parametrer(String nom, String sigle, String fuseauHoraire, boolean doubleAuthentification) : void` **[Proposition]**
- `changerLogo(...)` : porté par le service, qui enregistre `LogoEcole` (décidé, décision 0034)

Règles du logo (décidé, décisions 0034 et 0052 ; un logo peut être retiré par `DELETE`) :
- PNG, JPEG ou SVG, 1 Mo au plus, **de toutes proportions** (décision 0052). Le type est vérifié sur le contenu du fichier, pas sur son extension.
- Une image PNG ou JPEG est réduite à **512 px au plus grand côté**, proportions gardées, et enregistrée en PNG. Elle fait 8 192 px de côté au plus au dépôt. Un SVG reste vectoriel et doit avoir une `viewBox`, ou une largeur et une hauteur.
- Affichage sans déformation : en-tête des documents dans un cadre de 14 mm de haut et 40 mm de large au plus, e-mails dans 36 px de haut et 108 px de large au plus.
- Un SVG est nettoyé avant d'être stocké : scripts, attributs `on*`, liens et images externes sont retirés.
- Le logo est servi avec son type (`image/png` ou `image/svg+xml`). Les PV déjà générés gardent le logo de leur génération, incorporé au PDF.

Associations, toutes vers d'autres modules : organiser des années (`AnneeAcademique`, M3) ; offrir des cycles (`Cycle`, M3) ; définir les catalogues `UE` et `EC` (M3) ; accueillir des étudiants (`Etudiant`, M5) ; fixer des règles (`ReglePassage`, M4) ; avoir des utilisateurs (`Utilisateur`, M1) et des rôles personnalisés (`Role`, M1).

### Énumération

| Énumération | Valeurs |
| --- | --- |
| `StatutEcole` | `ACTIVE`, `SUSPENDUE` |

### Table

- `ecole` : code unique, plus les colonnes de `EntiteBase`.
- Séquence `ecole_seq` (pas de 50).
- C'est la **première migration métier** : toutes les tables d'école y font référence par `ecole_id` (clé étrangère et index).

## 6. Isolation des écoles (déjà en place dans `commun`)

- Toute entité qui appartient à une école hérite de `EntiteEcole` (36 entités). Sa colonne `ecole_id` est remplie depuis `ContexteEcole` à la création, et ne change plus.
- Le filtre Hibernate `filtreEcole` (`ecole_id = :ecoleId`) est actif en permanence, y compris pour les chargements par identifiant. Sans école dans le contexte, il ne laisse passer aucune ligne.
- L'école du contexte vient de la revendication `ecole` du jeton JWT (`ContexteEcoleFilter`), jamais du client.
- **Contrainte de l'analyse** (§4.2.7) : deux objets reliés appartiennent toujours à la même école. Les services la vérifient à chaque saisie et à chaque import. Exemples :

  ```
  context InscriptionAnnuelle inv memeEcole:
    self.anneeAcademique.ecole = self.etudiant.ecole
    and self.niveau.cycle.ecole = self.etudiant.ecole

  context Enseignement inv memeEcole:
    self.ec.ecole = self.maquetteUE.ue.ecole
    and self.maquetteUE.semestre.anneeAcademique.ecole = self.ec.ecole
  ```

- Un traitement lancé hors d'une requête (tâche planifiée, calcul en parallèle) passe par `ContexteEcole.executerPour(ecoleId, action)`.

## 7. Interfaces de service [Proposition]

Le cahier de conception ne détaille pas l'interface de M2. Signatures proposées :

```java
public interface EcoleService {
    Ecole creer(String code, String nom, String sigle, String fuseauHoraire, boolean doubleAuthentification,
            NouvelAdministrateur administrateur);    // crée aussi le compte (M1) et envoie l'activation (ou invite, 0045)
    Administrateur inviterAdministrateur(Long ecoleId, NouvelAdministrateur administrateur);       // 0045
    Administrateur remplacerAdministrateur(Long ecoleId, Long utilisateurId, NouvelAdministrateur a); // 0045 : en attente seulement
    Administrateur renvoyerLienAdministrateur(Long ecoleId, Long utilisateurId);                    // 0045
    Ecole changerLogo(Long ecoleId, byte[] contenu, String nomFichier); // ECOLE_GERER : à la création ou plus tard
    UtilisationPlateforme utilisationPlateforme(int nombreDeMois);      // ECOLE_GERER : tableau de bord de la console
    FicheEcole fiche(Long ecoleId);                                     // ECOLE_GERER : informations, administrateurs, utilisation, historique
    Ecole modifier(Long ecoleId, String nom, String fuseauHoraire, boolean doubleAuthentification);
    void suspendre(Long ecoleId, String motif);       // révoque les sessions de l'école
    void reactiver(Long ecoleId);
    Page<Ecole> lister(Pageable page);
    Ecole ecoleCourante();                           // école de l'utilisateur connecté
    Ecole parametrerEcoleCourante(ParametresEcole parametres); // PARAM_GERER : nom, sigle, fuseau, double authentification
    Ecole changerLogo(byte[] contenu, String nomFichier);      // PARAM_GERER : contrôle et nettoyage du fichier
    Optional<Logo> logo(Long ecoleId);                         // contenu et type, pour l'en-tête du client et M8
    long nombreComptesActifs();                                // confirmation de la double authentification (via M1)
    boolean estActive(Long ecoleId);                 // utilisé par M1 (A8, CU00)
}
```

`NouvelAdministrateur` (nom, prénom, e-mail), `ParametresEcole` (nom, sigle, fuseau horaire, double authentification), `Logo` (contenu, type), `UtilisationPlateforme` et `FicheEcole` (voir ci-dessous) sont des `record`.

### Console de la plateforme : volumes d'utilisation [Proposition]

Le tableau de bord et la fiche d'une école (Figma, section « Écrans – Console de la plateforme (CU15) ») montrent **des volumes seulement**, pour respecter BNF13.

| Autorisé | Interdit |
| --- | --- |
| Écoles par statut ; comptes par école et par statut ; connexions réussies par école et par mois ; nombre de délibérations par statut ; volume des documents stockés ; date de la dernière connexion de l'administrateur initial ; actions `ECOLE_*` du journal | Notes, résultats, décisions et motifs du jury, taux d'admission, noms ou matricules d'étudiants, contenu des documents |

- `UtilisationPlateforme` : pour chaque école, statut, comptes, délibérations en cours, et connexions réussies sur les `nombreDeMois` derniers mois (6 par défaut).
- `FicheEcole` : informations de l'école ; administrateur initial (nom, e-mail, statut du compte, dernière connexion, double authentification enregistrée ou non) ; utilisation (comptes, connexions réussies sur 30 jours ou depuis la suspension, délibérations par statut, volume des documents) ; historique des actions `ECOLE_*`.
- Sources : comptes et dernière connexion (M1), délibérations par statut (M7), volume des documents (M8), connexions et historique (M9, actions `CONNEXION_REUSSIE` et `ECOLE_*`).
- Le compte de la plateforme n'a pas d'école dans son contexte, donc le filtre `filtreEcole` ne lui laisse rien voir. Chaque module fournit une **requête d'agrégat dédiée**, qui ne renvoie que des nombres par `ecole_id`, jamais d'entité.

## 8. API REST [Proposition]

| Verbe | Route | Permission |
| --- | --- | --- |
| GET, POST | `/api/v1/ecoles` | `ECOLE_GERER` |
| GET, PATCH | `/api/v1/ecoles/{id}` | `ECOLE_GERER` |
| POST | `/api/v1/ecoles/{id}/suspension` | `ECOLE_GERER` |
| POST | `/api/v1/ecoles/{id}/reactivation` | `ECOLE_GERER` |
| PUT, GET, DELETE | `/api/v1/ecoles/{id}/logo` (multipart pour le dépôt) | `ECOLE_GERER` |
| GET | `/api/v1/ecoles/{id}/fiche` | `ECOLE_GERER` : `FicheEcole` (voir « Console de la plateforme » ci-dessus) |
| GET | `/api/v1/plateforme/utilisation?mois=6` | `ECOLE_GERER` : `UtilisationPlateforme` (voir « Console de la plateforme » ci-dessus) |
| GET | `/api/v1/ecoles/courante` | Authentifié (utilisateur d'une école) : code, nom, sigle, fuseau, double authentification, présence d'un logo, pour l'en-tête du client. Avec `PARAM_GERER`, aussi `nombreComptesActifs` |
| PATCH | `/api/v1/ecoles/courante` | `PARAM_GERER` : nom, sigle, fuseau, double authentification de l'école du jeton |
| PUT, DELETE | `/api/v1/ecoles/courante/logo` (multipart pour le dépôt) | `PARAM_GERER` |
| GET | `/api/v1/ecoles/courante/logo` | Authentifié (utilisateur de l'école) |

## 9. Dépendances

| Vers | Pour |
| --- | --- |
| M1 Sécurité | Créer le premier administrateur d'école (rôle prédéfini « Administrateur d'école », périmètre `ECOLE`) ; révoquer les sessions à la suspension ; nombre de comptes actifs |
| M8 Documents | Stocker le logo ; sigle et logo en tête des PV, des listes et des relevés ; volume des documents par école (console) |
| M7 Délibération | Nombre de délibérations par statut et par école (console) |
| M10 Notifications | Lien d'activation du premier administrateur (via M1) |
| M9 Audit | Création, modification, suspension, réactivation ; connexions réussies par mois et historique `ECOLE_*` (console) |

Appelé par : M1 (état de l'école et double authentification, à chaque connexion et dans A8), et tous les modules à travers `commun.isolation`.

## 10. Journal d'audit

`ECOLE_CREEE` (code, nom, sigle, fuseau, double authentification, métadonnées du logo), `ECOLE_MODIFIEE`, `ECOLE_SUSPENDUE`, `ECOLE_REACTIVEE` **[Proposition]**, avec le motif de suspension. `ECOLE_MODIFIEE` couvre aussi les réglages de l'administrateur d'école : ancienne et nouvelle valeur de chaque champ ; pour le logo, nom du fichier, type, taille et empreinte SHA-256, jamais son contenu.

## 11. Tests d'acceptation

- Création d'une école et de son premier administrateur : l'administrateur reçoit un lien d'activation.
- Code d'école en double : refus.
- Code `SJI_DLA` ou `API` à la création : refusé ; code `sji-dla` : enregistré `SJI-DLA`, adresse `sji-dla.delibera.space` (décision 0053).
- Ancien code `SJM_DLA` : `codeACorriger` vrai ; corrigé une fois en `SJM-DLA`, puis plus modifiable. Un code qui sert déjà d'adresse ne se corrige pas (`CODE_ECOLE_NON_MODIFIABLE`).
- Vitrine `GET /api/v1/vitrine/ecoles/{code}` sans jeton : nom, sigle et présence du logo d'une école active ; 404 pour un code inconnu ou une école suspendue.
- École suspendue : ses utilisateurs ne peuvent plus se connecter, et ses données restent intactes. Après réactivation, ils peuvent de nouveau se connecter.
- **Test d'isolation de référence** : avec deux écoles A et B, aucune donnée de B n'est visible depuis A, ni en recherche ni en chargement par identifiant. À reproduire pour chaque entité d'école des autres modules.
- L'administrateur de la plateforme ne lit aucune donnée académique : 403, ou résultat vide grâce au filtre.
- Un administrateur d'école reçoit 403 sur `/api/v1/ecoles`.
- Un administrateur d'école modifie le nom, le sigle, le fuseau et la double authentification de son école par `/api/v1/ecoles/courante`. Il reçoit 403 sur `/api/v1/ecoles/{id}` et ne peut changer ni le code ni le statut.
- Logo de plus de 1 Mo, ou d'un autre format que PNG, JPEG ou SVG : refusé, l'ancien logo reste en place. Un logo non carré est accepté, et réduit à 512 px s'il est plus grand. Un SVG qui contient un script est stocké sans le script.
- Double authentification activée : les sessions en cours restent ouvertes ; à la connexion suivante, le code est demandé, et un compte sans secret TOTP passe par l'enrôlement.
- Chaque réglage modifié laisse une entrée `ECOLE_MODIFIEE` avec l'avant et l'après.
- Création avec sigle et logo, puis création sans logo : les deux sont acceptées ; un sigle manquant est refusé (400).
- Suspension sans motif : refus (`MOTIF_OBLIGATOIRE`).
- `/api/v1/plateforme/utilisation` et `/api/v1/ecoles/{id}/fiche` ne renvoient aucune note, décision, motif ni identité d'étudiant ; un administrateur d'école y reçoit 403.

## 12. Questions ouvertes

1. La suspension d'une école doit-elle révoquer immédiatement les sessions en cours ? (Proposition : oui.)
2. Valeur par défaut du fuseau horaire pour SJI et SJM : `Africa/Douala` ?
3. Une école peut-elle être supprimée définitivement (fin de contrat) ? La loi n° 2024/017 peut imposer une durée de conservation ou une suppression des données.
