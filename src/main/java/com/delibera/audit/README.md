# M9 – Audit

## Rôle
Tient un journal **non effaçable** des modifications, connexions et refus d'accès (BF15, BNF03, BNF13). La consultation filtrée (CU11) viendra à l'itération 4.

Spécification : [`SPEC.md`](SPEC.md). Décision : `docs/decisions/0005-socle-audit-et-notifications.md`.

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Écriture du journal (table, déclencheur, `AuditService`) | BF15, BNF03, BNF13 | Terminée (sans test d'intégration) | feature/audit-journalisation |
| Consulter et exporter le journal | CU11 | À faire (itération 4) | — |

## Routes de l'API
Aucune pour l'instant.

## Modèle
- **`JournalAudit`** hérite de `EntiteBase`, pas de `EntiteEcole` : l'école est facultative ; toute lecture (CU11) devra filtrer `ecoleId` explicitement. Entité `@Immutable`, colonnes `updatable = false`.
- **Table `journal_audit`** (`V2__creer_table_journal_audit.sql`) : séquence `journal_audit_seq`, clé étrangère vers `ecole`, colonne `utilisateur_id` sans clé étrangère (table des utilisateurs à venir), quatre index.
- **Déclencheurs** : `UPDATE`, `DELETE` (par ligne) et `TRUNCATE` (par instruction) refusés, SQLSTATE `42501`, quel que soit l'utilisateur PostgreSQL.
- **`JournalAuditRepository`** : `save`, et des lectures d'agrégats pour la console de la plateforme (CU15). Toujours aucune modification ni suppression.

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

## Codes d'erreur
Aucun : pas de route.

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `AuditServiceImplTest` | Contexte (auteur, école, IP), absence de contexte, surcharge, JSON, `sub` non numérique, troncature |
| `EcoleIntegrationTest` (M2) | `StatistiquesAudit` sur PostgreSQL : connexions par mois, historique `ECOLE_*` |

**Pas de test d'intégration** (Docker indisponible) : la migration, le déclencheur et les transactions restent à vérifier sur PostgreSQL (`JournalAuditIntegrationTest`).

## Écarts avec le SPEC.md
- Pas d'énumération `ActionAudit` ([Proposition] de M9) : `action` reste une chaîne.
- Index de la section 6 ([Proposition]) créés avec la table, selon la décision 0005 (« table complète »).
