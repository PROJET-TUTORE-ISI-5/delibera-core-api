# 0005 – Socle du journal d'audit et des notifications dès l'itération 1

- **Date** : 04/12/2026
- **Modules** : M9 Audit, M10 Notifications (utilisés par M1 dès l'itération 1)
- **Statut** : acceptée
- **Écart avec** : feuille de route (M9 prévu à l'itération 4, M10 sans itération) ; cahier de conception §6.1.8 (`NotificationService.envoyer(Courriel)`) ; `SPEC.md` de M10 (« le module n'a pas d'entité ») ; nouvelle dépendance Maven

## Contexte

Dès l'itération 1, M1 doit journaliser (connexions, refus d'accès, gestion des comptes : BNF03, BNF13) et envoyer des courriels (activation, réinitialisation, compte verrouillé). Or CU11 (consultation du journal) est prévu à l'itération 4, et M10 n'a pas d'itération.

Trois choix techniques restaient ouverts :
- la non-effaçabilité du journal en base (question ouverte n° 3 de M9) ;
- le sort d'un courriel en attente quand l'API redémarre (elle redémarre à chaque déploiement) ;
- la production des modèles HTML et texte des maquettes Figma.

## Décision

1. **M9 en deux temps.** `feature/audit-journalisation` (itération 1) livre l'écriture : table `journal_audit` complète, déclencheur de non-effaçabilité, `AuditService.journaliser`, sa surcharge et `journaliserHorsTransaction` (`REQUIRES_NEW`). CU11 (recherche, export, routes) reste à l'itération 4.
2. **Non-effaçabilité par déclencheur PostgreSQL** : `UPDATE`, `DELETE` et `TRUNCATE` refusés sur `journal_audit`, quel que soit l'utilisateur. Les droits du rôle ne suffiraient pas : l'API utilise un seul utilisateur, propriétaire des tables.
3. **M10 en deux temps.** `feature/notification-envoi` (itération 1) livre la file d'envoi et les courriels d'activation, de réinitialisation et de compte verrouillé. La désignation dans un jury suit avec CU17.
4. **File d'envoi en base** (entité `Courriel`, table `courriel`) : la demande est écrite dans la transaction de l'appelant (aucun courriel pour une opération annulée) ; une tâche planifiée envoie et retente (1, 5 puis 15 min), avec `SELECT … FOR UPDATE SKIP LOCKED`. Rien n'est perdu au redémarrage.
5. **Liens protégés** : les variables du modèle, qui contiennent les liens à jeton, sont chiffrées en AES-256-GCM (`DELIBERA_CLE_CHIFFREMENT`, la même clé que les secrets TOTP de M1) et effacées dès l'envoi réussi ou l'abandon. La ligne reste comme trace, sans contenu.
6. **Interface** : `NotificationService.envoyer(DemandeCourriel)`. Le `record` du cahier (`Courriel`) est renommé `DemandeCourriel`, puisque `Courriel` désigne désormais l'entité de la file.
7. **Modèles Thymeleaf** : nouvelle dépendance `spring-boot-starter-thymeleaf` (accord donné avec cette décision, `AGENT.md` §12). Un modèle HTML (600 px) et un texte brut par courriel, dans `src/main/resources/modeles-courriel/`.

Le détail est dans `src/main/java/com/delibera/audit/SPEC.md` et `src/main/java/com/delibera/notification/SPEC.md`.

## Conséquences

- Ordre de livraison : école (modèle) → audit (journalisation) → notifications (envoi) → modèle de sécurité → connexion → contrôle d'accès → cycles et niveaux → gestion des utilisateurs…
- Nouvelles variables d'environnement, à documenter dans `.env.example` et à fournir par le dépôt `infra` : `DELIBERA_MAIL_EXPEDITEUR`, `DELIBERA_CLE_CHIFFREMENT` (32 octets aléatoires, en base64).
- La question ouverte n° 3 de M10 (trace des envois) est tranchée ; une nouvelle question porte sur la durée de conservation des lignes de la file (adresses e-mail, loi n° 2024/017).
- Le cahier de conception est à mettre à jour (§6.1.8 : `NotificationService.envoyer(DemandeCourriel)` ; entité `Courriel` dans M10).

## Alternatives écartées

- **Droits PostgreSQL** pour le journal : demandent un second rôle et un second mot de passe, en local, sur l'EC2 et dans le dépôt `infra`.
- **Envoi et nouvelles tentatives en mémoire** (`@Async`) : un courriel en attente est perdu à chaque redéploiement.
- **Moteur de modèles maison** : évite une dépendance, mais l'échappement HTML et le rendu restent à écrire et à tester.
- **Jeton régénéré au moment de l'envoi** (pour ne rien stocker) : obligerait M10 à appeler M1, d'où une dépendance circulaire.
