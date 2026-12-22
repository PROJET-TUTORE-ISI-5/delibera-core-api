# 0032 – Résultats de rattrapage : notes attendues, saisie au tableau, notes signalées

- **Date** : 22/12/2026
- **Modules** : M7 Délibération (CU07), M5 Import, M9 Journal d'audit
- **Statut** : acceptée (choix validés le 22/12/2026)
- **Tranche** : la question 21 de la SPEC d'import (reportée le 21/12/2026)

## Contexte

La maquette a un écran « Résultats de rattrapage » :

- des compteurs (notes attendues, saisies, absences, à saisir, signalées) ;
- un tableau par étudiant et par EC, avec la note de session normale et un champ pour la note de rattrapage ;
- un bandeau « pré-délibération à relancer » ;
- des notes signalées à confirmer ou à exclure ;
- une lecture seule une fois la séance ouverte.

L'API n'avait que l'import `NOTES_RATTRAPAGE` et la saisie d'une note à la fois (`POST /api/v1/notes`), qui demande l'évaluation. Elle ne savait pas quelles notes de rattrapage sont attendues. CU07 veut qu'une note de rattrapage sur un EC déjà validé en session normale soit signalée, pour que le gestionnaire la confirme ou l'exclue (question 21).

## Décision

1. **Notes attendues, déduites du calcul.** Une note est attendue pour un EC d'un étudiant de la délibération si toutes ces conditions sont réunies :
   - l'EC n'est pas acquis en session normale, ni validé ni compensé. On le sait en recalculant en mémoire la situation sans les notes de rattrapage, avec les paramètres figés de la délibération ;
   - la maquette prévoit une évaluation de rattrapage pour l'enseignement ;
   - l'EC n'est pas acquis une année antérieure.

   Toute note de rattrapage active a aussi sa ligne. Avant la première pré-délibération, les paramètres ne sont pas figés : rien n'est attendu (`calculDisponible = false`) et le client invite à lancer la pré-délibération.
2. **Notes signalées.** Une note de rattrapage sur un EC acquis en session normale est `SIGNALEE`, sans bloquer l'import ni la saisie. Le gestionnaire :
   - la **confirme** : elle est gardée (`note.rattrapage_confirme`, migration V27), avec le journal `NOTE_RAT_CONFIRMEE` ;
   - ou l'**exclut** : elle est désactivée sans remplaçante, et le calcul reprend la session normale. Journal `NOTE_RAT_EXCLUE`, avec l'état d'avant.

   Sans action, la règle du calcul s'applique : en mode `REMPLACE_SN`, la note de rattrapage remplace la session normale. Une note confirmée peut encore être exclue avant la séance.
3. **Saisie au tableau.** `POST /api/v1/deliberations/{id}/rattrapage/notes` enregistre jusqu'à 500 notes en une transaction : toutes ou aucune.
   - Chaque inscription pédagogique doit appartenir à un inscrit de l'année et du niveau de la délibération ; sinon, 404.
   - L'évaluation est celle de la note de rattrapage active de l'EC s'il y en a une (par exemple importée sous un autre libellé). Sinon, c'est l'évaluation du type « rattrapage », dans la session de rattrapage de l'année, créée au besoin avec le libellé du type (décision 0010).
   - La saisie reprend celle d'une note (décision 0009) : contrôles, remplacement sans écrasement, `NOTE_SAISIE` ou `NOTE_REMPLACEE`, note identique sans effet.
   - Le bouton « Importer le fichier RAT » de l'écran mène à l'assistant d'import.
4. **Accès.**
   - Lecture : `RATTRAPAGE_SAISIR` ou `DOSSIER_CONSULTER` sur la délibération. Le jury l'a par ses droits de jury (A8).
   - Saisie, confirmation et exclusion : `RATTRAPAGE_SAISIR`, tant que la délibération est `EN_PREPARATION` ou `PRE_DELIBEREE`. Ensuite, le refus porte le code `RATTRAPAGE_CLOS` (422) : une erreur se corrige par une réclamation (CU14).
   - La vue indique `modifiable`.
5. **Pré-délibération à relancer.** La vue compte les notes de rattrapage saisies après la dernière pré-délibération (`notesApresCalcul`). Le client affiche le bandeau ; la relance reste un acte du gestionnaire (CU04).
6. **États d'une ligne** : `A_SAISIR`, `SAISIE` (présent, fraude, dispense), `ABSENTE` (absent, justifié ou non), `SIGNALEE`, `CONFIRMEE`. La confirmation n'est possible que sur une ligne `SIGNALEE`, l'exclusion sur une ligne `SIGNALEE` ou `CONFIRMEE`. Sinon, le refus porte le code `NOTE_NON_SIGNALEE` (422).

## Conséquences

- Nouvelles routes `GET /api/v1/deliberations/{id}/rattrapage`, `POST .../rattrapage/notes`, `POST .../rattrapage/notes/{noteId}/confirmation` et `.../exclusion`. Chacune renvoie la vue à jour.
- Le catalogue du journal ajoute `NOTE_SAISIE`, `NOTE_RAT_CONFIRMEE` et `NOTE_RAT_EXCLUE` (catégorie `NOTE`).
- La lecture recalcule la session normale de chaque étudiant, comme la pré-délibération, sans rien enregistrer. Le coût est celui d'une pré-délibération sans écriture.
- La saisie unitaire `POST /api/v1/notes` et l'import ne vérifient toujours pas le statut de la délibération. L'écran « Résultats de rattrapage » le fait.
