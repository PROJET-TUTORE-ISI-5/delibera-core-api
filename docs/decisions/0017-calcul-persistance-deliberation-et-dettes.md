# 0017 – Calcul : enregistrement des situations avant M7, dettes

- **Date** : 20/12/2026
- **Modules** : M6 Calcul, M5 Import, M7 Délibération
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M6, section 5 (`SituationAcademique` examinée par une `Deliberation` ; décision 0010 reprise : rattachement des inscriptions de motif `DETTE` et contrôle `inscriptionCoherente`) et section 10 (paquet des dépôts)

## Contexte

1. Le lot 4 de M6 enregistre les situations calculées (décision 0014). Le `SPEC.md` rattache chaque situation à une `Deliberation` (M7), avec « une seule version en vigueur par inscription et par délibération ». La table `deliberation` n'existe pas encore.
2. La décision 0010 prévoit que la migration de M6 qui crée la table `dette` ajoute la clé étrangère `inscription_pedagogique.dette_id`, relie les inscriptions de motif `DETTE` déjà importées à leur dette et active le contrôle de ce lien à l'import. Or une dette appartient à une version de situation, et aucune n'existe avant la première clôture d'une délibération.

## Décision

1. **Délibération sans clé étrangère.** `situation_academique.deliberation_id` est obligatoire, sans clé étrangère ; la migration de M7 qui crée `deliberation` l'ajoutera (même principe que `dette_id`, décision 0010). L'unicité de la version en vigueur est garantie par un index unique partiel sur (délibération, inscription annuelle).
2. **Dettes : clé étrangère seulement.** La migration V20 crée `dette` et la clé étrangère `inscription_pedagogique.dette_id` (vers la dette de la situation en vigueur à la clôture). Le rattachement à l'import et le contrôle du motif `DETTE` viennent avec M7, quand des dettes existent. Une inscription `DETTE` sans dette connue (années d'avant Delibera) garde `dette_id` vide.
3. **Dettes reportées.** Chaque situation constate ses propres dettes : une dette antérieure toujours due est copiée (`Dette.reporter()`) dans la nouvelle situation, sans être partagée entre versions.
4. **Paquet des dépôts.** `calcul.repository`, comme les autres modules, au lieu de `calcul.depot` (décision 0014).

## Conséquences

- V20 : `situation_academique`, `resultat_ue`, `resultat_ec`, `dette`, `proposition_decision`, `option_relevement`, `ue_prioritaire`, clé étrangère `fk_inscription_pedagogique_dette`.
- `SituationService` (M7 seul) : `enregistrer` (version 1, ou version suivante de la situation en vigueur, qui ne l'est plus), `enVigueur`, `versions`.
- `PropositionDecision` enregistre sa condition dérogée ; les autres conditions non satisfaites ne sont pas enregistrées, l'explication les décrit.
- À faire avec M7 : clé étrangère `deliberation_id`, `getResultatRetenu()` (décision du jury), lecture des dettes ouvertes de la dernière délibération clôturée, rattachement et contrôle des inscriptions `DETTE` à l'import.

## Alternatives écartées

- **Faire le lot 4 avec M7** : repousse la persistance après la création de `deliberation`, au prix de l'ordre décidé en 0014.
- **Rattachement et contrôle des inscriptions `DETTE` dès ce lot** : sans dette en base, le contrôle ne pourrait rien vérifier, et le rattachement dépend de la délibération clôturée (M7).
