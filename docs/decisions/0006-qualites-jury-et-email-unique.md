# 0006 – Membre et président du jury ne sont pas des rôles ; e-mail unique sur la plateforme

- **Date** : 04/12/2026
- **Modules** : M1 Sécurité et accès (CU12, CU16, A8), M7 Délibération et jury (CU17)
- **Statut** : acceptée
- **Écart avec** : cahier des charges technique (BF21 : six rôles prédéfinis) et cahier d'analyse (§3.5 : matrice des six rôles)

## Contexte

Deux questions ouvertes du `SPEC.md` de M1 :

1. Les rôles prédéfinis « Membre du jury » et « Président du jury » servent-ils seulement de modèles de permissions, sans jamais être affectés ? Le cahier d'analyse les range parmi six rôles prédéfinis, alors que leurs droits ne valent que dans le jury d'une délibération (CU17). Les maquettes Figma (« Rôles et permissions », « Nouvel utilisateur », « Vos accès ») disent : « Membre et président du jury ne sont pas des rôles ».
2. L'e-mail est-il unique sur toute la plateforme, ou seulement dans une école ?

## Décision

1. **Membre et président du jury ne sont pas des rôles.** Il reste quatre rôles prédéfinis : administrateur de la plateforme, administrateur d'école, gestionnaire académique, auditeur. Membre et président sont les deux qualités d'un `MembreJury` (`QualiteJury` de M7), données par la composition du jury (CU17). Ils ne sont ni affectables, ni duplicables, et n'apparaissent pas dans la table des rôles.
2. **Leurs permissions sont fixes**, reprises de la matrice du cahier d'analyse (§3.5) et appliquées par A8 (`permissionsJury`) sur la seule délibération du jury :
   - `MEMBRE` : `DOSSIER_CONSULTER`, `DOSSIER_STATUER` ;
   - `PRESIDENT` : les mêmes, plus `DELIB_VALIDER`, `PV_GENERER`, `REOUVERTURE_AUTORISER`, `STATS_CONSULTER`.

   L'algorithme A8 du cahier de conception omettait `STATS_CONSULTER` pour le président : la matrice du cahier d'analyse prévaut.
3. **L'e-mail est unique sur toute la plateforme**, toutes écoles confondues, car il sert d'identifiant de connexion. Il est enregistré en minuscules, avec une contrainte `unique (lower(email))`.

## Conséquences

- La migration des rôles prédéfinis crée quatre rôles, pas six.
- Les cahiers sont à mettre à jour : BF21 (« quatre rôles prédéfinis, plus deux qualités de jury »), matrice §3.5, algorithme A8.
- Un compte sans aucun rôle peut être désigné dans un jury ; il n'a alors de droits que sur cette délibération.
- Un administrateur d'école qui crée un compte avec une adresse déjà utilisée dans une autre école reçoit `EMAIL_DEJA_UTILISE` : il apprend donc qu'un compte Délibéra existe pour cette adresse. C'est la contrepartie de l'unicité sur la plateforme.

## Alternatives écartées

- **Rôles de jury affectables de façon permanente** : contredit CU17 (droits limités à la délibération du jury) et les maquettes.
- **Rôles de jury gardés comme modèles non affectables dans la table des rôles** : ils apparaîtraient dans l'écran « Rôles et permissions » sans pouvoir être utilisés, ce qui contredit les maquettes.
- **E-mail unique par école** : une même adresse aurait plusieurs comptes ; la connexion par e-mail et mot de passe devrait alors demander l'école.
