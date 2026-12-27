# 0043 – Marge du jury pour une condition « = »

- **Date** : 27/12/2026
- **Modules** : M4 Règles (`ConditionRegle`), M6 Calcul (proposition)
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M4 (`atteintSeuilLimite`, question 5)

## Contexte

La marge du jury appliquait l'opérateur de la condition au seuil limite. Pour « crédits cumulés = 120 (dér. 115) », un étudiant à 117 crédits n'était pas dans la marge (117 = 115 est faux) : il était ajourné au lieu d'être à délibérer (constaté en prod, ING2 2027-2028). Avec « = », seul un étudiant à exactement 115 crédits tombait dans la marge.

## Décision

1. **Condition « = »** : le sens de la marge vient de la position du seuil limite (choix de l'équipe). Seuil limite sous la valeur : marge si `observée >= seuil limite`. Au-dessus : marge si `observée <= seuil limite`.
2. **Conditions « >= », « > », « <= », « < »** : inchangées, l'opérateur s'applique au seuil limite (strictness comprise).
3. **Condition « != »** : pas de marge. Un seuil limite y est refusé à l'enregistrement (`SEUIL_LIMITE_INVALIDE`) ; une condition déjà enregistrée ainsi n'ouvre aucune marge.

## Conséquences

- Le changement est dans le moteur, pas dans les règles enregistrées : une délibération en séance garde ses situations, mais un recalcul (après un relèvement) applique la nouvelle marge.
- « >= » reste l'opérateur recommandé pour un seuil de crédits.
