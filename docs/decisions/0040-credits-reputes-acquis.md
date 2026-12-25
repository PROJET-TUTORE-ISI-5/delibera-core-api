# 0040 – Crédits réputés acquis

- **Date** : 25/12/2026
- **Modules** : M4 Règles (jeu de paramètres), M6 Calcul, M7 Délibération, M8 Documents
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M4 (nouveau réglage) ; décision 0013 (crédits cumulés)

## Contexte

Les crédits cumulés additionnent les acquis enregistrés (import historique, équivalences, clôtures de délibérations) et les crédits validés dans l'année. Sans historique importé, un étudiant d'ING4 n'a en cumul que ses crédits d'ING4, et une règle de passage en crédits cumulés le bloque à tort. L'équipe veut que le cursus lui-même tienne lieu de preuve.

## Décision

1. **Un réglage du jeu de paramètres**, `presumerCreditsAnterieurs` (non par défaut), plutôt qu'une option du niveau : il est versionné et figé au lancement de la pré-délibération comme le reste des paramètres (choix de l'équipe).
2. **Niveaux d'avant l'année précédente.** Pour un étudiant de niveau N, les niveaux du même cycle de numéro inférieur à N − 1 sont réputés acquis : `creditsAnnee` par niveau (ING4 : 2 × 60 = 120). Le niveau N − 1 ne l'est pas : ses dettes éventuelles sont réelles et suivies.
3. **Les données enregistrées priment.** Les acquis enregistrés dont l'EC n'est pas dans les maquettes de l'année pour N ou N − 1 portent sur ces niveaux anciens ; ils diminuent la présomption d'autant, sans jamais la rendre négative. Un EC n'est donc jamais compté deux fois.
4. **Redoublant.** Pour un étudiant inscrit `REDOUBLANT`, sans aucun acquis enregistré sur les EC de son niveau, les EC des UE obligatoires de son niveau, ouvertes à sa filière et à sa spécialité, auxquels il n'est pas inscrit cette année sont réputés acquis. C'est « total du niveau − dette », calculé EC par EC (choix de l'équipe). L'hypothèse : un redoublant ne repasse que ce qu'il doit.
5. **Au cumul seulement.** Les crédits réputés acquis s'ajoutent aux crédits cumulés, jamais aux crédits annuels, et ne créent aucun `AcquisEC` : la clôture n'enregistre que les EC réellement validés.
6. **Transparence.** La situation garde la part réputée (`credits_reputes`, `V31`), exposée dans `SituationVue` (`creditsReputes`) et sur le relevé (« dont N réputés acquis »). Le journal de la pré-délibération compte les étudiants concernés (`creditsReputes`).

## Conséquences

- Les jeux de paramètres existants gardent le calcul d'avant (`false`).
- Une inscription pédagogique oubliée pour un redoublant lui donne des crédits réputés : le jury les voit dans le dossier.
- Une école qui fait repasser à un redoublant des EC déjà acquis ne doit pas activer le réglage, ou doit importer ses acquis.
