# 0047 – Simulation des seuils et comparaison avec l'année précédente

- **Date** : 29/12/2026
- **Modules** : M7 Délibération (CU05, CU08), M6 Calcul, web, mobile
- **Statut** : acceptée (choix validés le 29/12/2026)

## Contexte

En séance, le jury se demande souvent « et si le seuil était à 42 crédits ? ». Pour le savoir, il fallait modifier la règle hors séance, puis relancer la pré-délibération. Il ne savait pas non plus si la répartition des résultats était inhabituelle par rapport à l'année précédente.

## Décision

1. **Simulation des seuils** :
   - `GET /api/v1/deliberations/{id}/simulation` donne les règles figées de la délibération, avec l'identifiant de chaque condition, et les effectifs actuels par état proposé ;
   - `POST .../simulation` reçoit `{seuils: [{conditionId, valeur, seuilLimite?}]}`.
2. **Calcul.** La règle figée de chaque situation en vigueur est réévaluée en mémoire avec les seuils simulés, selon l'algorithme A5 (`MoteurReglesService.simuler`).
   - Les notes ne sont pas recalculées, car les seuils ne changent pas les crédits. Rien n'est enregistré ni journalisé.
   - Pour distinguer admis et admis après rattrapage, le calcul utilise le contexte de session normale retenu par la situation (décision 0031) : crédits annuels et UE validées en session normale, crédits cumulés corrigés d'autant. La moyenne n'est pas retenue en session normale : on garde celle de la situation. Une situation sans ces données garde son état admis actuel.
   - Les seuils simulés sont contrôlés comme une saisie : `SEUIL_LIMITE_INVALIDE`, `SEUIL_LIMITE_SANS_DEROGATION`. Une condition hors des règles figées est refusée avec `CONDITION_INCONNUE` (422).
3. **Réponse** :
   - les effectifs par état, avant et après ;
   - les étudiants dont la proposition change, triés par nom, avec la décision du jury déjà prise : la simulation ne la modifie pas.

   Pour appliquer un seuil, on modifie la règle hors séance, comme aujourd'hui.
4. **Accès.** `DOSSIER_CONSULTER`, que le jury a par ses droits de jury. La délibération doit être `EN_SEANCE` ou `ROUVERTE`, sinon le refus est `TRANSITION_INTERDITE`.
5. **Comparaison N-1.**
   - La synthèse (`GET .../synthese`) ajoute `anneePrecedente` : la délibération clôturée la plus récente du même niveau, sur une année qui commence avant. On y trouve son année, ses situations en vigueur et sa répartition par résultat retenu (décision du jury, sinon proposition).
   - Le champ est absent s'il n'y a pas de délibération N-1. Il est aussi absent du rapport de clôture et des contrôles, qui n'en ont pas besoin.
   - Le client calcule les taux et l'écart en points.

## Conséquences

- La simulation coûte une évaluation de règle par situation, sans requête par étudiant.
- Une condition sur la moyenne peut donner un départage admis / admis après rattrapage approché (moyenne de session normale non retenue).
