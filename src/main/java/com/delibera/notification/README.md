# M10 – Notifications

## Rôle
Seul module qui envoie des messages vers l'extérieur : les courriels, par SMTP. L'envoi passe par une file en base, avec de nouvelles tentatives en cas d'échec (décision 0005). Il tient aussi les notifications de la cloche du web et du mobile (décision 0039).

Spécification : [`SPEC.md`](SPEC.md). Décision : `docs/decisions/0005-socle-audit-et-notifications.md`.

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| File d'envoi, nouvelles tentatives, courriels d'activation, de réinitialisation et de compte verrouillé | CU12, CU15, CU18, CU00 | Terminée (sans test d'intégration) | feature/notification-envoi |
| Courriel de désignation dans un jury | CU17 | Terminée (`DESIGNATION_JURY`, décision 0020) | feature/deliberation-jury |
| Notifications de la cloche : jury, réclamations, résultats publiés ; purge à 15 jours | CU14, CU17 | Terminée (décision 0039) | feature/notifications-cloche |

## Routes de l'API
Cloche de l'utilisateur connecté (décision 0039), sans permission : chacun ne lit que les siennes.

| Méthode | Route | Rôle |
| --- | --- | --- |
| GET | `/api/v1/notifications?page=0&size=20` | Page de notifications, les plus récentes d'abord (50 au plus) |
| GET | `/api/v1/notifications/non-lues` | `{"nombre": 3}` pour la pastille |
| POST | `/api/v1/notifications/{id}/lue` | Marque une notification comme lue |
| POST | `/api/v1/notifications/lues` | Marque toutes les notifications comme lues, `{"nombre": 3}` |

`ClocheService.notifier(destinataireId, type, titre, message, deliberationId)` crée une notification dans la transaction de l'appelant ; sans effet si le destinataire est nul ou est l'utilisateur connecté. Les événements et leurs destinataires sont dans la décision 0039 ; `DesignationsJury` (M7) et `DocumentServiceImpl` (M8) l'appellent.

## Interface de service
`NotificationService.envoyer(DemandeCourriel demande)` : met le courriel en file **dans la transaction de l'appelant** (`REQUIRED`) et rend la main. Si la transaction est annulée, le courriel ne part pas.

`DemandeCourriel` (`record`) : `destinataire`, `type` (`TypeCourriel`), `variables` (`Map`).

Variables communes : `nomComplet`, `email` (adresse du compte, rappelée dans le message), `nomEcole` et `sigleEcole` (absents pour un compte de la plateforme). Variables propres :

| Type | Objet (maquette) | Variables propres |
| --- | --- | --- |
| `ACTIVATION` | Activez votre compte Délibéra – <école> | `lien`, `dateLimite` (« 1er décembre 2026 à 9 h 14 »), `doubleAuthentification` (booléen) |
| `CODE_CONNEXION` | Votre code de connexion Délibéra : 123456 | `code`, `demandeLe`, `heureLimite` (5 min, décision 0038) |
| `REINITIALISATION` | Réinitialisation de votre mot de passe Délibéra | `lien`, `demandeLe` (« 4 décembre 2026 à 10 h 12 »), `heureLimite` (« 10 h 42 ») |
| `COMPTE_VERROUILLE` | Votre compte Délibéra est verrouillé pour 15 minutes | `verrouilleLe`, `heureFin`, `lienMotDePasseOublie` |

L'appelant fournit les dates **déjà mises en forme** dans le fuseau de l'école : le module ne connaît pas ce fuseau. Le nom d'expéditeur est « Délibéra pour <école> », ou « Délibéra » sans école.

## Modèle
- **`Courriel`** (`domaine`) hérite de `EntiteBase`, pas de `EntiteEcole` (l'amorçage envoie un courriel sans école). Colonnes : `type`, `destinataire`, `variablesChiffrees`, `statut`, `nbTentatives`, `prochaineTentative`, `envoyeLe`, `derniereErreur`, `ecoleId` (pris dans `ContexteEcole`).
- **`TypeCourriel`** : `ACTIVATION`, `REINITIALISATION`, `COMPTE_VERROUILLE`, `DESIGNATION_JURY`, `CODE_CONNEXION` ; chacun porte le nom de ses modèles.
- **`StatutCourriel`** : `EN_ATTENTE`, `ENVOYE`, `ABANDONNE`.
- **Table `courriel`** (`V3__creer_table_courriel.sql`) : séquence `courriel_seq` ; clé étrangère vers `ecole` ; contrainte `ck_courriel_variables` (variables nulles dès que le courriel n'est plus en attente) ; index partiel `ix_courriel_a_envoyer`.
- **`CourrielRepository`** (`repository`) : `reserverAEnvoyer` réserve un lot avec `FOR UPDATE SKIP LOCKED`.

## Règles métier appliquées
- **Variables chiffrées** en AES-256-GCM (`commun.chiffrement.ChiffrementAes`, clé `DELIBERA_CLE_CHIFFREMENT`), puis **effacées** dès l'envoi réussi ou l'abandon. La ligne reste comme trace, sans contenu.
- **Tâche planifiée** `EnvoiCourriels` : toutes les 10 s, lot de 20 ; délais maximaux SMTP de 10 s (connexion, lecture, écriture), un délai dépassé est un échec renvoyé plus tard. Désactivable par `delibera.notification.envoi-actif: false` (tests).
- **Nouvelles tentatives** : après le 1er, 2e et 3e échec, nouvel essai après 1, 5 puis 15 min. Au 4e échec, le courriel est abandonné et journalisé (`COURRIEL_ECHEC` : type, nombre de tentatives, type d'erreur ; ni adresse ni contenu), dans le contexte de l'école du courriel.
- Des variables indéchiffrables (clé changée) comptent comme un échec.
- **Modèles Thymeleaf** dans `src/main/resources/modeles-courriel/`, repris des maquettes Figma « Modèles des e-mails (HTML et texte brut) » : pour chaque type, `<type>.objet.txt` (objet), `<type>.html` (bloc de 600 px) et `<type>.txt`, envoyés ensemble. `commun.html` porte le gabarit commun : en-tête de l'école (sigle sur fond bleu, variante « Repli » de `LogoEcole`), bouton et lien de secours, pied. Variables échappées. Moteur propre au module (`SpringTemplateEngine`).
- **Journaux applicatifs** : seulement le type et l'identifiant du courriel, jamais l'adresse, le lien ni le jeton.

## Configuration
| Propriété | Variable | Défaut |
| --- | --- | --- |
| `delibera.chiffrement.cle` | `DELIBERA_CLE_CHIFFREMENT` | Aucun : sans clé, l'API démarre, mais `envoyer` échoue |
| `delibera.notification.expediteur` | `DELIBERA_MAIL_EXPEDITEUR` | `no-reply@localhost` |
| `delibera.notification.intervalle` | — | `10s` |
| `delibera.notification.delais-nouvelle-tentative` | — | `1m, 5m, 15m` |
| `delibera.notification.taille-lot` | — | `20` |
| `delibera.notification.envoi-actif` | — | `true` (`false` dans le profil `test`) |

## Codes d'erreur
Aucun : pas de route.

## Journal d'audit
`COURRIEL_ECHEC` : abandon d'un courriel après la dernière tentative.

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `ChiffrementAesTest` (`commun`) | Aller-retour, IV aléatoire, texte altéré, autre clé, clé absente, clé de mauvaise taille |
| `CourrielTest` | Courriel dû immédiatement ; envoi réussi ; délais 1, 5, 15 min puis abandon |
| `RenduCourrielTest` | Objet, HTML et texte de chaque type ; textes des maquettes (activation, réinitialisation, verrouillage) ; double authentification ; courriel sans école ; nom d'expéditeur ; `<script>` échappé |
| `NotificationServiceImplTest` | Mise en file avec variables chiffrées et école du contexte ; courriel sans école |
| `EnvoiCourrielsTest` | Envoi réussi (objet, expéditeur « Délibéra pour <école> ») ; échec et nouvelle tentative ; abandon journalisé sans adresse ni jeton ; variables indéchiffrables |

**Pas de test d'intégration** (Docker indisponible). Restent à vérifier (`NotificationIntegrationTest`, avec GreenMail ou Mailpit) : la migration, `SKIP LOCKED`, l'absence de courriel quand la transaction de l'appelant est annulée, l'envoi SMTP réel et la tâche planifiée.

## Écarts avec le SPEC.md
- **Nombre de tentatives** : le SPEC dit « 3 essais espacés de 1, 5 puis 15 minutes », et un test d'acceptation parle d'abandon au « troisième échec ». Retenu : le premier envoi plus une nouvelle tentative après chacun des trois délais (4 essais au plus). Pour abandonner au troisième échec, configurer deux délais (`1m, 5m`).
- **Clé absente au démarrage** : l'API démarre avec un avertissement, pour ne pas casser le déploiement tant que l'instance n'a pas `DELIBERA_CLE_CHIFFREMENT`. Une clé de mauvaise taille bloque le démarrage.
- **Logo de l'école** : joint en PNG de 72 px (`cid:logo-ecole`) quand l'école en a un (décision 0034) ; sinon, ou s'il est illisible, l'en-tête affiche le sigle, comme la variante « Repli » de la maquette.
- **Courriel sans école** (administrateur de la plateforme) : non maquetté ; l'en-tête et le pied disent « Délibéra », sans renvoi vers l'administrateur d'une école.
- **Désignation dans un jury** (`designation-jury`) : qualité, délibération (niveau, année), droits du président, lien vers la délibération. Envoyé par M7 aux personnes nouvellement désignées ou dont la qualité change (décision 0020). Texte proposé, à comparer à la maquette.
