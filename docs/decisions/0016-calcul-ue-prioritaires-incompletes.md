# 0016 – Calcul : UE incomplètes et UE prioritaires

- **Date** : 20/12/2026
- **Module** : M6 Calcul
- **Statut** : acceptée
- **Écart avec** : aucun ; tranche la question ouverte 12 du `SPEC.md` de M6

## Contexte

L'algorithme A7 (UE prioritaires) classe les UE non validées du niveau par écart à la note de validation. Une UE incomplète (notes manquantes) n'a pas de moyenne, donc pas d'écart mesurable.

## Décision

Une UE incomplète est écartée des candidates d'A7 : seules les UE notées sont proposées. Le dossier est déjà signalé incomplet au jury (décision 0015).

## Conséquences

- Aucun changement de code : le lot 3 appliquait déjà ce choix.
- `SPEC.md` de M6 : question 12 tranchée ; README de M6 et `CasCritiquesServiceImpl` renvoient à cette décision.

## Alternatives écartées

- **Proposer l'UE incomplète en dernier** : recommanderait une UE dont on ignore la situation.
- **Écart égal à la note de validation** (moyenne comptée 0) : traite des notes manquantes comme des zéros, ce que la décision 0015 refuse.
