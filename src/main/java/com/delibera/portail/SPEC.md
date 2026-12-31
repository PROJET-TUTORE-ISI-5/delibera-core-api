# M10 – Portail étudiant

Décision 0048. Lot 1 : comptes, codes d'activation, connexion. Lot 2 : résultats publiés, relevé, dettes, réclamations.

## Routes du lot 1

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/acces-etudiants?anneeId&niveauId` | `ETUDIANT_ACCES_GERER` sur le niveau |
| POST | `/api/v1/acces-etudiants/codes` `{anneeId, niveauId, tous?}` → PDF | `ETUDIANT_ACCES_GERER` sur le niveau |
| POST | `/api/v1/etudiants/{id}/code-acces` | `ETUDIANT_ACCES_GERER` sur un niveau de l'étudiant |
| POST | `/api/v1/auth/etudiant/activation` `{ecole, matricule, code, motDePasse}` | public |
| POST | `/api/v1/auth/etudiant/connexion` `{ecole, matricule, motDePasse}` | public |
| POST | `/api/v1/auth/etudiant/renouvellement` `{jetonRenouvellement}` | public |
| POST | `/api/v1/auth/etudiant/deconnexion` `{jetonRenouvellement}` | public |
| GET | `/api/v1/etudiant/moi` | jeton étudiant |

## Routes du lot 2 (jeton étudiant)

| Méthode | Route | Contenu |
|---|---|---|
| GET | `/api/v1/etudiant/parcours` | années, les plus récentes d'abord ; `publication` NON_PUBLIE, PUBLIE ou EN_REVISION ; `resultat` (état retenu, crédits, moyenne, notes d'EC, délai de réclamation) seulement si PUBLIE |
| GET | `/api/v1/etudiant/situations/{id}/releve` | relevé PDF d'un résultat publié de l'étudiant |
| GET | `/api/v1/etudiant/dettes` | dettes du dernier résultat publié |
| GET | `/api/v1/etudiant/reclamations` | réclamations de l'étudiant et leur suivi |
| POST | `/api/v1/etudiant/reclamations` `{situationId, resultatEcId?, objet, motif}` | dépôt pendant le délai (201) |

- **Visibilité.** Un résultat est visible quand la délibération est publiée et `CLOTUREE`. Pendant une réouverture, l'année passe « en révision » et le résultat disparaît.
- **Dépôt.** Une situation d'un autre étudiant, ou d'une année non publiée, est introuvable (404). La réclamation déposée n'a pas d'auteur parmi le personnel (`deposeeParEtudiant`, `V37`). Le président du jury et les comptes qui ont `RECLAMATION_TRAITER` sur le niveau sont prévenus par la cloche.

## Codes d'erreur

| Code | Statut | Cas |
|---|---|---|
| `CODE_ACCES_INVALIDE` | 401 | école, matricule ou code faux, code expiré ou employé, compte verrouillé |
| `IDENTIFIANTS_INVALIDES` | 401 | école, matricule ou mot de passe faux, compte verrouillé ou pas activé |
| `ECOLE_SUSPENDUE` | 403 | secret juste, école suspendue |
| `MOT_DE_PASSE_NON_CONFORME` | 422 | politique M1 ; le code reste valable |
| `AUCUN_CODE_A_EMETTRE` | 422 | sans `tous`, tous les inscrits ont un accès actif ou un code en attente |
| `RECLAMATION_HORS_DELAI` | 422 | dépôt après le dernier jour du délai |
| `RECLAMATION_INVALIDE` | 422 | EC d'une autre situation, résultats en révision |
| `ACCES_REFUSE` | 403 | jeton étudiant hors du portail, ou jeton du personnel sur `/api/v1/etudiant/**` |

## Modèle

- `compte_etudiant` (`EntiteEcole`, un par fiche étudiant) : empreinte BCrypt du mot de passe, empreinte SHA-256 du code, son expiration, échecs et verrouillage.
- `session_etudiant` (`EntiteBase`, avec son école) : empreinte du jeton de renouvellement, renouvelé à chaque emploi.
