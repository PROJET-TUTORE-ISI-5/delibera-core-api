# M10 – Notifications

## Rôle
Seul module qui envoie des messages vers l'extérieur : les courriels, par SMTP. L'envoi passe par une file en base, avec de nouvelles tentatives en cas d'échec (décision 0005).

Spécification : [`SPEC.md`](SPEC.md). Décision : `docs/decisions/0005-socle-audit-et-notifications.md`.

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| File d'envoi, nouvelles tentatives, courriels d'activation, de réinitialisation et de compte verrouillé | CU12, CU15, CU18, CU00 | Terminée (sans test d'intégration) | feature/notification-envoi |
| Courriel de désignation dans un jury | CU17 | À faire (itération 3) | — |

## Routes de l'API
Aucune : le module est appelé par les autres modules.

## Interface de service
`NotificationService.envoyer(DemandeCourriel demande)` : met le courriel en file **dans la transaction de l'appelant** (`REQUIRED`) et rend la main. Si la transaction est annulée, le courriel ne part pas.

`DemandeCourriel` (`record`) : `destinataire`, `type` (`TypeCourriel`), `variables` (`Map`). Variables attendues :

| Type | Objet | Variables |
| --- | --- | --- |
| `ACTIVATION` | Activez votre compte Délibéra | `prenom`, `nomEcole` (facultatif), `lien`, `validite` (« 72 heures ») |
| `REINITIALISATION` | Réinitialisation de votre mot de passe Délibéra | `prenom`, `lien`, `validite` (« 30 minutes ») |
| `COMPTE_VERROUILLE` | Votre compte Délibéra est verrouillé | `prenom`, `verrouilleLe`, `finVerrouillage` (déjà mises en forme dans le fuseau de l'école), `lienMotDePasseOublie` |

L'appelant fournit les dates **déjà mises en forme** : le module ne connaît pas le fuseau de l'école.

## Modèle
- **`Courriel`** (`domaine`) hérite de `EntiteBase`, pas de `EntiteEcole` (l'amorçage envoie un courriel sans école). Colonnes : `type`, `destinataire`, `variablesChiffrees`, `statut`, `nbTentatives`, `prochaineTentative`, `envoyeLe`, `derniereErreur`, `ecoleId` (pris dans `ContexteEcole`).
- **`TypeCourriel`** : `ACTIVATION`, `REINITIALISATION`, `COMPTE_VERROUILLE` ; chacun porte son objet et le nom de ses modèles.
- **`StatutCourriel`** : `EN_ATTENTE`, `ENVOYE`, `ABANDONNE`.
- **Table `courriel`** (`V3__creer_table_courriel.sql`) : séquence `courriel_seq` ; clé étrangère vers `ecole` ; contrainte `ck_courriel_variables` (variables nulles dès que le courriel n'est plus en attente) ; index partiel `ix_courriel_a_envoyer`.
- **`CourrielRepository`** (`repository`) : `reserverAEnvoyer` réserve un lot avec `FOR UPDATE SKIP LOCKED`.

## Règles métier appliquées
- **Variables chiffrées** en AES-256-GCM (`commun.chiffrement.ChiffrementAes`, clé `DELIBERA_CLE_CHIFFREMENT`), puis **effacées** dès l'envoi réussi ou l'abandon. La ligne reste comme trace, sans contenu.
- **Tâche planifiée** `EnvoiCourriels` : toutes les 30 s, lot de 20. Désactivable par `delibera.notification.envoi-actif: false` (tests).
- **Nouvelles tentatives** : après le 1er, 2e et 3e échec, nouvel essai après 1, 5 puis 15 min. Au 4e échec, le courriel est abandonné et journalisé (`COURRIEL_ECHEC` : type, nombre de tentatives, type d'erreur ; ni adresse ni contenu), dans le contexte de l'école du courriel.
- Des variables indéchiffrables (clé changée) comptent comme un échec.
- **Modèles Thymeleaf** dans `src/main/resources/modeles-courriel/` : un `.html` (600 px) et un `.txt` par type, envoyés ensemble. Variables échappées. Moteur propre au module (`SpringTemplateEngine`).
- **Journaux applicatifs** : seulement le type et l'identifiant du courriel, jamais l'adresse, le lien ni le jeton.

## Configuration
| Propriété | Variable | Défaut |
| --- | --- | --- |
| `delibera.chiffrement.cle` | `DELIBERA_CLE_CHIFFREMENT` | Aucun : sans clé, l'API démarre, mais `envoyer` échoue |
| `delibera.notification.expediteur` | `DELIBERA_MAIL_EXPEDITEUR` | `no-reply@localhost` |
| `delibera.notification.intervalle` | — | `30s` |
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
| `RenduCourrielTest` | Modèles HTML et texte de chaque type ; lien et école ; activation sans école ; `<script>` échappé |
| `NotificationServiceImplTest` | Mise en file avec variables chiffrées et école du contexte ; courriel sans école |
| `EnvoiCourrielsTest` | Envoi réussi ; échec et nouvelle tentative ; abandon journalisé sans adresse ni jeton ; variables indéchiffrables |

**Pas de test d'intégration** (Docker indisponible). Restent à vérifier (`NotificationIntegrationTest`, avec GreenMail ou Mailpit) : la migration, `SKIP LOCKED`, l'absence de courriel quand la transaction de l'appelant est annulée, l'envoi SMTP réel et la tâche planifiée.

## Écarts avec le SPEC.md
- **Nombre de tentatives** : le SPEC dit « 3 essais espacés de 1, 5 puis 15 minutes », et un test d'acceptation parle d'abandon au « troisième échec ». Retenu : le premier envoi plus une nouvelle tentative après chacun des trois délais (4 essais au plus). Pour abandonner au troisième échec, configurer deux délais (`1m, 5m`).
- **Clé absente au démarrage** : l'API démarre avec un avertissement, pour ne pas casser le déploiement tant que l'instance n'a pas `DELIBERA_CLE_CHIFFREMENT`. Une clé de mauvaise taille bloque le démarrage.
- **Objet du courriel** : porté par `TypeCourriel` plutôt que par le modèle.
- Les textes des modèles restent à aligner mot pour mot sur les maquettes Figma « Modèles des e-mails ».
