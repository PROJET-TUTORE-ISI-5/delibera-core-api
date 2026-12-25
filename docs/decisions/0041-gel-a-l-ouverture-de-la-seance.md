# 0041 – Paramètres et règles figés à l'ouverture de la séance

- **Date** : 25/12/2026
- **Modules** : M7 Délibération, M4 Règles
- **Statut** : acceptée
- **Remplace** : le gel au premier lancement de la pré-délibération (T09, `SPEC.md` de M7)

## Contexte

Le premier lancement de la pré-délibération figeait le jeu de paramètres et les règles de passage. Une règle corrigée ensuite ne s'appliquait plus à la délibération, même relancée avant la séance. L'équipe veut qu'une délibération `PRE_DELIBEREE` ne fige plus rien.

## Décision

1. **Tant que la délibération est `EN_PREPARATION` ou `PRE_DELIBEREE`**, chaque lancement de la pré-délibération reprend le jeu de paramètres et les règles actifs. Le rapport indique (`figee`) si ce lancement retient de nouvelles versions.
2. **Le gel a lieu à l'ouverture de la séance.** Elle est refusée (`PRE_DELIBERATION_A_RELANCER`, 422) si les versions actives ne sont plus celles du dernier lancement : autre jeu, autres règles, ou jeu modifié sur place depuis. La délibération garde le verrou du jeu retenu (`parametres_verrou`, `V32`) pour le repérer.
3. **Après l'ouverture** (`EN_SEANCE`, `CLOTUREE`, `ROUVERTE`, `PUBLIEE`…), les versions retenues s'appliquent seules, comme avant.
4. **M4 compte enfin les délibérations qui figent une version** : celles dont la séance est ouverte ou au-delà (requête SQL sur `deliberation`, sans dépendre des entités de M7). Un jeu actif qu'elles ont figé ne se modifie plus sur place : il faut une nouvelle version. Jusqu'ici ce nombre valait toujours 0.
5. `DeliberationVue.versionsFigees` dit si les versions retenues sont figées.

## Conséquences

- Les délibérations déjà en séance ou au-delà gardent leurs versions. Celles qui sont `PRE_DELIBEREE` reprendront les versions actives au prochain lancement.
- Une correction de règle ou de paramètre avant la séance demande une relance de la pré-délibération : la séance le rappelle.
- Le PV, les résultats et le rattrapage lisent les versions retenues dès le premier lancement (`aDesVersions`).
