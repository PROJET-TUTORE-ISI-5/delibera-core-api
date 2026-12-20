# 0015 – Calcul : notes manquantes, EC dispensé, cumul, moyenne annuelle, dossier incomplet

- **Date** : 20/12/2026
- **Module** : M6 Calcul
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M6, règle « crédits cumulés : somme des acquis du cycle » (point 3) ; tranche les questions ouvertes 6 à 11

## Contexte

Les lots 1 et 2 de M6 (algorithmes A3 à A5) ont laissé six choix provisoires (questions 6 à 11 du `SPEC.md` de M6).

## Décision

1. **Note manquante.** Un type d'évaluation sans aucune note (pas même une absence) rend l'EC incomplet ; le dossier est signalé (CU04) jusqu'à l'import ou la saisie de la note.
2. **EC entièrement dispensé.** Un EC dont toutes les évaluations sont dispensées est incomplet : aucune note n'est calculable, le jury tranche (relevé, ou équivalence importée).
3. **Crédits cumulés.** Tous les acquis de l'étudiant comptent (un par EC), plus les nouveaux EC acquis : `AcquisEC` ne porte pas de niveau, et un étudiant reste dans son cycle. À revoir si un étudiant change de cycle.
4. **Moyenne annuelle.** Seules les UE du niveau de l'étudiant comptent, pondérées par leurs crédits ; les UE de dettes reprises n'y comptent pas, et la moyenne est nulle si une UE est incomplète.
5. **Note de rattrapage dispensée.** Une note RAT au statut `DISPENSE` est ignorée : la note de session normale compte, comme sans rattrapage.
6. **Dossier incomplet.** Quand des notes manquent, le calcul propose `A_DELIBERER` avec l'explication « dossier incomplet » : le jury examine le dossier, aucune décision automatique n'est prise.

## Conséquences

- Aucun changement de code : les lots 1 et 2 appliquaient déjà ces choix.
- `SPEC.md` de M6 : questions 6 à 11 tranchées ; README de M6 : marques **[Proposition]** retirées sur ces points.

## Alternatives écartées

- **Note manquante comptée comme absence** : une note oubliée deviendrait un 0 sans que personne le voie.
- **EC dispensé validé sans note, ou exclu du calcul** : crédite ou retire un EC sans décision du jury.
- **Cycle ajouté à `AcquisEC`** : colonne de plus dans le modèle d'import, pour un cas (changement de cycle) encore absent.
- **Toutes les UE suivies dans la moyenne** : mêlerait à la moyenne de l'année des UE d'un niveau antérieur suivies en partie.
- **Note RAT dispensée rendant l'EC incomplet** : bloquerait un dossier pour une note qui ne change rien.
- **État `INCOMPLET` dédié, ou délibération bloquée tant qu'un dossier est incomplet** : ajoute un état au modèle, ou empêche le jury de statuer sur toute la promotion pour un seul dossier.
