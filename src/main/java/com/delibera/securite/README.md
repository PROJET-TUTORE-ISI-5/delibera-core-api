# M1 – Sécurité et accès

## Rôle
Connexion (mot de passe, double authentification), sessions, activation et réinitialisation ; comptes, rôles, permissions et affectations ; contrôle d'accès de chaque requête (algorithme A8).

Spécification : [`SPEC.md`](SPEC.md). Décisions : `docs/decisions/0001` à `0004` et `0006`.

## Fonctionnalités
| Fonctionnalité | Cas d'utilisation | État | Branche |
| --- | --- | --- | --- |
| Modèle de données (tables, entités, dépôts, permissions et rôles prédéfinis) | CU00, CU12, CU16, CU18 | Terminée | feature/securite-modele |
| Connexion, étapes, sessions, renouvellement | CU00 | À faire | — |
| Réinitialisation du mot de passe | CU18 | À faire | — |
| Gestion des utilisateurs, amorçage | CU12, décision 0003 | À faire | — |
| Gestion des rôles | CU16 | À faire | — |
| Contrôle d'accès A8 | — | À faire | — |
| Mon compte | [Proposition] | À faire | — |

## Routes de l'API
Aucune pour l'instant.

## Modèle
Toutes les entités héritent de `EntiteBase`, pas de `EntiteEcole` : l'école est facultative (administrateur de la plateforme, rôles prédéfinis). **Le filtre d'isolation ne s'applique pas** : chaque requête filtre `ecoleId` explicitement (méthodes `…EcoleId…`, `visiblesPar`).

| Entité | Table | Points notables |
| --- | --- | --- |
| `Utilisateur` | `utilisateur` | E-mail en minuscules, index unique `lower(email)` (décision 0006). Verrouillage, mot de passe, secret TOTP et secret en attente. Compose ses `AffectationRole` (`affecter`, `retirerAffectation`) |
| `Role` | `role`, `role_permission` | Prédéfini ⇔ sans école (contrainte `ck_role_predefini`). Code unique par école (`unique nulls not distinct`). `ECOLE_GERER` jamais accordée à une école |
| `Permission` | `permission` | `@Immutable` : les 18 permissions viennent de la migration |
| `AffectationRole` | `affectation_role` | Périmètre `ECOLE` (sans identifiant), `CYCLE` ou `NIVEAU` ; `perimetre_id` sans clé étrangère (décision 0002). `estValide(jour)`, `couvre(cible)` |
| `JetonUtilisateur` | `jeton_utilisateur` | Empreinte SHA-256 unique ; `consommer`, `revoquer` |
| `SessionUtilisateur` | `session_utilisateur` | Empreintes du jeton courant et du précédent ; `estActive`, `renouveler`, `estReemploiTardif`, `revoquer` |

Objet de valeur `Cible(ecoleId, cycleId, niveauId, deliberationId)` ; énumérations `TypePerimetre`, `TypeJeton` (avec sa durée par défaut), `EtapeConnexion`.

**Migrations** : `V4__creer_tables_securite.sql` (tables, séquences, contraintes) et `V5__inserer_permissions_et_roles_predefinis.sql` (18 permissions, 4 rôles prédéfinis : `ADMIN_PLATEFORME`, `ADMIN_ECOLE`, `GESTIONNAIRE_ACADEMIQUE`, `AUDITEUR`). Les libellés des permissions sont provisoires.

## Codes d'erreur (domaine)
`EMAIL_INVALIDE`, `NOM_OBLIGATOIRE`, `PRENOM_OBLIGATOIRE`, `CODE_OBLIGATOIRE`, `LIBELLE_OBLIGATOIRE`, `PERMISSION_RESERVEE_PLATEFORME`, `ROLE_PREDEFINI_NON_MODIFIABLE`, `ROLE_HORS_ECOLE`, `ROLE_INCOMPATIBLE`, `PERIMETRE_INVALIDE`, `DATE_DEBUT_OBLIGATOIRE`, `PERIODE_INVALIDE` (tous `RegleMetierException`, 422).

## Tests
| Classe | Ce qu'elle couvre |
| --- | --- |
| `UtilisateurTest` | E-mail normalisé, verrouillage au 5e échec et reprise du compteur, déverrouillage, mot de passe, secret TOTP en attente, affectations compatibles |
| `RoleTest` | Accorder, retirer, `ECOLE_GERER` refusée, lecture seule des prédéfinis, duplication |
| `AffectationRoleTest` | Période (bornes comprises), `couvre` pour école, cycle et niveau, cohérence du périmètre |
| `JetonUtilisateurTest` | Durées, expiration, usage unique, révocation |
| `SessionUtilisateurTest` | Inactivité 30 min, durée maximale 12 h, révocation, rotation, réemploi après 10 s |

`SecuriteIntegrationTest` (existant) démarre l'application sur PostgreSQL embarqué : les migrations V4 et V5 s'appliquent et la validation Hibernate du schéma passe.

## Écarts avec le SPEC.md
- `enregistrerEchec(maxEchecs, duree, maintenant)` et `changerMotDePasse(empreinte, maintenant)` reçoivent l'heure courante (horloge injectée par les services, comme `Courriel`). `enregistrerEchec` renvoie vrai quand il verrouille le compte, pour l'e-mail « Compte verrouillé ».
- Après la fin d'un verrouillage, le compteur d'échecs repart de zéro au premier nouvel échec.
- `Role.dupliquer(code, libelle, ecoleId)` au lieu de `dupliquer(code)` : la copie a besoin d'un libellé et d'une école.
- Méthodes ajoutées : `Utilisateur.preparerSecretTotp`, `confirmerSecretTotp`, `affecter`, `desactiver`, `reactiver`, `modifier`, `tentativesRestantes` ; `JetonUtilisateur.revoquer` (même colonne `utilise`) ; `SessionUtilisateur.estReemploiTardif`, `enregistrerActivite`, `finAuPlusTard`.
- `Utilisateur.affecter` refuse le rôle de la plateforme à un compte d'école, et tout autre rôle à un compte sans école.
- Jetons et sessions ne sont pas en cascade depuis `Utilisateur` (pas de collection chargée) : ils ont leurs propres dépôts.
