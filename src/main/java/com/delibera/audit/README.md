# M9 – Audit

## Rôle
Tient un journal **non effaçable** des modifications, connexions et refus d'accès (BF15, BNF03, BNF13). Permet sa consultation filtrée et son export par l'auditeur et l'administrateur d'école (CU11).

Spécification : [`SPEC.md`](SPEC.md). Décision : `docs/decisions/0005-socle-audit-et-notifications.md`.

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Écriture du journal (table, déclencheur, `AuditService`) | BF15, BNF03, BNF13 | Terminée (test d'intégration ajouté avec CU11) | feature/audit-journalisation |
| Consulter et exporter le journal | CU11 | Terminée | feature/audit-consultation |

## Routes de l'API
401 sans jeton ; 403 sans `AUDIT_CONSULTER`. Aucune route d'écriture, de modification ni de suppression.

| Verbe | Route | Permission | Réponse | Erreurs |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/journal-audit?du=&au=&utilisateurId=&action=&entite=&entiteId=&deliberationId=&texte=&page=` | `AUDIT_CONSULTER` | 200, 50 par page, du plus récent au plus ancien | 422 `PERIODE_INVALIDE` |
| GET | `/api/v1/journal-audit/{id}` | `AUDIT_CONSULTER` | 200 : entrée, valeurs avant et après (JSON), historique de l'objet | 404 |
| GET | `/api/v1/journal-audit/actions` | `AUDIT_CONSULTER` | 200 : code, libellé, catégorie | — |
| GET | `/api/v1/journal-audit/export?` (mêmes filtres) | `AUDIT_CONSULTER` | 200 : classeur XLSX, `Content-Disposition` `journal-audit-<SIGLE>-<du>_<au>.xlsx` | 422 `PERIODE_INVALIDE` |

## Modèle
- **`JournalAudit`** hérite de `EntiteBase`, pas de `EntiteEcole` : l'école est facultative ; toute lecture (CU11) devra filtrer `ecoleId` explicitement. Entité `@Immutable`, colonnes `updatable = false`.
- **Table `journal_audit`** (`V2__creer_table_journal_audit.sql`) : séquence `journal_audit_seq`, clé étrangère vers `ecole`, colonne `utilisateur_id` sans clé étrangère (table des utilisateurs à venir), quatre index.
- **Déclencheurs** : `UPDATE`, `DELETE` (par ligne) et `TRUNCATE` (par instruction) refusés, SQLSTATE `42501`, quel que soit l'utilisateur PostgreSQL.
- **`JournalAuditRepository`** : `save`, `findById`, des lectures d'agrégats pour la console de la plateforme (CU15) et le fragment `RechercheJournal` (CU11, requêtes Criteria, texte passé en paramètre). Toujours aucune modification ni suppression.
- **Migration V10** : extension `unaccent` et fonction immuable `delibera_normaliser(texte)` (minuscules, sans accents), appliquée des deux côtés du `like`. Pas d'index sur le texte : la recherche est toujours restreinte à une école (index `(ecole_id, date_action)`) ; la fonction immuable permet d'en ajouter un si le volume l'exige.

## Interface de service
| Méthode | Transaction |
| --- | --- |
| `journaliser(action, entite, entiteId, avant, apres)` | Celle de l'appelant (`MANDATORY`) |
| `journaliser(action, entite, entiteId, deliberationId, resume, motif, avant, apres)` | Celle de l'appelant (`MANDATORY`) |
| `journaliserHorsTransaction(…)` | Séparée (`REQUIRES_NEW`) : A8, connexions, amorçage |

`StatistiquesAudit` (`@PreAuthorize("hasAuthority('ECOLE_GERER')")`, appelée par M2 pour la console, CU15) :
- `connexionsParEcoleEtMois(depuis)` : nombre de `CONNEXION_REUSSIE` par école et par mois (UTC) ;
- `connexions(ecoleId, depuis)` : même nombre pour une école ;
- `historique(entite, entiteId, prefixeAction)` : action, date, auteur, résumé et motif, sans les valeurs avant et après.

Auteur (`sub` du JWT), école (`ContexteEcole`) et adresse IP (`getRemoteAddr()`) sont pris du contexte. `avant` et `apres` sont convertis en JSON ; jamais de mot de passe, jeton ni secret TOTP. Résumé tronqué à 255 caractères. Dates en UTC.

## Consultation (CU11)
`ConsultationJournal` (`AUDIT_CONSULTER` sur chaque méthode) :
- **Périmètre** : école du jeton (`ContexteEcole`), filtrée explicitement ; un compte sans école ne voit que les entrées sans école. Une entrée hors périmètre donne 404.
- **Filtres** : `du` et `au` sont des jours du fuseau de l'école (`au` compris), convertis en UTC ; texte cherché dans `resume` et `motif` sans casse ni accents, `%` et `_` cherchés tels quels ; champs vides ignorés.
- **Vues** : `EntreeAudit` ajoute le nom de l'auteur (`AnnuaireUtilisateurs` de M1), `libelleAction` et `categorieAction` (`CatalogueActions`). Le détail rend les valeurs en JSON (une valeur illisible devient du texte) et l'historique de l'objet (même entité et identifiant, 50 au plus).
- **Catalogue** : libellés et catégories du SPEC, section 8 ; `REFERENTIEL_<ENTITE>_<ACTION>` est décrit par règle (« Classe créée ») ; un code inconnu reste tel quel, en `AUTRE`.
- **Export** (fastexcel) : une feuille, colonnes de la section 9, dates dans le fuseau de l'école, cellules tronquées à 32 767 caractères ; journalisé (`JOURNAL_EXPORTE`, filtres et nombre de lignes).

## Codes d'erreur
| Code | Statut HTTP | Situation |
| --- | --- | --- |
| `PERIODE_INVALIDE` | 422 | `du` après `au` |
| `RESSOURCE_INTROUVABLE` | 404 | Entrée inconnue ou d'une autre école |
| `ACCES_REFUSE` | 403 | Permission `AUDIT_CONSULTER` absente |

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `AuditServiceImplTest` | Contexte (auteur, école, IP), absence de contexte, surcharge, JSON, `sub` non numérique, troncature |
| `CatalogueActionsTest`, `RechercheJournalImplTest` | Libellés, catégories, accord des actions du référentiel, code inconnu ; échappement des jokers |
| `ConsultationJournalImplTest` | Période dans le fuseau de l'école, page de 50, période à l'envers, compte sans école, détail (JSON, historique), autre école, export (nom, lignes, dates, troncature, `JOURNAL_EXPORTE`) |
| `JournalAuditIntegrationTest` | PostgreSQL : 401, 403, 200 sur les quatre routes ; isolation SJI/SJM ; recherche sans casse ni accents ; filtres ; détail ; export XLSX et son entrée |
| `JournalAuditTransactionsIntegrationTest` | PostgreSQL : `UPDATE`, `DELETE`, `TRUNCATE` refusés par le déclencheur ; modification annulée sans entrée ; `journaliserHorsTransaction` conservée |
| `EcoleIntegrationTest` (M2) | `StatistiquesAudit` sur PostgreSQL : connexions par mois, historique `ECOLE_*` |


## Écarts avec le SPEC.md
- Pas d'énumération `ActionAudit` : `action` reste une chaîne, décrite par un catalogue de lecture (décision du 09/12/2026).
- Méthodes de CU11 dans `ConsultationJournal`, et non dans `AuditService` : l'écriture reste sans permission, la lecture exige `AUDIT_CONSULTER`.
- `PERIODE_INVALIDE` ajouté (le SPEC ne nomme pas ce refus).
- L'administrateur de la plateforme n'a pas `AUDIT_CONSULTER` (A8 ne lui accorde que `ECOLE_GERER`) : la règle « entrées sans école » est en place mais ne sert pas encore (question ouverte n° 4).
- Index de la section 6 ([Proposition]) créés avec la table, selon la décision 0005 (« table complète »).
