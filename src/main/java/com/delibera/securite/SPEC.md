# M1 – Sécurité et accès : spécifications

> **Sources** : cahier d'analyse v2.3 (§3.4 CU00, CU12, CU16 ; §3.5 ; §4.2.6 ; §5.1 à 5.3), cahier de conception (version en ligne de fin novembre 2026 : §2.2, §6.1.7, §6.1.8, algorithme A8), cahier des charges technique (BF16, BF20, BF21, BNF05, BNF13).
> **Maquettes Figma** : [Écrans – Authentification](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=92-5100) · [Connexion – règles de confidentialité](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=243-42698) · [Écrans – Gestion des utilisateurs](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=34-1155) · [Écrans – Barre supérieure et Mon compte](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=213-40275).
> **Prototype Figma** : [connexion et double authentification](https://www.figma.com/proto/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=92-5107&starting-point-node-id=92%3A5107).
> Ce fichier est la référence pour développer le module. Les éléments marqués **[Proposition]** ne figurent pas dans les cahiers : faites-les valider par l'équipe avant de les implémenter.

## 1. Rôle

Authentifier les utilisateurs, gérer leurs sessions et les comptes de chaque école, gérer les rôles, les permissions et les affectations sur un périmètre, et contrôler chaque requête (session, école, permission, périmètre, jury).

Paquetage : `com.delibera.securite`.

## 2. Exigences couvertes

| Code | Exigence |
| --- | --- |
| BF16 | Créer, désactiver et réactiver les comptes d'une école ; attribuer un ou plusieurs rôles, chacun avec un périmètre (école, cycle ou niveau) et une période. Un compte peut être rattaché à plusieurs écoles ; chaque rôle ne vaut que dans son école et une session travaille dans une seule école à la fois (décision 0044). |
| BF20 | Connexion par e-mail et mot de passe ; changement imposé à la première connexion ; réinitialisation par lien à usage unique ; déconnexion ; verrouillage après plusieurs échecs ; refus si compte désactivé ou école suspendue ; double authentification activable par école. |
| BF21 | Six rôles prédéfinis ; rôles personnalisés construits en combinant des permissions élémentaires. Membre et président du jury sont traités comme des qualités de jury, pas comme des rôles : il reste quatre rôles prédéfinis (section 3, *décidé le 04/12/2026*). |
| BNF05 | BCrypt ; mot de passe de 10 caractères au minimum ; verrouillage 15 min après 5 échecs consécutifs ; jeton JWT de 15 min, renouvelé tant que l'utilisateur est actif ; session fermée après 30 min d'inactivité ; HTTPS. **Toutes ces valeurs sont configurables.** |
| BNF13 | Session, école, permission et périmètre vérifiés côté serveur à chaque requête ; refus en 403 journalisé ; connexions réussies et échouées journalisées ; moindre privilège. |

## 3. Acteurs et permissions

| Cas | Acteur | Permission |
| --- | --- | --- |
| CU00 S'authentifier | Tout utilisateur | — (route publique) |
| CU18 Réinitialiser son mot de passe | Tout utilisateur | — (route publique) |
| CU12 Gérer les utilisateurs | Administrateur d'école | `UTILISATEUR_GERER` |
| CU16 Gérer les rôles et les permissions | Administrateur d'école | `ROLE_GERER` |

### Les 19 permissions (cahier d'analyse, §3.5, et décision 0009)

`ECOLE_GERER`, `REFERENTIEL_GERER`, `REGLE_GERER`, `PARAM_GERER`, `UTILISATEUR_GERER`, `ROLE_GERER`, `JURY_CONSTITUER`, `DONNEES_IMPORTER`, `NOTE_SAISIR`, `PREDELIB_LANCER`, `RATTRAPAGE_SAISIR`, `DOSSIER_CONSULTER`, `DOSSIER_STATUER`, `DELIB_VALIDER`, `PV_GENERER`, `RECLAMATION_TRAITER`, `REOUVERTURE_AUTORISER`, `STATS_CONSULTER`, `AUDIT_CONSULTER`.

### Les quatre rôles prédéfinis et leurs permissions

| Rôle | Permissions |
| --- | --- |
| Administrateur de la plateforme | `ECOLE_GERER`, `AUDIT_CONSULTER` (journal de la plateforme seulement, ajouté par V11 le 09/12/2026) |
| Administrateur d'école | `REFERENTIEL_GERER`, `PARAM_GERER`, `UTILISATEUR_GERER`, `ROLE_GERER`, `JURY_CONSTITUER`, `STATS_CONSULTER`, `AUDIT_CONSULTER` |
| Gestionnaire académique | `REGLE_GERER`, `DONNEES_IMPORTER`, `NOTE_SAISIR` (décision 0009, migration livrée avec M5), `PREDELIB_LANCER`, `RATTRAPAGE_SAISIR`, `DOSSIER_CONSULTER`, `PV_GENERER`, `RECLAMATION_TRAITER`, `STATS_CONSULTER` |
| Auditeur | `DOSSIER_CONSULTER`, `STATS_CONSULTER`, `AUDIT_CONSULTER` |

### Les qualités de jury (ce ne sont pas des rôles)

*(Décidé le 04/12/2026, `docs/decisions/0006-qualites-jury-et-email-unique.md`.)* Le cahier d'analyse (§3.5) range « Membre du jury » et « Président du jury » parmi six rôles prédéfinis. **Ce ne sont pas des rôles** : ni prédéfinis, ni affectables, ni duplicables. Ce sont les deux qualités d'un `MembreJury` (M7). L'énumération `QualiteJury` et ses permissions sont dans M1 (`securite.domaine`, décision 0020), données par la composition du jury d'une délibération (CU17), comme le disent les maquettes Figma (« Membre et président du jury ne sont pas des rôles »).

| Qualité | Permissions, sur la seule délibération du jury |
| --- | --- |
| `MEMBRE` | `DOSSIER_CONSULTER`, `DOSSIER_STATUER` |
| `PRESIDENT` | `DOSSIER_CONSULTER`, `DOSSIER_STATUER`, `DELIB_VALIDER`, `PV_GENERER`, `REOUVERTURE_AUTORISER`, `STATS_CONSULTER` |

- Ces deux listes sont celles de la matrice du cahier d'analyse (§3.5). Elles sont fixes : elles ne se paramètrent pas et ne figurent pas dans la table des rôles. A8 les applique par `permissionsJury` (section 8).
- Les droits de jury ne valent **que pour la délibération** où l'utilisateur est désigné (CU17, module M7). Ils ne s'obtiennent jamais par une affectation de rôle.
- Un compte sans rôle peut être désigné dans un jury : il n'a alors de droits que sur cette délibération.
- Les rôles prédéfinis n'appartiennent à aucune école et sont en lecture seule. Ils peuvent être dupliqués pour créer une variante.
- Une école peut créer des rôles personnalisés en combinant les permissions, **sauf `ECOLE_GERER`**, qui n'est jamais proposée à une école.
- `PARAM_GERER` couvre aussi les réglages de **son** école : nom, sigle, logo, fuseau horaire, double authentification (M2) **[Proposition]**. Le code et le statut de l'école restent à `ECOLE_GERER`.
- Un compte sans école est un administrateur de la plateforme : il n'accède à aucune note ni décision. Il consulte le journal d'audit de la plateforme (entrées sans école : écoles créées, suspendues, connexions à la console), jamais celui d'une école *(décidé le 09/12/2026)*.
- Les permissions et les rôles prédéfinis sont créés par une migration Flyway de données.

## 4. Cas d'utilisation

### CU00 – S'authentifier

- **Préconditions** : le compte existe et est actif ; son école n'est pas suspendue.
- **Scénario principal** :
  1. L'utilisateur saisit son e-mail et son mot de passe.
  2. Le système vérifie le compte et l'empreinte du mot de passe.
  3. Il charge les rôles avec leurs périmètres, et les jurys où l'utilisateur est désigné.
  4. Il ouvre la session (jeton d'accès de 15 min, renouvelé tant que l'utilisateur est actif) et remet à zéro le compteur d'échecs. Quand la double authentification est exigée, cette remise à zéro n'a lieu qu'après un code TOTP valide : un mot de passe correct ne l'efface pas *(validé le 04/12/2026, reporté dans le cahier)*.
  5. Il journalise la connexion réussie.
  6. À la première connexion, il impose le changement du mot de passe.
- **Étapes intermédiaires et jeton d'étape** *(décidé le 04/12/2026, écart avec le cahier de conception : `docs/decisions/0001-jeton-etape-connexion.md`)* :
  - Quand le mot de passe est correct mais qu'une étape reste à franchir, le système n'ouvre pas la session. Il renvoie l'étape attendue et un **jeton d'étape** (voir section 6), avec l'identité de la personne (prénom, nom, e-mail, nom et sigle de l'école) et, pour `CODE_TOTP`, le nombre de tentatives restantes. Ces informations ne sont données qu'après la vérification du mot de passe.
  - L'étape suivante est recalculée à chaque appel à partir de l'état du compte, dans cet ordre :
    1. `CODE_TOTP` : le compte a un secret TOTP ; sinon `CODE_EMAIL`, un code à 6 chiffres envoyé par e-mail, valable 5 min *(décision 0038 : le second facteur dépend du compte, plus de l'école)* ;
    2. `CHANGEMENT_MOT_DE_PASSE` : `doitChangerMotDePasse` est vrai ;
    3. `ENROLEMENT_TOTP` : l'école exige la double authentification et le compte n'a pas encore de secret ;
    4. sinon, la session s'ouvre.
  - Le code TOTP passe avant le changement de mot de passe : un compte qui a déjà un secret ne change jamais son mot de passe sans avoir prouvé la possession de son application.
  - L'activation d'un compte (CU12) suit le même parcours : le lien d'activation définit le mot de passe, puis renvoie l'étape suivante (en général `ENROLEMENT_TOTP`) ou ouvre la session. C'est l'assistant « Première connexion » des maquettes (mot de passe, vérification, vos accès) ; « Vos accès » affiche `GET /api/v1/moi` une fois la session ouverte.
- **Scénarios alternatifs** :
  - Identifiants invalides : message **neutre**, échec compté ; au 5e échec consécutif, compte verrouillé 15 min. La tentative est journalisée.
  - Code TOTP faux : échec compté **dans le même compteur** que les mots de passe faux. Un mot de passe faux puis quatre codes faux verrouillent donc le compte *(validé le 04/12/2026, reporté dans le cahier)*.
  - Compte verrouillé, désactivé ou école suspendue : connexion refusée. Pour un compte désactivé ou une école suspendue, la raison n'est donnée **qu'après vérification du mot de passe** (ou de l'identité Google) : 403 `COMPTE_DESACTIVE` ou `ECOLE_SUSPENDUE`, sans le motif de la suspension. Avec un mot de passe faux, la réponse reste neutre : personne ne peut connaître l'état d'un compte ou d'une école en tapant une adresse **[Proposition]**.
  - **Aucune réponse ne révèle un compte avant la vérification du mot de passe** (décidé le 04/12/2026) : adresse inconnue, mot de passe faux, compte non activé et compte verrouillé reçoivent la même réponse neutre, sans nombre de tentatives restantes. Pendant un verrouillage, le mot de passe n'est pas vérifié et la réponse reste neutre, même avec le bon mot de passe : sinon on pourrait continuer à tester des mots de passe. E-mail et mot de passe sont envoyés ensemble ; aucune route ne dit si une adresse a un compte.
  - Au 5e échec, le titulaire du compte reçoit un e-mail « Compte verrouillé » (heure de fin du verrouillage, lien vers « Mot de passe oublié ») *(validé le 04/12/2026, reporté dans le cahier)*.
  - Une fois le mot de passe vérifié, `/auth/code` peut être explicite : `CODE_INVALIDE` (422) avec `tentativesRestantes`, puis `COMPTE_VERROUILLE` (423) avec `verrouilleJusqua` au 5e échec **[Proposition]**.
  - Double authentification exigée par l'école : un code TOTP à 6 chiffres est demandé avant l'ouverture de la session, avec le jeton d'étape. Application perdue : réinitialisation par l'administrateur de l'école (CU12).
  - Mot de passe oublié : CU18.
- **Postcondition** : session ouverte ; le client n'affiche que les cas permis ; connexion journalisée.

### CU18 – Réinitialiser son mot de passe (extension de CU00)

- L'utilisateur demande la réinitialisation avec son e-mail. Le système envoie un **lien à usage unique valable 30 min** (module M10).
- La réponse est la même que l'adresse existe ou non, pour ne pas révéler les comptes.
- Compte non activé : la demande envoie un nouveau lien d'activation (72 h) au lieu d'un lien de réinitialisation, avec la même réponse *(validé le 04/12/2026, reporté dans le cahier)*.
- L'utilisateur choisit un nouveau mot de passe, conforme à la politique de mot de passe (section 6). Le jeton est consommé, et les sessions ouvertes sont révoquées. **[Proposition]**
- La réinitialisation ne lève pas un verrouillage en cours : le compte reste verrouillé jusqu'à la fin des 15 minutes. Seul l'administrateur peut le déverrouiller plus tôt (CU12) *(validé le 04/12/2026, reporté dans le cahier)*.

### CU12 – Gérer les utilisateurs

- **Scénario principal** :
  1. L'administrateur saisit le nom, le prénom et l'e-mail. Le compte est créé dans **son** école.
  2. Il attribue un ou plusieurs rôles, chacun avec un type de périmètre (`ECOLE`, `CYCLE` ou `NIVEAU`), le périmètre visé et une période de validité.
  3. Le système envoie un **lien d'activation valable 72 h**. L'utilisateur définit son mot de passe avec ce lien.
  4. Le système journalise l'opération.
- **Scénarios alternatifs** :
  - E-mail déjà utilisé : refus (`EMAIL_DEJA_UTILISE`).
  - Retrait d'un rôle ou désactivation du compte : effet **immédiat**. Les sessions ouvertes sont révoquées, et l'historique des actions du compte est conservé.
  - Le périmètre doit appartenir à l'école de l'administrateur.
  - Compte verrouillé : l'administrateur peut le déverrouiller avant la fin des 15 minutes. `nbEchecs` est remis à 0, `verrouilleJusqua` est effacé **[Proposition]**.
  - Perte de l'application d'authentification : après avoir vérifié l'identité de la personne (en personne ou par téléphone), l'administrateur réinitialise sa double authentification. Le secret TOTP est effacé et les sessions ouvertes sont révoquées ; à la connexion suivante, l'utilisateur enregistre une nouvelle application (QR code) *(validé le 04/12/2026, reporté dans le cahier)*.
  - Compte en attente d'activation : l'administrateur renvoie le lien. Un nouveau jeton de 72 h est émis et les jetons d'activation précédents ne sont plus valides **[Proposition]**.
  - Écrans : Figma, section « Écrans – Gestion des utilisateurs » (menu d'actions, fiche, confirmations).

### Gérer son compte [Proposition]

Écran « Mon compte », ouvert depuis le menu de l'utilisateur dans la barre supérieure (Figma, section « Écrans – Barre supérieure et Mon compte »).

- **Préconditions** : l'utilisateur est connecté.
- **Scénario principal** : il consulte ses informations (nom, e-mail, école, date de création du compte), ses rôles avec leur périmètre et ses jurys en cours. Ces informations sont en lecture seule : nom et e-mail se corrigent par l'administrateur (CU12).
- **Actions** :
  - Changer son mot de passe : mot de passe actuel, puis nouveau (mêmes règles qu'à l'activation). Les **autres** sessions sont révoquées ; la session courante reste ouverte.
  - Changer d'application d'authentification (nouveau téléphone) : saisir un code de l'application actuelle, scanner un nouveau QR code, puis confirmer avec un code de la nouvelle application. L'ancien secret reste valable jusqu'à la confirmation. Sans accès à l'application, c'est la réinitialisation par l'administrateur (CU12).
  - Voir ses sessions ouvertes (appareil, adresse IP, ouverture, dernière activité) et en fermer une, ou fermer toutes les autres.
- **Scénarios alternatifs** : mot de passe actuel faux (`MOT_DE_PASSE_ACTUEL_INCORRECT`, l'échec compte dans les 5 échecs du verrouillage) ; code TOTP faux (`CODE_INVALIDE`).

### CU16 – Gérer les rôles et les permissions

- **Scénario principal** : l'administrateur consulte la matrice des rôles et des permissions, crée un rôle personnalisé (code, libellé), coche les permissions et enregistre.
- **Scénarios alternatifs** :
  - Rôles prédéfinis : en lecture seule, mais duplicables.
  - Rôle encore attribué : sa suppression est refusée.
  - Code déjà utilisé, ou permission `ECOLE_GERER` : refus.
- **Postcondition** : les comptes qui portent le rôle en bénéficient **dès leur requête suivante**. Les permissions se relisent donc à chaque requête, et non depuis le jeton.

### Amorçage : premier administrateur de la plateforme

*(Décidé le 04/12/2026, `docs/decisions/0003-amorcage-administrateur-plateforme.md`.)* Aucun cas d'utilisation ne crée l'administrateur de la plateforme : CU15 crée les administrateurs d'école, et il faut déjà être administrateur de la plateforme pour y accéder. L'API le crée donc elle-même au démarrage.

- **Variables** (propriétés `delibera.amorcage.*`) : `DELIBERA_ADMIN_EMAIL`, `DELIBERA_ADMIN_PRENOM`, `DELIBERA_ADMIN_NOM`. Aucun mot de passe dans l'environnement.
- **Au démarrage**, après les migrations Flyway :
  1. S'il existe déjà un administrateur de la plateforme (compte sans école qui porte le rôle prédéfini « Administrateur de la plateforme »), les variables sont ignorées, même si l'e-mail diffère.
  2. Sinon, si `DELIBERA_ADMIN_EMAIL` est définie, l'API crée le compte : sans école, en attente d'activation, avec le rôle prédéfini « Administrateur de la plateforme » (périmètre `ECOLE`, `perimetreId` nul, à partir du jour même, sans fin). Elle envoie un lien d'activation de 72 h par M10, comme en CU12, et journalise `COMPTE_CREE` avec le système pour auteur.
  3. Sinon, l'API démarre et journalise un avertissement (« aucun administrateur de la plateforme »), sans donnée personnelle.
- **Lien perdu** (SMTP indisponible, lien expiré) : tant que le compte amorcé n'est pas activé, chaque démarrage sans lien d'activation valide en émet un nouveau. Une fois le compte activé, « Mot de passe oublié » (CU18) s'applique comme pour tout compte.
- **E-mail invalide ou déjà utilisé par un compte d'école** : aucun compte n'est créé ; l'erreur est journalisée sans l'adresse, et l'API démarre quand même.
- Le lien et le jeton ne sont jamais écrits dans les journaux (M10).
- En développement, les mêmes variables servent : le lien arrive dans Mailpit.
- En production, les variables sont fournies par l'instance (fichier `/etc/delibera-api/delibera-api.env`, créé par Terraform, dépôt `infra`) et documentées dans `.env.example`.
- **Pas d'application d'authentification exigée** pour l'administrateur de la plateforme : il n'a pas d'école, donc pas de réglage `Ecole.doubleAuthentification`. Depuis la décision 0038, il reçoit le code par e-mail, ou utilise l'application qu'il a activée dans « Mon compte ».
- **Question ouverte** : comment créer un **deuxième** administrateur de la plateforme (remplacement, absence) ? Aucun cas d'utilisation ne le prévoit, et l'amorçage ne joue qu'une fois.

## 5. Modèle de données

Toutes ces entités héritent de `EntiteBase` (et non de `EntiteEcole`), car leur école est facultative. **Le filtre d'isolation ne s'applique donc pas automatiquement** : chaque requête sur ces tables filtre l'école explicitement.

### Utilisateur

| Attribut | Type | Règle |
| --- | --- | --- |
| `email` | `String` | **Unique sur toute la plateforme**, toutes écoles confondues, car l'e-mail sert d'identifiant de connexion *(décidé le 04/12/2026)*. Comparé sans tenir compte de la casse : enregistré en minuscules, contrainte `unique (lower(email))` |
| `nom`, `prenom` | `String` | Obligatoires |
| `motDePasseHache` | `String` | Empreinte BCrypt ; nul tant que le compte n'est pas activé |
| `actif` | `boolean` | |
| `doitChangerMotDePasse` | `boolean` | |
| `nbEchecs` | `int` | Échecs consécutifs |
| `verrouilleJusqua` | `LocalDateTime` | Nul si non verrouillé |
| `derniereConnexion` | `LocalDateTime` | |
| `secretTotpChiffre` | `String` | Chiffré en AES-256-GCM, avec une clé hors de la base |
| `secretTotpEnAttenteChiffre` | `String` | Secret généré pendant un enrôlement ou un changement d'application, chiffré de la même façon. Il ne remplace `secretTotpChiffre` qu'après la confirmation par un code valide ; d'ici là, l'ancien secret reste seul accepté à la connexion *(décidé le 04/12/2026)* |
| `totpEnregistreLe` | `LocalDateTime` | Date d'enregistrement de l'application d'authentification ; nulle sans secret **[Proposition]** |
| `motDePasseModifieLe` | `LocalDateTime` | Affichée dans « Mon compte » **[Proposition]** |

Méthodes :
- `estVerrouille(LocalDateTime maintenant) : boolean`
- `enregistrerEchec(int maxEchecs, Duration duree) : void`
- `reinitialiserEchecs() : void`
- `changerMotDePasse(String empreinte) : void`
- `deverrouiller() : void` **[Proposition]**
- `reinitialiserDoubleAuthentification() : void` (efface le secret TOTP) **[Proposition]**

Associations : appartenir à une `Ecole` (0..1) ; bénéficier de `AffectationRole` (composition, 0..*) ; recevoir des `JetonUtilisateur` (composition) ; ouvrir des `SessionUtilisateur` (composition) ; être désigné dans des `MembreJury` (M7) ; déclencher des `JournalAudit` (M9).

### Role

| Attribut | Type | Règle |
| --- | --- | --- |
| `code` | `String` | Unique dans l'école (ou parmi les rôles prédéfinis) |
| `libelle` | `String` | |
| `predefini` | `boolean` | Un rôle prédéfini n'a pas d'école et ne se modifie pas |

Méthodes : `accorder(Permission p)`, `retirer(Permission p)`, `dupliquer(String code) : Role`.

Associations : personnaliser (`Ecole` 0..1) ; accorder (`Permission` 1..*) ; attribuer (`AffectationRole` 0..*).

### Permission

| Attribut | Type | Règle |
| --- | --- | --- |
| `code` | `String` | Unique sur la plateforme (les 18 codes ci-dessus) |
| `libelle` | `String` | |
| `module` | `String` | Module concerné (M1 à M10) |

### AffectationRole

| Attribut | Type | Règle |
| --- | --- | --- |
| `typePerimetre` | `TypePerimetre` | `ECOLE`, `CYCLE` ou `NIVEAU` |
| `perimetreId` | `Long` | Identifiant du cycle ou du niveau ; nul pour `ECOLE`. Pas de clé étrangère, puisque la colonne vise l'une ou l'autre table : le service vérifie, par M3, que le cycle ou le niveau existe dans l'école de l'administrateur *(décidé le 04/12/2026)* |
| `dateDebut` | `LocalDate` | |
| `dateFin` | `LocalDate` | Facultative |

Méthodes : `estValide(LocalDate jour) : boolean`, `couvre(Cible cible) : boolean` (voir A8).

### JetonUtilisateur

| Attribut | Type | Règle |
| --- | --- | --- |
| `type` | `TypeJeton` | `ACTIVATION` (72 h), `REINITIALISATION` (30 min) ou `ETAPE_CONNEXION` (5 min, *décidé le 04/12/2026*) |
| `empreinte` | `String` | SHA-256 du jeton ; le jeton en clair n'est jamais stocké |
| `expireLe` | `LocalDateTime` | |
| `utilise` | `boolean` | Usage unique |
| `etape` | `EtapeConnexion` | Pour un jeton `ETAPE_CONNEXION` seulement : l'étape qu'il ouvre. Chaque route n'accepte que le jeton de son étape, et une étape franchie n'est jamais redemandée dans le même parcours *(décidé le 05/12/2026, migration V6)* |

Méthodes : `estValide(LocalDateTime maintenant) : boolean`, `consommer() : void`.

### SessionUtilisateur

| Attribut | Type | Règle |
| --- | --- | --- |
| `empreinteJetonRenouvellement` | `String` | SHA-256 du jeton de renouvellement en cours |
| `empreinteJetonPrecedent` | `String` | SHA-256 du jeton remplacé au dernier renouvellement, pour détecter son réemploi *(décidé le 04/12/2026)* |
| `renouveleeLe` | `LocalDateTime` | Date du dernier renouvellement *(décidé le 04/12/2026)* |
| `ouverteLe` | `LocalDateTime` | |
| `derniereActivite` | `LocalDateTime` | |
| `adresseIP` | `String` | |
| `appareil` | `String` | Navigateur et système, lus dans l'en-tête `User-Agent`, pour « Mon compte » **[Proposition]** |
| `revoquee` | `boolean` | |
| `canal` | `CanalSession` | `WEB` ou `MOBILE`, posé à l'ouverture, jamais modifié ; affiché dans « Mon compte » *(décidé le 09/12/2026, décision 0008)* |

Méthodes : `estActive(LocalDateTime maintenant, Duration inactiviteMax, Duration dureeMax) : boolean`, `renouveler(String nouvelleEmpreinte, LocalDateTime maintenant) : void`, `revoquer() : void`.

Le jeton d'accès JWT (15 min) n'est pas stocké. La session dure tant qu'elle n'est pas révoquée, que l'inactivité reste sous 30 min et qu'elle a moins de 12 h (`ouverteLe`).

### Objet de valeur Cible

`record Cible(Long ecoleId, Long cycleId, Long niveauId, Long deliberationId)`. Il décrit l'objet visé par une requête ; il sert à A8.

### Énumérations

| Énumération | Valeurs |
| --- | --- |
| `TypePerimetre` | `ECOLE`, `CYCLE`, `NIVEAU` |
| `TypeJeton` | `ACTIVATION`, `REINITIALISATION`, `ETAPE_CONNEXION` |
| `EtapeConnexion` | `CODE_TOTP`, `CODE_EMAIL` *(décision 0038)*, `CHANGEMENT_MOT_DE_PASSE`, `ENROLEMENT_TOTP` *(décidé le 04/12/2026)* |
| `CanalSession` | `WEB`, `MOBILE` *(décidé le 09/12/2026, décision 0008)* |

## 6. Règles techniques

- **Mots de passe** : BCrypt. Message d'erreur de connexion neutre (ne pas dire si l'e-mail existe).
- **Politique de mot de passe** *(décidé le 04/12/2026, d'après les maquettes Figma « Nouveau mot de passe » et « Première connexion – mot de passe »)* :
  - Elle s'applique partout où un mot de passe est choisi : activation (CU12), changement imposé (`/auth/mot-de-passe-initial`), réinitialisation (CU18) et « Mon compte ».
  - Règles, toutes vérifiées par le serveur :

    | Règle | Code | Valeur par défaut |
    | --- | --- | --- |
    | Longueur minimale | `LONGUEUR_MIN` | 10 caractères |
    | Longueur maximale | `LONGUEUR_MAX` | 64 caractères et 72 octets en UTF-8 (BCrypt ignore ce qui dépasse 72 octets) |
    | Au moins une majuscule | `MAJUSCULE` | |
    | Au moins une minuscule | `MINUSCULE` | |
    | Au moins un chiffre | `CHIFFRE` | |
    | Différent du mot de passe actuel | `IDENTIQUE_ACTUEL` | Comparé à l'empreinte BCrypt actuelle ; sans objet à l'activation |
    | Ne contient ni le nom, ni le prénom, ni un morceau de l'e-mail | `CONTIENT_IDENTITE` | Morceaux de l'e-mail : la partie avant « @ », coupée sur `.`, `_`, `-` et `+` (`p.mbida` donne `p` et `mbida`). Sans tenir compte de la casse ni des accents ; seuls les noms et morceaux d'au moins 3 caractères sont recherchés |

  - Les valeurs sont configurables (BNF05) : `delibera.securite.mot-de-passe.longueur-min`, `longueur-max`, `majuscule`, `minuscule`, `chiffre`.
  - Pas d'historique des anciens mots de passe : seul le mot de passe actuel est interdit.
  - Refus : 422 `MOT_DE_PASSE_NON_CONFORME`, avec la liste `reglesNonRespectees` (codes ci-dessus), pour que le client coche les règles comme sur les maquettes.
  - L'indicateur de robustesse (« Faible », « Moyen », « Robuste ») est calculé **par le client seulement** : c'est une aide visuelle, l'API ne vérifie que les règles ci-dessus.
  - La confirmation du mot de passe (deuxième saisie) est vérifiée par le client ; l'API ne reçoit qu'un mot de passe.
- **Jeton d'accès JWT** (HS256, secret `DELIBERA_JWT_SECRET`), valable 15 min. Revendications :
  - `sub` : identifiant de l'utilisateur ;
  - `ecole` : identifiant de l'école, absent pour l'administrateur de la plateforme. Déjà lue par `ContexteEcoleFilter` ;
  - `sid` : identifiant de la session, pour vérifier la révocation et l'inactivité **[Proposition]**.
- **Jeton de renouvellement** *(décidé le 04/12/2026, `docs/decisions/0004-jeton-renouvellement-cookie.md`)* : aléatoire (256 bits), stocké sous forme d'empreinte SHA-256.
  - **Transport** : uniquement dans un cookie `delibera_renouvellement`, `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/v1/auth`. Il n'apparaît jamais dans le corps d'une réponse : le JavaScript du client ne peut pas le lire.
  - Le cookie est posé à chaque ouverture de session (connexion sans étape, dernière étape franchie, activation) et à chaque renouvellement ; il est effacé (`Max-Age=0`) à la déconnexion et à tout refus de renouvellement, sauf `RENOUVELLEMENT_CONCURRENT` : l'autre onglet vient de poser le bon cookie, l'effacer forcerait une reconnexion *(décidé le 05/12/2026)*.
  - **Jeton d'accès** : renvoyé dans le corps (`JetonsSession` : `jetonAcces`, `expireDans`). Le client le garde **en mémoire seulement**, jamais dans `localStorage` ni `sessionStorage`. Après un rechargement de page, il appelle `/auth/renouvellement` : le cookie suffit, sans nouvelle connexion.
  - **Rotation avec détection de réemploi** : chaque renouvellement émet un nouveau jeton ; l'empreinte de l'ancien passe dans `empreinteJetonPrecedent`. Si ce jeton précédent est présenté de nouveau plus de 10 s après le renouvellement, c'est le signe d'un vol : la session est révoquée, l'événement est journalisé (`REEMPLOI_JETON_RENOUVELLEMENT`) et la réponse est 401 `SESSION_REVOQUEE`. Dans les 10 s, il s'agit de deux onglets qui renouvellent en même temps : 401 `RENOUVELLEMENT_CONCURRENT`, sans révocation ; le client réessaie, et le navigateur envoie alors le cookie à jour. Délai configurable (`delibera.securite.delai-renouvellement-concurrent`).
  - **Durée maximale d'une session : 12 h** depuis son ouverture (`delibera.securite.duree-max-session`), en plus de la fermeture après 30 min d'inactivité. Au-delà, il faut se reconnecter (avec le code TOTP si l'école l'exige). Un jeton d'accès n'est jamais valable au-delà de la fin de sa session. Cette règle répond à la question ouverte n° 3.
  - **Refus** (`/auth/renouvellement` et toute requête dont la session n'est plus active) : 401 `SESSION_EXPIREE` (inactivité ou durée maximale ; le client affiche la fenêtre « Session expirée » des maquettes), 401 `SESSION_REVOQUEE` (déconnexion, désactivation, retrait de rôle, réemploi), 401 `RENOUVELLEMENT_CONCURRENT`.
  - **Protection contre les requêtes forgées** : seules `/auth/renouvellement` et `/auth/deconnexion` lisent le cookie. En plus de `SameSite=Strict`, elles refusent (403) toute requête dont l'en-tête `Origin` n'est pas dans `delibera.securite.origines-autorisees`.
  - **CORS** : `allowCredentials` est activé pour les origines autorisées (liste explicite, jamais `*`), et le client envoie ses requêtes vers `/api/v1/auth/**` avec `credentials: "include"`. C'est une modification de `SecuriteConfig`, validée avec cette décision.
  - En développement, le client (`http://localhost:5173`) et l'API (`http://localhost:8080`) sont sur le même site, et les navigateurs acceptent les cookies `Secure` sur `localhost`. En production, Nginx sert le client et l'API sous le même domaine.
  - **Client mobile** *(décidé le 09/12/2026, `docs/decisions/0008-authentification-mobile.md`)* : les routes `/api/v1/auth/mobile/*` renvoient le jeton de renouvellement dans le corps (`jetonRenouvellement`, `sessionExpireDans`) et le reçoivent dans le corps pour `renouvellement` et `deconnexion`. Elles ne lisent ni ne posent de cookie et ne vérifient pas l'en-tête `Origin`. Rotation, détection de réemploi, 30 min d'inactivité, 12 h au plus et codes d'erreur sont ceux du web ; un corps sans jeton donne 401 `SESSION_EXPIREE`. La session est ouverte avec le canal `MOBILE`, et le détail des entrées de connexion du journal le précise. L'application garde le jeton dans `expo-secure-store` et le jeton d'accès en mémoire.
- **Jeton d'étape** *(décidé le 04/12/2026)* : prouve qu'une personne a franchi la première étape (mot de passe vérifié, ou lien d'activation utilisé) sans lui ouvrir de session.
  - Jeton **opaque**, et non JWT : aléa de 256 bits ; seule son empreinte SHA-256 est stockée, dans `JetonUtilisateur` (type `ETAPE_CONNEXION`). Il ne peut donc pas servir de jeton d'accès.
  - Valable **5 min**, configurable (`delibera.securite.duree-jeton-etape`).
  - **Un seul jeton d'étape actif par compte** : une nouvelle connexion ou une nouvelle activation annule le précédent.
  - **Consommé à l'ouverture de la session**, **révoqué** quand le compte se verrouille.
  - Envoyé dans le corps de la requête (`jetonEtape`), jamais dans l'en-tête `Authorization`.
  - Le client ne désigne jamais le compte visé : il est retrouvé à partir du jeton.
  - Jeton absent, inconnu, expiré, consommé ou révoqué : 401 `JETON_ETAPE_INVALIDE` ; le client revient à l'écran de connexion.
  - Les codes TOTP faux restent comptés dans `nbEchecs` (CU00).
- **Verrouillage** : `nbEchecs` atteint 5 → `verrouilleJusqua` = maintenant + 15 min. Valeurs lues depuis la configuration (`delibera.securite.*`).
- **Double authentification** : TOTP selon la RFC 6238, 6 chiffres, enrôlement par QR code. Exigée quand `Ecole.doubleAuthentification` est vrai ; jamais pour l'administrateur de la plateforme, qui n'a pas d'école *(décidé le 04/12/2026)*. Quand l'école l'active, les sessions en cours ne sont pas révoquées ; à sa connexion suivante, un compte sans secret TOTP passe d'abord par l'enrôlement **[Proposition]**.
- **Révocation immédiate** : désactiver un compte, ou retirer un rôle, révoque ses sessions.
- **Permissions relues à chaque requête** : un changement de rôle s'applique dès la requête suivante.
- **Méthodes de service** : chaque méthode exposée porte `@PreAuthorize` avec son code de permission, et `ControleAccesService.verifier` applique A8 quand un périmètre ou un jury est en jeu.

## 7. Interfaces de service (cahier de conception, §6.1.8)

```java
public interface AuthService {
    ResultatConnexion connecter(String email, String motDePasse, String adresseIP);
    ResultatConnexion verifierCode(String jetonEtape, String codeTotp);
    ResultatConnexion changerMotDePasseInitial(String jetonEtape, String nouveauMotDePasse);
    EnrolementTotp demarrerEnrolement(String jetonEtape);
    ResultatConnexion confirmerEnrolement(String jetonEtape, String codeTotp);
    JetonsSession renouveler(String jetonRenouvellement);
    void deconnecter(Long sessionId);
    void demanderReinitialisation(String email);
    void reinitialiser(String jeton, String nouveauMotDePasse);
}

public interface ControleAccesService {
    void verifier(Utilisateur utilisateur, String permission, Cible cible); // AccesRefuseException -> 403
}
```

`ResultatConnexion`, `JetonsSession` et `EnrolementTotp` sont des `record`. `ResultatConnexion` indique si un code TOTP est attendu ou si le mot de passe doit être changé.

**Écart avec le cahier de conception** *(décidé le 04/12/2026, `docs/decisions/0001-jeton-etape-connexion.md`)* :
- Le cahier prévoit `verifierCode(Long utilisateurId, String codeTotp)`. Avec cette signature, le client désignerait lui-même le compte visé. `verifierCode` reçoit donc le **jeton d'étape** à la place de l'identifiant.
- `changerMotDePasseInitial`, `demarrerEnrolement` et `confirmerEnrolement` sont ajoutées pour les étapes `CHANGEMENT_MOT_DE_PASSE` et `ENROLEMENT_TOTP`.
- `ResultatConnexion` contient soit les jetons de la session ouverte (`JetonsSession`), soit l'étape attendue (`EtapeConnexion`), le jeton d'étape, sa durée de validité, l'identité de la personne et, pour `CODE_TOTP`, `tentativesRestantes`.
- `EnrolementTotp` contient le secret en base32 (pour la saisie manuelle) et l'URI `otpauth://` : le client dessine lui-même le QR code. Le secret est rangé dans `secretTotpEnAttenteChiffre` jusqu'à la confirmation.
- `UtilisateurService.activer(jeton, motDePasse)` renvoie aussi un `ResultatConnexion`.

**[Proposition]** Services à ajouter pour CU12 et CU16 (signatures à valider) :
- `UtilisateurService` : `creer`, `modifier`, `desactiver`, `reactiver`, `affecterRole`, `retirerAffectation`, `activer(jeton, motDePasse)`, `changerMotDePasse`, `deverrouiller`, `reinitialiserDoubleAuthentification`, `renvoyerLienActivation`, `fiche` ;
- `MonCompteService` : `lire`, `changerMotDePasse(ancien, nouveau)` (révoque les autres sessions), `demarrerChangementApplication(codeActuel) : EnrolementTotp`, `confirmerChangementApplication(code)`, `listerSessions`, `fermerSession(sessionId)`, `fermerAutresSessions` ;
- `RoleService` : `creer`, `modifier`, `dupliquer`, `supprimer`, `listerPermissions`.

## 8. Algorithme A8 – Contrôle d'accès d'une requête

```text
FONCTION controler(requete, permission, cible)
  jeton <- en-tete Authorization de la requete
  SI jeton absent, mal signe ou expire (15 min) ALORS REFUSER 401
  session <- session du jeton
  SI session revoquee OU inactivite > 30 min OU duree > 12 h ALORS REFUSER 401
  u <- utilisateur de la session
  SI NON u.actif OU (u.ecole != NUL ET NON u.ecole.estActive()) ALORS REFUSER 401
  SI u.ecole = NUL ET permission != ECOLE_GERER
     ET NON (permission = AUDIT_CONSULTER ET cible.ecole = NUL) ALORS REFUSER 403   // la plateforme ne voit aucune note
  SI u.ecole != NUL ET cible.ecole != u.ecole ALORS REFUSER 403          // isolation des ecoles (BNF12)
  activer le filtre ecole_id = u.ecole pour toute la requete
  POUR CHAQUE affectation a de u valide aujourd'hui FAIRE
    SI permission DANS a.role.permissions ET a.couvre(cible) ALORS AUTORISER
  FIN POUR
  SI cible.deliberation != NUL ET u est membre du jury de cible.deliberation ALORS
    SI permission DANS permissionsJury(qualite de u dans ce jury) ALORS AUTORISER
  FIN SI
  journaliser("REFUS_ACCES", u, permission, cible) ; REFUSER 403
FIN

FONCTION couvre(a, cible)                                                // AffectationRole.couvre
  SELON a.typePerimetre
    ECOLE  : RETOURNER VRAI
    CYCLE  : RETOURNER cible.cycle = a.perimetreId
    NIVEAU : RETOURNER cible.niveau = a.perimetreId
FIN
```

- `permissionsJury(MEMBRE)` = `DOSSIER_CONSULTER`, `DOSSIER_STATUER`.
- `permissionsJury(PRESIDENT)` = celles du membre, plus `DELIB_VALIDER`, `PV_GENERER`, `REOUVERTURE_AUTORISER` et `STATS_CONSULTER` (matrice du cahier d'analyse, §3.5 ; *décidé le 04/12/2026*, voir section 3).
- Ces droits ne valent que pour la délibération du jury.
- Implémentation (décision 0020) : `QualiteJury.accorde(permission)` ; M7 implémente le port `AppartenanceJury` (qualité d'un utilisateur dans le jury d'une délibération), M1 ne dépend pas de M7. Si `REFUS_ACCES` ne peut pas être écrit, le refus reste 403.
- Le refus est journalisé **même si la transaction est annulée** : journal dans une transaction séparée (`REQUIRES_NEW`) **[Proposition]**.

## 9. API REST [Proposition]

| Verbe | Route | Permission | Cas |
| --- | --- | --- | --- |
| POST | `/api/v1/auth/connexion` | publique | CU00 |
| POST | `/api/v1/auth/code` | publique (jeton d'étape) | CU00, étapes `CODE_TOTP` et `CODE_EMAIL` *(décision 0038)* |
| POST | `/api/v1/auth/code/renvoi` | publique (jeton d'étape) | CU00, étape `CODE_EMAIL` : nouveau code, après 45 s *(décision 0038)* |
| POST | `/api/v1/auth/mot-de-passe-initial` | publique (jeton d'étape) | CU00, étape `CHANGEMENT_MOT_DE_PASSE` *(décidé le 04/12/2026)* |
| POST | `/api/v1/auth/enrolement` | publique (jeton d'étape) | CU00, étape `ENROLEMENT_TOTP` : renvoie le secret et l'URI `otpauth://` *(décidé le 04/12/2026)* |
| POST | `/api/v1/auth/enrolement/confirmation` | publique (jeton d'étape) | CU00, étape `ENROLEMENT_TOTP` : code de la nouvelle application *(décidé le 04/12/2026)* |
| POST | `/api/v1/auth/renouvellement` | publique (cookie de renouvellement, origine vérifiée) | CU00 ; renvoie un nouveau jeton d'accès et pose un nouveau cookie |
| POST | `/api/v1/auth/deconnexion` | authentifié ou cookie de renouvellement (origine vérifiée) | CU00 ; révoque la session et efface le cookie |
| POST | `/api/v1/auth/mobile/connexion`, `/code`, `/mot-de-passe-initial`, `/enrolement/confirmation` | publique (comme les routes web) | CU00, client mobile : à l'ouverture de session, le jeton de renouvellement est dans le corps, sans cookie *(décidé le 09/12/2026, décision 0008)* |
| POST | `/api/v1/auth/mobile/renouvellement` | publique (jeton de renouvellement dans le corps) | CU00, client mobile ; renvoie un nouveau jeton d'accès et un nouveau jeton de renouvellement *(décision 0008)* |
| POST | `/api/v1/auth/mobile/deconnexion` | jeton de renouvellement dans le corps, ou authentifié | CU00, client mobile ; révoque la session *(décision 0008)* |
| POST | `/api/v1/auth/activation` | publique (jeton d'activation) | CU12 ; renvoie l'étape suivante et un jeton d'étape, ou la session |
| POST | `/api/v1/auth/mot-de-passe-oublie` | publique | CU18 |
| POST | `/api/v1/auth/reinitialisation` | publique (jeton) | CU18 |
| POST | `/api/v1/auth/reinitialisation/contexte` | publique (jeton) | CU18 : adresse du compte d'un lien valable, lecture seule *(décision 0037)* |
| PUT | `/api/v1/moi/mot-de-passe` | authentifié | CU00 (premier changement), Mon compte : révoque les autres sessions **[Proposition]** |
| GET | `/api/v1/moi` | authentifié | Profil, permissions et jurys, pour le menu du client ; aussi `motDePasseModifieLe` et `doubleAuthentification { exigee, enregistreeLe }` pour « Mon compte » ; `jurys` : `{ deliberationId, qualite, annee, niveau, statut }` pour chaque jury où l'utilisateur est désigné, clôturés compris (ses droits de jury y restent), les plus récents d'abord **[Proposition]** |
| GET | `/api/v1/moi/sessions` | authentifié | Mon compte : sessions actives, la session courante marquée **[Proposition]** |
| DELETE | `/api/v1/moi/sessions/{id}` | authentifié (ses sessions seulement) | Mon compte **[Proposition]** |
| POST | `/api/v1/moi/sessions/fermeture-des-autres` | authentifié | Mon compte **[Proposition]** |
| POST | `/api/v1/moi/application-authentification/activation` | authentifié | Mon compte : activer une application pour un compte qui n'en a pas *(décision 0038)* |
| POST | `/api/v1/moi/application-authentification` (code actuel) | authentifié | Mon compte : renvoie le QR code et la clé de la nouvelle application **[Proposition]** |
| POST | `/api/v1/moi/application-authentification/confirmation` (code) | authentifié | Mon compte **[Proposition]** |
| GET, POST | `/api/v1/utilisateurs` | `UTILISATEUR_GERER` | CU12 |
| GET, PATCH | `/api/v1/utilisateurs/{id}` | `UTILISATEUR_GERER` | CU12 |
| POST | `/api/v1/utilisateurs/{id}/desactivation`, `/reactivation` | `UTILISATEUR_GERER` | CU12 |
| POST | `/api/v1/utilisateurs/{id}/deverrouillage` | `UTILISATEUR_GERER` | CU12 **[Proposition]** |
| POST | `/api/v1/utilisateurs/{id}/reinitialisation-double-authentification` | `UTILISATEUR_GERER` | CU12 **[Proposition]** |
| POST | `/api/v1/utilisateurs/{id}/lien-activation` | `UTILISATEUR_GERER` | CU12, compte en attente d'activation **[Proposition]** |
| POST, DELETE | `/api/v1/utilisateurs/{id}/affectations[/{affectationId}]` | `UTILISATEUR_GERER` | CU12 |
| GET, POST | `/api/v1/roles` | `ROLE_GERER` | CU16 |
| PUT, DELETE | `/api/v1/roles/{id}` | `ROLE_GERER` | CU16 |
| POST | `/api/v1/roles/{id}/duplication` | `ROLE_GERER` | CU16 |
| GET | `/api/v1/permissions` | `ROLE_GERER` | CU16 |

Les routes `/api/v1/auth/**` sont déjà publiques dans `SecuriteConfig`.

**[Proposition]** `GET /api/v1/utilisateurs/{id}` renvoie aussi, pour la fiche : dernière connexion, échecs depuis, `verrouilleJusqua`, nombre de sessions ouvertes, date d'enregistrement de l'application d'authentification et jurys de l'utilisateur (M7).

Codes d'erreur ajoutés **[Proposition]** : `MOT_DE_PASSE_ACTUEL_INCORRECT` (422), `CODE_INVALIDE` (422, avec `tentativesRestantes` sur `/auth/code`), `COMPTE_VERROUILLE` (423 sur `/auth/code` seulement, avec `verrouilleJusqua`), `COMPTE_NON_VERROUILLE` (409, déverrouillage d'un compte qui ne l'est pas), `COMPTE_DEJA_ACTIVE` (409, renvoi du lien d'un compte activé).

Code d'erreur décidé le 04/12/2026 : `JETON_ETAPE_INVALIDE` (401, jeton d'étape absent, inconnu, expiré, consommé ou révoqué).

## 10. Dépendances

| Vers | Pour |
| --- | --- |
| M2 Écoles | État de l'école (active ou suspendue), double authentification exigée |
| M3 Référentiel | Existence d'un cycle ou d'un niveau visé par une affectation de rôle, et libellés des périmètres (« Ing 3 · Cycle Ingénieur ») pour les comptes, « Vos accès » et « Mon compte ». Par `ReferentielService.cycle` et `ReferentielService.niveau` *(décidé le 04/12/2026, `docs/decisions/0002-referentiel-partiel-avant-cu12.md`)* |
| M7 Délibération | Appartenance au jury d'une délibération et qualité (A8) |
| M10 Notifications | Liens d'activation et de réinitialisation |
| M9 Audit | Connexions, refus d'accès, gestion des comptes et des rôles |

Appelé par : le filtre de sécurité (toutes les requêtes), M2 (création du premier administrateur d'une école, CU15), M7 (comptes actifs de l'école pour composer un jury).

## 11. Journal d'audit

`CONNEXION_REUSSIE`, `CONNEXION_ECHOUEE`, `COMPTE_VERROUILLE`, `DECONNEXION`, `REFUS_ACCES`, `COMPTE_CREE`, `COMPTE_MODIFIE`, `COMPTE_DESACTIVE`, `COMPTE_REACTIVE`, `ROLE_AFFECTE`, `ROLE_RETIRE`, `ROLE_CREE`, `ROLE_MODIFIE`, `ROLE_SUPPRIME`, `MOT_DE_PASSE_CHANGE`, `MOT_DE_PASSE_REINITIALISE`, `COMPTE_DEVERROUILLE`, `DOUBLE_AUTHENTIFICATION_REINITIALISEE`, `APPLICATION_AUTHENTIFICATION_CHANGEE`, `LIEN_ACTIVATION_RENVOYE`, `SESSION_FERMEE`, `REEMPLOI_JETON_RENOUVELLEMENT` (décidé le 04/12/2026), `APPLICATION_AUTHENTIFICATION_ENREGISTREE` (premier enrôlement à la connexion, décidé le 05/12/2026).

Ce catalogue d'actions est une **[Proposition]**. Ne journalisez jamais un mot de passe, un jeton ou un secret.

## 12. Tests d'acceptation

- Connexion réussie : jeton émis, `nbEchecs` remis à 0, connexion journalisée.
- Cinq échecs consécutifs : compte verrouillé 15 min. Une connexion correcte pendant le verrouillage est refusée.
- Un mot de passe faux puis quatre codes TOTP faux : compte verrouillé. Un mot de passe correct suivi d'un code faux ne remet pas le compteur à zéro.
- Compte désactivé, ou école suspendue : connexion refusée.
- Double authentification exigée : pas de jeton sans code TOTP valide.
- École suspendue : mot de passe correct → 403 `ECOLE_SUSPENDUE`, sans jeton ; mot de passe faux → réponse neutre, échec compté. Même règle pour un compte désactivé (`COMPTE_DESACTIVE`).
- Session inactive depuis plus de 30 min, ou révoquée : 401.
- Amorçage de l'administrateur de la plateforme :
  - base vide et `DELIBERA_ADMIN_EMAIL` définie : un compte sans école, en attente d'activation, avec le rôle « Administrateur de la plateforme », et un courriel d'activation ;
  - deuxième démarrage : aucun nouveau compte ; si le compte n'est pas activé et que son lien a expiré, un nouveau lien part, et l'ancien est refusé ;
  - administrateur déjà existant et autre adresse dans `DELIBERA_ADMIN_EMAIL` : rien ne change ;
  - variable absente : l'API démarre, un avertissement est journalisé ;
  - adresse déjà utilisée par un compte d'école : aucun compte créé, l'API démarre ;
  - l'administrateur de la plateforme activé se connecte sans code TOTP.
- Jeton de réinitialisation expiré (plus de 30 min) ou déjà utilisé : refus.
- Jeton de renouvellement :
  - ouverture de session : le cookie `delibera_renouvellement` est posé avec `HttpOnly`, `Secure`, `SameSite=Strict` et `Path=/api/v1/auth` ; aucune réponse ne contient le jeton de renouvellement dans son corps ;
  - renouvellement : nouveau jeton d'accès, nouveau cookie ; l'ancien jeton présenté 11 s plus tard révoque la session (401 `SESSION_REVOQUEE`, `REEMPLOI_JETON_RENOUVELLEMENT` journalisé) ;
  - deux renouvellements avec le même jeton à moins de 10 s : le second reçoit 401 `RENOUVELLEMENT_CONCURRENT`, la session reste active ;
  - session ouverte depuis plus de 12 h, même active : 401 `SESSION_EXPIREE` ;
  - requête de renouvellement avec un en-tête `Origin` inconnu : 403, la session n'est pas renouvelée ;
  - déconnexion : session révoquée, cookie effacé (`Max-Age=0`).
- Client mobile (décision 0008) :
  - ouverture de session par `/auth/mobile/connexion` (ou la dernière étape) : `jetonRenouvellement` et `sessionExpireDans` dans le corps, aucun en-tête `Set-Cookie`, session enregistrée avec le canal `MOBILE` et `Canal : MOBILE` dans le détail de `CONNEXION_REUSSIE` ;
  - `/auth/mobile/renouvellement` sans en-tête `Origin` : nouveau jeton d'accès et nouveau jeton de renouvellement dans le corps ; l'ancien présenté 11 s plus tard révoque la session (401 `SESSION_REVOQUEE`) ;
  - corps sans jeton ou jeton inconnu : 401 `SESSION_EXPIREE` ;
  - `/auth/mobile/deconnexion` : session révoquée, le jeton ne renouvelle plus ;
  - `/auth/renouvellement` (web) sans en-tête `Origin` : toujours 403.
- Mot de passe réinitialisé pendant un verrouillage : connexion refusée jusqu'à la fin des 15 minutes.
- Politique de mot de passe, à l'activation, au changement imposé, à la réinitialisation et dans « Mon compte » :
  - 9 caractères, sans majuscule, sans minuscule ou sans chiffre : 422 `MOT_DE_PASSE_NON_CONFORME`, avec chaque règle non respectée dans `reglesNonRespectees` ;
  - exactement 10 caractères avec une majuscule, une minuscule et un chiffre : accepté ;
  - plus de 64 caractères, ou plus de 72 octets en UTF-8 : `LONGUEUR_MAX` ;
  - même mot de passe que l'actuel : `IDENTIQUE_ACTUEL` ;
  - « Mbida2026Xy » pour Paul Mbida, ou « Pmbida2026A » pour p.mbida@sji.test : `CONTIENT_IDENTITE`, quelle que soit la casse ou l'accentuation ;
  - aucun mot de passe, accepté ou refusé, n'apparaît dans les journaux.
- Adresse inconnue, mot de passe faux, compte non activé, compte verrouillé avec le bon mot de passe : réponses identiques (statut, corps et temps de réponse comparable).
- Mot de passe oublié sur un compte non activé : un e-mail d'activation part, et la réponse est celle d'un compte actif.
- 5e échec : un e-mail « Compte verrouillé » part vers le titulaire, un seul par verrouillage.
- Un administrateur d'école ne voit ni ne modifie les comptes d'une autre école.
- Création d'un compte avec une adresse déjà utilisée dans une autre école, même avec d'autres majuscules : `EMAIL_DEJA_UTILISE`.
- Les rôles prédéfinis sont au nombre de quatre ; « Membre du jury » et « Président du jury » ne peuvent être ni affectés, ni dupliqués. Un compte sans rôle désigné président d'un jury obtient `DELIB_VALIDER` et `STATS_CONSULTER` sur cette seule délibération.
- Un gestionnaire limité au cycle Licence reçoit 403 sur une cible du cycle Master, et le refus est journalisé.
- Un membre du jury n'a `DOSSIER_STATUER` que sur la délibération de son jury.
- L'administrateur de la plateforme reçoit 403 sur toute route académique. Il consulte le journal d'audit sans y voir aucune entrée d'une école.
- Un rôle personnalisé ne peut pas contenir `ECOLE_GERER`. Un rôle encore attribué ne peut pas être supprimé.
- Le retrait d'un rôle s'applique dès la requête suivante.
- Déverrouillage par l'administrateur : connexion possible aussitôt ; sur un compte non verrouillé, `COMPTE_NON_VERROUILLE`.
- Réinitialisation de la double authentification : sessions révoquées ; à la connexion suivante, l'enrôlement est demandé avant tout jeton.
- Renvoi du lien d'activation : le nouveau lien fonctionne, l'ancien est refusé.
- Changement de mot de passe depuis « Mon compte » : la session courante reste valide, les autres reçoivent 401. Mot de passe actuel faux : `MOT_DE_PASSE_ACTUEL_INCORRECT`, échec compté.
- Changement d'application : sans code valide de l'application actuelle, refus ; jusqu'à la confirmation, l'ancienne application reste acceptée.
- `DELETE /api/v1/moi/sessions/{id}` sur la session d'un autre utilisateur : 404.
- Jeton d'étape :
  - mot de passe correct, double authentification exigée : réponse `CODE_TOTP` avec un jeton d'étape, sans jeton d'accès ;
  - jeton d'étape utilisé comme jeton d'accès (`Authorization: Bearer`) : 401 ;
  - jeton d'étape de plus de 5 minutes, déjà consommé, ou d'une connexion remplacée par une nouvelle : 401 `JETON_ETAPE_INVALIDE` ;
  - compte verrouillé au 5e code faux : le jeton d'étape est révoqué ; même un code juste reçoit ensuite 401 `JETON_ETAPE_INVALIDE` ;
  - compte avec un secret TOTP et `doitChangerMotDePasse` vrai : le code TOTP est demandé avant le changement de mot de passe ;
  - enrôlement : tant que le code de la nouvelle application n'est pas confirmé, aucune session ne s'ouvre et `secretTotpChiffre` ne change pas.

## 13. Questions ouvertes

1. ~~Les rôles prédéfinis « Membre du jury » et « Président du jury » servent-ils seulement de modèles de permissions pour `permissionsJury`, sans jamais être affectés ?~~ Tranchée le 04/12/2026 : ce ne sont pas des rôles, mais des qualités de jury (section 3).
2. ~~L'e-mail est-il unique sur toute la plateforme, ou seulement dans une école ?~~ Tranchée le 04/12/2026 : unique sur toute la plateforme (section 5).
3. ~~Durée de vie du jeton de renouvellement (en plus de la règle d'inactivité de 30 min).~~ Tranchée le 04/12/2026 : session de 12 h au plus (section 6, « Jeton de renouvellement »).
4. ~~Politique de mot de passe au-delà des 10 caractères (complexité, réutilisation).~~ Tranchée le 04/12/2026 : voir « Politique de mot de passe », section 6.
