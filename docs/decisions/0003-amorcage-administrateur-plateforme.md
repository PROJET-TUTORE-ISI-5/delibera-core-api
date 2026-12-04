# 0003 – Amorçage du premier administrateur de la plateforme

- **Date** : 04/12/2026
- **Modules** : M1 Sécurité et accès, M2 Écoles clientes (CU15), M10 Notifications
- **Statut** : acceptée
- **Écart avec** : aucun cas d'utilisation des cahiers ne crée l'administrateur de la plateforme ; ajout d'un mécanisme technique

## Contexte

L'administrateur de la plateforme est un compte sans école, seul à détenir `ECOLE_GERER`. Il crée les écoles et leur premier administrateur (CU15). Mais rien ne le crée lui-même : il faut déjà être administrateur de la plateforme pour utiliser CU15. Une base neuve (développement, production, tests) n'a donc aucun moyen d'être utilisée.

## Décision

1. **Création au démarrage de l'API**, après les migrations Flyway, à partir de trois variables : `DELIBERA_ADMIN_EMAIL`, `DELIBERA_ADMIN_PRENOM`, `DELIBERA_ADMIN_NOM` (propriétés `delibera.amorcage.*`).
2. **Une seule fois** : dès qu'un administrateur de la plateforme existe, les variables sont ignorées, même si l'adresse change.
3. **Aucun mot de passe dans l'environnement** : le compte est créé en attente d'activation, et un lien d'activation de 72 h part par M10, comme pour tout compte (CU12).
4. **Reprise** : tant que le compte n'est pas activé, chaque démarrage sans lien valide en émet un nouveau (SMTP indisponible, lien expiré).
5. **Démarrage jamais bloqué** : variable absente, adresse invalide ou déjà prise par un compte d'école donnent un message dans les journaux (sans l'adresse), pas un échec.
6. **Pas de double authentification exigée** pour l'administrateur de la plateforme : le réglage `Ecole.doubleAuthentification` ne s'applique pas à un compte sans école, et l'équipe a choisi de ne pas la lui imposer.

Le détail est dans `src/main/java/com/delibera/securite/SPEC.md` (section 4, « Amorçage : premier administrateur de la plateforme »).

## Conséquences

- Le branchement se fait avec la gestion des comptes : création du compte et du lien d'activation (CU12) et envoi par M10.
- `.env.example` documentera les trois variables, et le dépôt `infra` devra les fournir sur l'instance (variables Terraform, par exemple `api_admin_email`, `api_admin_prenom`, `api_admin_nom`).
- Le compte le plus puissant de la plateforme est protégé par son seul mot de passe (politique de mot de passe) et le verrouillage après 5 échecs. Ce choix pourra être revu ; un réglage `delibera.securite.double-authentification-plateforme` suffirait alors.
- Question restée ouverte : la création d'un deuxième administrateur de la plateforme.

## Alternatives écartées

- **Mot de passe initial dans l'environnement** (`DELIBERA_ADMIN_MOT_DE_PASSE`, à changer à la première connexion) : ne dépend pas du SMTP, mais ajoute un secret à générer, transmettre et protéger sur l'instance.
- **Migration Flyway de données** : l'adresse de l'administrateur serait écrite dans le dépôt (donnée personnelle, loi n° 2024/017), et une migration ne peut pas envoyer de lien d'activation.
- **Commande à lancer à la main sur l'instance** : demande un accès SSH et un mode de lancement particulier de l'image ; afficher le lien à l'écran l'écrirait dans les journaux du conteneur.
