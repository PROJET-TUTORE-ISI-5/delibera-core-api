# M10 – Notifications : spécifications

> **Sources** : cahier d'analyse v2.3 (§3.4 CU00, CU12, CU17 ; §5.2), cahier de conception (version en ligne de fin novembre 2026 : §2.2 « Serveur SMTP », §5.1, §5.2, §6.1.8), cahier des charges technique (BF16, BF20, BF22).
> **Maquettes Figma** : [Modèles des e-mails (HTML et texte brut)](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=234-43459).
> Ce fichier est la référence pour développer le module. Les éléments marqués **[Proposition]** ne figurent pas dans les cahiers : faites-les valider par l'équipe avant de les implémenter.

## 1. Rôle

Seul module qui envoie des messages vers l'extérieur : les courriels, par SMTP. L'envoi est **asynchrone**, avec une **nouvelle tentative en cas d'échec**. Le module a une seule entité, la file d'envoi `Courriel` (section 4) *(décidé le 04/12/2026)*.

**Livraison en deux temps** *(décidé le 04/12/2026, `docs/decisions/0005-socle-audit-et-notifications.md`)* : M1 envoie des courriels dès l'itération 1. Une première branche, `feature/notification-envoi`, livre la file d'envoi, les nouvelles tentatives et les trois courriels de M1 : activation, réinitialisation du mot de passe, compte verrouillé. La désignation dans un jury suit avec CU17 (itération 3).

Paquetage : `com.delibera.notification`.

## 2. Courriels à envoyer

| Courriel | Déclencheur | Contenu | Validité |
| --- | --- | --- | --- |
| Activation du compte | CU12 (création d'un compte), CU15 (premier administrateur d'une école) | Lien d'activation pour définir son mot de passe | **72 h** |
| Réinitialisation du mot de passe | CU18 | Lien de réinitialisation à usage unique. Pour un compte non activé : lien d'activation à la place (validé le 04/12/2026) | **30 min** (activation : 72 h) |
| Compte verrouillé (validé le 04/12/2026) | CU00, 5e échec consécutif | Heure du verrouillage et de la fin du verrouillage, lien vers « Mot de passe oublié », conduite à tenir si ce n'était pas la personne. Un seul e-mail par verrouillage | — |
| Désignation dans un jury | CU17 | Délibération (année, niveau), qualité (président ou membre) | — |

- Les jetons des liens sont créés par M1 (`JetonUtilisateur`). M10 ne fait que les transmettre dans le corps du message ; il ne les stocke ni ne les journalise.
- Langue : français.
- Contenu minimal : **aucune note, aucune décision** dans un courriel.
- Maquettes : Figma, section « Modèles des e-mails (HTML et texte brut) » : un modèle HTML de 600 px et sa version texte brut par courriel, envoyés ensemble (multipart/alternative) **[Proposition]**.

## 3. Interface de service (cahier de conception, §6.1.8)

```java
public interface NotificationService {
    void envoyer(DemandeCourriel demande); // asynchrone (file en base), nouvelle tentative en cas d'échec
}
```

L'appelant passe une demande d'envoi `DemandeCourriel` (`record` : destinataire, type de courriel, variables du modèle) *(décidé le 04/12/2026)*. `envoyer` l'enregistre dans la file (entité `Courriel`, section 4) dans la transaction de l'appelant, et rend la main aussitôt : l'envoi SMTP a lieu plus tard. L'objet du courriel est fixé par le modèle, pas par l'appelant.

## 4. Règles techniques

- **SMTP avec STARTTLS (port 587)**. Paramètres : `DELIBERA_SMTP_HOST`, `DELIBERA_SMTP_PORT`, `DELIBERA_SMTP_USER`, `DELIBERA_SMTP_PASSWORD`.
- En développement, **Mailpit** (`compose.yaml`) : SMTP sur le port 1025, interface sur http://localhost:8025.
- **Asynchrone** : l'appelant n'attend pas l'envoi. Un serveur SMTP indisponible ne fait jamais échouer la transaction métier. L'indicateur de santé du courrier est d'ailleurs désactivé dans `application.yml`.
- **File d'envoi en base** *(décidé le 04/12/2026)* : chaque demande devient une ligne `courriel`, écrite **dans la transaction de l'appelant**. Si celle-ci est annulée, la ligne disparaît : aucun courriel ne part pour un compte dont la création a échoué. Une tâche planifiée (toutes les 10 s depuis le 24/12/2026, configurable) envoie les courriels dus. Rien n'est perdu si l'API redémarre, ce qui arrive à chaque déploiement.
- **Nouvelles tentatives** : 3 essais espacés de 1, 5 puis 15 minutes, puis abandon journalisé (`COURRIEL_ECHEC`, sans l'adresse ni le contenu). Les valeurs sont configurables (`delibera.notification.*`) *(décidé le 04/12/2026)*.
- **Modèles** : Thymeleaf (`spring-boot-starter-thymeleaf`, dépendance acceptée le 04/12/2026). Un modèle HTML (600 px) et un modèle texte brut par type de courriel, dans `src/main/resources/modeles-courriel/`, envoyés ensemble (`multipart/alternative`), d'après les maquettes Figma. Les variables sont échappées par Thymeleaf. Pas de concaténation de chaînes dans le code.
- **Adresse d'expédition** : `DELIBERA_MAIL_EXPEDITEUR` (par exemple `no-reply@…`), documentée dans `.env.example` ; le fournisseur reste à choisir (question ouverte n° 1).

### Entité Courriel (file d'envoi) *(décidé le 04/12/2026)*

Hérite de `EntiteBase` (et non de `EntiteEcole`) : l'amorçage de l'administrateur de la plateforme envoie un courriel sans école.

| Attribut | Type | Règle |
| --- | --- | --- |
| `type` | `TypeCourriel` | `ACTIVATION`, `REINITIALISATION`, `COMPTE_VERROUILLE`, `DESIGNATION_JURY` (CU17), `CODE_CONNEXION` (décision 0038) |
| `destinataire` | `String` | Adresse e-mail |
| `variablesChiffrees` | `String` | Variables du modèle (prénom, nom de l'école, lien…), en JSON chiffré en AES-256-GCM. **Effacées** dès l'envoi réussi ou l'abandon |
| `statut` | `StatutCourriel` | `EN_ATTENTE`, `ENVOYE`, `ABANDONNE` |
| `nbTentatives` | `int` | |
| `prochaineTentative` | `LocalDateTime` | UTC |
| `envoyeLe` | `LocalDateTime` | Nulle tant que le courriel n'est pas parti |
| `derniereErreur` | `String` | Type d'erreur SMTP seulement, sans adresse ni contenu |
| `ecoleId` | `Long` | Facultatif ; filtre explicite, comme `JournalAudit` |

- Les liens d'activation et de réinitialisation contiennent un jeton en clair : c'est pourquoi les variables sont **chiffrées**, puis effacées dès qu'elles ne servent plus. La clé vient de `DELIBERA_CLE_CHIFFREMENT`, la même que pour les secrets TOTP (M1).
- La ligne reste ensuite comme trace de l'envoi (type, destinataire, statut, dates), sans contenu : elle répond à la question ouverte n° 3.
- Plusieurs instances de l'API ne prennent jamais le même courriel : la tâche réserve les lignes avec `SELECT … FOR UPDATE SKIP LOCKED`.
- **Journaux applicatifs** : jamais le lien complet ni le jeton. Seuls le type de courriel et l'identifiant du destinataire.

### Notifications push (décision 0051)

- Chaque nouvelle notification de la cloche est poussée **une fois** vers les appareils inscrits de son destinataire, avec son titre et son texte. La tâche `EnvoiPush` (10 s) réserve les notifications où `push_traite_le` est nul, avec `FOR UPDATE SKIP LOCKED`. Elle les envoie, puis les marque traitées. Il n'y a pas de nouvelle tentative.
- `AppareilPush` : compte, canal (`EXPO` ou `WEB`), jeton unique, clés Web Push, libellé. Il n'est pas rattaché à une école.
- Un jeton qu'Expo déclare désinscrit est retiré, comme un abonnement web auquel le service push répond 404 ou 410. Les journaux ne contiennent ni jeton ni texte.
- Web Push : message chiffré `aes128gcm` et signé VAPID (JDK seul). Abonnements admis seulement vers les services push des navigateurs (Google, Mozilla, Microsoft, Apple).

## 5. API REST

| Verbe | Route | Accès |
| --- | --- | --- |
| GET | `/api/v1/notifications`, `/api/v1/notifications/non-lues` | Compte d'une école (décision 0039) |
| POST | `/api/v1/notifications/{id}/lue`, `/api/v1/notifications/lues` | Idem |
| PUT | `/api/v1/notifications/appareils` (canal, jeton, clés, libellé) → 204 | Compte connecté (décision 0051) |
| POST | `/api/v1/notifications/appareils/retrait` (jeton) → 204 | Idem |
| GET | `/api/v1/notifications/appareils/web` → `{clePublique}` (null sans VAPID) | Idem |

## 6. Dépendances

| Vers | Pour |
| --- | --- |
| M9 Audit | Échec définitif d'un envoi **[Proposition]** |

Appelé par : M1 (activation, réinitialisation), M2 (premier administrateur, via M1), M7 (désignation dans un jury).

## 7. Tests d'acceptation

- Création d'un compte : un courriel d'activation arrive avec un lien. Test d'intégration avec un serveur SMTP de test, par exemple GreenMail, ou Mailpit dans Testcontainers.
- Création de compte annulée par une erreur : aucun courriel envoyé.
- Serveur SMTP indisponible : la création du compte réussit, et l'envoi est retenté.
- Désignation dans un jury : un courriel par personne désignée, avec la qualité et la délibération.
- Aucun jeton ni lien dans les journaux applicatifs.
- File d'envoi :
  - API redémarrée entre deux tentatives : le courriel part au redémarrage suivant ;
  - après l'envoi réussi ou le troisième échec, `variablesChiffrees` est vide ; en base, aucune ligne ne contient de lien en clair ;
  - troisième échec : statut `ABANDONNE`, entrée `COURRIEL_ECHEC` dans le journal d'audit, sans adresse ni contenu ;
  - deux tâches d'envoi simultanées n'envoient jamais deux fois le même courriel ;
  - courriels HTML et texte brut produits par Thymeleaf ; un prénom contenant `<script>` est échappé.

- Push (`PushIntegrationTest`, `EnvoyeurExpoTest`) :
  - inscription, jeton invalide (`JETON_PUSH_INVALIDE`), reprise du jeton par un autre compte ;
  - une notification poussée une fois, avec titre et texte, seulement vers les appareils de son destinataire ;
  - jeton désinscrit retiré ; retrait limité à son propre appareil ;
  - envoi découpé par 100 ; panne d'Expo remontée.

## 8. Questions ouvertes

1. Fournisseur SMTP de production (compte d'école, service externe) et adresse d'expédition, par exemple `no-reply@…`.
2. Faut-il prévenir les étudiants (publication des résultats, réponse à une réclamation) ? Ce n'est pas prévu par le cahier des charges.
3. ~~Faut-il garder une trace des courriels envoyés (table d'envoi) pour le support ?~~ Tranchée le 04/12/2026 : oui, la file d'envoi `courriel` sert de trace, sans contenu (section 4).
4. Durée de conservation des lignes de la file d'envoi (adresse du destinataire), au regard de la loi n° 2024/017.
