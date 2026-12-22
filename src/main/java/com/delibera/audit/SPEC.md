# M9 – Audit : spécifications

> **Sources** : cahier d'analyse v2.3 (§3.1 BF15, BNF03, BNF13 ; §4.2.5 ; §4.2.6), cahier de conception (version en ligne de fin novembre 2026 : §2.1, §5.2, §6.1.7, §6.1.8, algorithmes A1 et A8), cahier des charges technique (BF15, BNF03, BNF13), Project Scope (§15, T08).
> **Maquettes Figma** : [Écrans – Journal d’audit (CU11)](https://www.figma.com/design/XkXJyz4XoZqoxzj0nhNqJz/Delibera?node-id=186-32660).
> Ce fichier est la référence pour développer le module. Les éléments marqués **[Proposition]** ne figurent pas dans les cahiers : faites-les valider par l'équipe avant de les implémenter.

## 1. Rôle

Tenir un **journal non effaçable** de toutes les modifications, connexions et refus d'accès, et permettre sa consultation filtrée par l'auditeur et l'administrateur d'école.

Paquetage : `com.delibera.audit`.

**Livraison en deux temps** *(décidé le 04/12/2026, `docs/decisions/0005-socle-audit-et-notifications.md`)* : tous les modules journalisent dès l'itération 1, alors que CU11 est prévu à l'itération 4. Une première branche, `feature/audit-journalisation`, livre donc seulement l'**écriture** : la table `journal_audit` complète (toutes les colonnes de la section 5), son déclencheur de non-effaçabilité et `AuditService` (`journaliser`, sa surcharge et `journaliserHorsTransaction`). La consultation (CU11 : `rechercher`, `exporter`, routes de la section 9) suit à l'itération 4.

## 2. Exigences couvertes

| Code | Exigence |
| --- | --- |
| BF15 | Historiser les règles, paramètres, notes, relèvements de notes et décisions : utilisateur, date, ancienne et nouvelle valeur. |
| BNF03 | Toute modification de note, de paramètre, de règle ou de décision, et tout relèvement, est journalisé et **non effaçable**. |
| BNF13 | Tout refus d'accès (403) est journalisé, ainsi que chaque connexion réussie ou échouée. |
| Project Scope §15, T08 | Une décision manuelle du jury conserve l'utilisateur, la date, l'ancienne proposition et la nouvelle décision. Une délibération clôturée ne se modifie que par une procédure tracée. |

## 3. Acteurs et permissions

| Cas | Acteur | Permission |
| --- | --- | --- |
| CU11 Consulter le journal d'audit | Administrateur d'école, auditeur | `AUDIT_CONSULTER` (lecture seule) |
| Écrire dans le journal | Tous les modules, par `AuditService` | Aucune permission : appel interne seulement |

## 4. Cas d'utilisation – CU11 Consulter le journal d'audit

Le cahier d'analyse ne détaille pas CU11. Déroulé validé le 09/12/2026 :

1. L'utilisateur ouvre le journal de **son école**, en vue Tableau ou Chronologie (entrées groupées par jour).
2. Il filtre par période, utilisateur, action, entité, identifiant d'objet ou délibération. Il peut aussi chercher un texte (matricule, objet, motif) : les correspondances sont surlignées.
3. Il ouvre une entrée : date, auteur, adresse IP, action, objet, ancienne et nouvelle valeur, motif, et l'historique de l'objet concerné.
4. Il exporte le résultat filtré au format XLSX.

Aucun résultat : le client le dit et propose d'effacer les filtres ; l'export est indisponible.

Aucune entrée ne peut être modifiée ni supprimée, par aucun acteur, y compris par l'application.

## 5. Modèle de données

### JournalAudit

Hérite de `EntiteBase`, **et non** de `EntiteEcole` : l'école est facultative (actions de l'administrateur de la plateforme, connexions échouées sans compte identifié).

| Attribut | Type | Règle |
| --- | --- | --- |
| `action` | `String` | Code de l'action, par exemple `REFUS_ACCES` ou `PRE_DELIBERATION` |
| `entite` | `String` | Nom de l'entité visée, par exemple `Deliberation` |
| `entiteId` | `Long` | |
| `resume` | `String` | Objet lisible, calculé à l'écriture, par exemple « SJI24-0157 · NGONO Paul : Sous condition → Admis » (255 caractères au plus) **[Proposition]** |
| `motif` | `String` | Facultatif : motif saisi par l'auteur (décision, relèvement, réouverture, suspension…) **[Proposition]** |
| `deliberationId` | `Long` | Facultatif : délibération concernée (décisions, relèvements, notes remplacées, réouvertures, réclamations, PV). Sert au filtre par délibération **[Proposition]** |
| `ancienneValeur` | `String` | Représentation JSON de l'état avant |
| `nouvelleValeur` | `String` | Représentation JSON de l'état après |
| `dateAction` | `LocalDateTime` | UTC |
| `adresseIP` | `String` | |
| `ecoleId` | `Long` | Nul pour les actions de la plateforme |

Association : déclenché par un `Utilisateur` (0..1, M1).

**Le filtre d'isolation ne s'applique pas automatiquement à cette entité** : toute lecture filtre explicitement `ecoleId` sur l'école de l'utilisateur. L'administrateur de la plateforme ne voit que les entrées sans école (validé le 09/12/2026) ; il a `AUDIT_CONSULTER` depuis V11, et A8 limite cette permission aux cibles sans école.

## 6. Règles techniques

- **Non effaçable** : aucune méthode de modification ou de suppression dans le dépôt. Au niveau de la base, **un déclencheur PostgreSQL refuse tout `UPDATE` et tout `DELETE`** sur `journal_audit` (et `TRUNCATE`, par un déclencheur d'instruction), quel que soit l'utilisateur *(décidé le 04/12/2026)*. Les droits du rôle PostgreSQL ne suffiraient pas : l'API se connecte avec un seul utilisateur, propriétaire des tables. Le déclencheur est créé par la migration de la table.
- **Même transaction pour les modifications** : l'entrée est écrite dans la transaction de la modification. Si celle-ci est annulée, l'entrée l'est aussi.
- **Transaction séparée (`REQUIRES_NEW`) pour les refus d'accès et les échecs de connexion**, qui doivent rester tracés même si la requête échoue **[Proposition]**.
- **Contenu** : jamais de mot de passe, de jeton, de secret TOTP ni d'empreinte de mot de passe dans `ancienneValeur` ou `nouvelleValeur`. Les notes peuvent y figurer : BNF03 l'exige.
- **Index** : `(ecole_id, date_action)`, `(entite, entite_id)`, `action`, `(ecole_id, deliberation_id, date_action)` **[Proposition]**.
- **Volume** : une entrée par modification. Pas de journalisation des lectures, sauf les refus.

## 7. Interfaces de service (cahier de conception, §6.1.8)

```java
public interface AuditService {
    void journaliser(String action, String entite, Long entiteId, Object avant, Object apres);
}
```

- Les modules l'appellent depuis leurs services : l'interface `IJournal` du diagramme de composants.
- L'utilisateur, l'école et l'adresse IP sont pris dans le contexte de la requête (Spring Security et `ContexteEcole`), jamais passés par l'appelant.

À ajouter, **décidé le 04/12/2026** (livrés avec la première branche) :
- `journaliserHorsTransaction(...)` : mêmes paramètres que la surcharge ci-dessous, dans une transaction séparée (`REQUIRES_NEW`) ; pour A8, les connexions et l'amorçage ;
- une surcharge `journaliser(String action, String entite, Long entiteId, Long deliberationId, String resume, String motif, Object avant, Object apres)`, utilisée dès que l'action porte sur une délibération ou a un motif.

Ajouté avec CU11 (validé le 09/12/2026), dans une interface distincte `ConsultationJournal` (`AUDIT_CONSULTER`), pour garder `AuditService` sans permission :
- `rechercher(FiltreAudit filtre, int page) : Page<EntreeAudit>` : 50 entrées par page ;
- `lire(Long entreeId) : DetailEntreeAudit` : valeurs avant et après (JSON), historique de l'objet (50 au plus) ;
- `actions() : List<ActionVue>` ;
- `exporter(FiltreAudit filtre) : FichierExport` : le classeur XLSX du résultat filtré (bibliothèque fastexcel, décidé le 09/12/2026).

`FiltreAudit` est un `record` : `du`, `au`, `utilisateurId`, `action`, `entite`, `entiteId`, `deliberationId`, `texte`. La recherche de `texte` porte sur `resume` et `motif`, sans tenir compte de la casse ni des accents (extension PostgreSQL `unaccent`, migration V10, décidé le 09/12/2026). `du` et `au` sont des jours du fuseau de l'école, `au` compris. `EntreeAudit` ajoute à l'entrée le nom de l'auteur, le libellé et la catégorie de l'action.

## 8. Catalogue des actions

Les noms `PRE_DELIBERATION` et `REFUS_ACCES` viennent du cahier de conception. Les autres sont une **[Proposition]**, détaillée dans la section « Journal d'audit » du `SPEC.md` de chaque module :

| Module | Actions |
| --- | --- |
| M1 | `CONNEXION_REUSSIE`, `CONNEXION_ECHOUEE`, `COMPTE_VERROUILLE`, `DECONNEXION`, `REFUS_ACCES`, `COMPTE_*`, `ROLE_*`, `MOT_DE_PASSE_*`, `DOUBLE_AUTHENTIFICATION_REINITIALISEE`, `APPLICATION_AUTHENTIFICATION_CHANGEE`, `LIEN_ACTIVATION_RENVOYE`, `SESSION_FERMEE` |
| M2 | `ECOLE_CREEE`, `ECOLE_MODIFIEE`, `ECOLE_SUSPENDUE`, `ECOLE_REACTIVEE` |
| M3 | `REFERENTIEL_<ENTITE>_<ACTION>` |
| M4 | `REGLE_*`, `PARAMETRES_*` |
| M5 | `IMPORT_VALIDE`, `NOTE_SAISIE`, `NOTE_REMPLACEE`, `NOTE_RAT_CONFIRMEE`, `NOTE_RAT_EXCLUE` (décision 0032) |
| M7 | `PRE_DELIBERATION`, `DECISION_JURY`, `RELEVEMENT_NOTE`, `DELIBERATION_CLOTUREE`, `REOUVERTURE_DEMANDEE`, `REOUVERTURE`, `RECLAMATION_*` |
| M8 | `PV_GENERE`, `PV_SIGNE` |
| M9 | `JOURNAL_EXPORTE` |

Décidé le 09/12/2026 : pas d'énumération `ActionAudit`. Les modules écrivent des chaînes ; un catalogue de lecture (`CatalogueActions`) donne libellé et catégorie, y compris pour `REFERENTIEL_<ENTITE>_<ACTION>`. Un code inconnu s'affiche tel quel, en `AUTRE`.

### Libellés et catégories (validés le 09/12/2026)

L'API fournit le libellé et la catégorie de chaque action (`libelleAction` et `categorieAction` dans chaque entrée, et `GET /api/v1/journal-audit/actions` pour le filtre « Action ») : le client ne tient aucune liste. La catégorie fixe la couleur du badge et du point de la chronologie : `SECURITE` rouge, `NOTE` orange, `DELIBERATION` bleu, `AUTRE` gris.

| Code | Libellé affiché | Catégorie |
| --- | --- | --- |
| `CONNEXION_REUSSIE`, `DECONNEXION` | Connexion, Déconnexion | `AUTRE` |
| `CONNEXION_ECHOUEE`, `COMPTE_VERROUILLE`, `REFUS_ACCES` | Connexion échouée, Compte verrouillé, Refus d'accès | `SECURITE` |
| `COMPTE_*`, `ROLE_*`, `MOT_DE_PASSE_*`, `LIEN_ACTIVATION_RENVOYE`, `SESSION_FERMEE` | Compte créé, Compte déverrouillé, Rôle affecté, Mot de passe réinitialisé, Lien d'activation renvoyé, Session fermée… | `AUTRE` |
| `DOUBLE_AUTHENTIFICATION_REINITIALISEE`, `APPLICATION_AUTHENTIFICATION_CHANGEE` | Double authentification réinitialisée, Application d'authentification changée | `SECURITE` |
| `ECOLE_CREEE`, `ECOLE_MODIFIEE`, `ECOLE_SUSPENDUE`, `ECOLE_REACTIVEE` | École créée, modifiée, suspendue, réactivée | `AUTRE` |
| `REFERENTIEL_<ENTITE>_<ACTION>` | « Entité action », par exemple Classe créée | `AUTRE` |
| `REGLE_*`, `PARAMETRES_*` | Règle créée, Paramètres activés… | `AUTRE` |
| `IMPORT_VALIDE`, `IMPORT_REFUSE` | Import validé, Import refusé | `NOTE` |
| `NOTE_SAISIE`, `NOTE_REMPLACEE`, `RELEVEMENT_NOTE` | Note saisie, Note remplacée, Relèvement de note | `NOTE` |
| `NOTE_RAT_CONFIRMEE`, `NOTE_RAT_EXCLUE` | Note de rattrapage confirmée, exclue (décision 0032) | `NOTE` |
| `PRE_DELIBERATION`, `DECISION_JURY`, `DELIBERATION_CLOTUREE` | Pré-délibération lancée, Décision du jury, Délibération clôturée | `DELIBERATION` |
| `REOUVERTURE_DEMANDEE`, `REOUVERTURE` | Réouverture demandée, Réouverture autorisée | `DELIBERATION` |
| `RECLAMATION_ENREGISTREE`, `RECLAMATION_CLOTUREE` | Réclamation enregistrée, Réclamation close | `AUTRE` |
| `PV_GENERE`, `PV_SIGNE`, `JOURNAL_EXPORTE` | PV généré, PV signé, Journal exporté | `AUTRE` |

## 9. API REST (validée le 09/12/2026)

| Verbe | Route | Permission |
| --- | --- | --- |
| GET | `/api/v1/journal-audit?du=&au=&utilisateurId=&action=&entite=&entiteId=&deliberationId=&texte=` (paginé, 50 par page, du plus récent au plus ancien) | `AUDIT_CONSULTER` |
| GET | `/api/v1/journal-audit/{id}` | `AUDIT_CONSULTER` |
| GET | `/api/v1/journal-audit/actions` | `AUDIT_CONSULTER` : codes, libellés et catégories, pour le filtre « Action » |
| GET | `/api/v1/journal-audit/export?` (mêmes filtres) | `AUDIT_CONSULTER` : classeur XLSX |

Aucune route d'écriture, de modification ou de suppression.

**Export** : un classeur XLSX d'une feuille, avec les filtres appliqués, du plus récent au plus ancien. Colonnes : date et heure (fuseau de l'école), auteur, adresse IP, code et libellé de l'action, entité, identifiant, délibération, objet (`resume`), motif, ancienne valeur, nouvelle valeur. Nom du fichier : école et période, par exemple `journal-audit-SJI-2026-07-01_2026-07-31.xlsx`. Format unique : XLSX. L'export est lui-même journalisé (`JOURNAL_EXPORTE`, avec les filtres et le nombre de lignes).

## 10. Dépendances

| Vers | Pour |
| --- | --- |
| M1 Sécurité | Utilisateur courant |

Appelé par : tous les modules.

## 11. Tests d'acceptation

- Chaque action listée produit une entrée avec l'auteur, la date, l'adresse IP, l'avant et l'après.
- Un refus 403 est journalisé, même si la requête échoue.
- Une connexion échouée est journalisée.
- **T08** : une décision du jury différente de la proposition laisse une entrée avec l'ancienne proposition et la nouvelle décision.
- Une modification annulée (exception) ne laisse pas d'entrée de modification.
- Tentative de mise à jour ou de suppression d'une entrée : impossible, au niveau du dépôt comme de la base. En SQL direct, `UPDATE`, `DELETE` et `TRUNCATE` sur `journal_audit` échouent à cause du déclencheur, même avec l'utilisateur propriétaire de la table.
- `journaliserHorsTransaction` : l'entrée reste après l'annulation de la transaction appelante.
- Isolation : l'auditeur de SJI ne voit aucune entrée de SJM.
- Aucun mot de passe ni jeton dans les entrées.
- Filtre par délibération : seules les entrées de cette délibération sont renvoyées (décisions, relèvements, notes remplacées, réouvertures, réclamations, PV).
- Recherche « sji24-0157 » : trouve « SJI24-0157 » dans l'objet ou le motif.
- L'export XLSX contient exactement les entrées filtrées, avec les dates dans le fuseau de l'école, et laisse une entrée `JOURNAL_EXPORTE`.

## 12. Questions ouvertes

1. Durée de conservation du journal, au regard de la loi n° 2024/017.
2. Un auditeur externe (tutelle, inspection) reçoit-il un compte auditeur, ou seulement l'export XLSX ?
3. ~~Mise en œuvre de la non-effaçabilité en base (droits du rôle PostgreSQL ou déclencheur).~~ Tranchée le 04/12/2026 : déclencheur (section 6).
4. ~~L'administrateur de la plateforme doit-il consulter les entrées sans école ?~~ Tranchée le 09/12/2026 : oui, et seulement celles-là. V11 donne `AUDIT_CONSULTER` au rôle `ADMIN_PLATEFORME` ; A8 refuse cette permission sur toute cible d'une école (BNF13 inchangé).
