# 0013 – Import des acquis ; absences, dettes, arrondi et paramètres du calcul

- **Date** : 18/12/2026
- **Modules** : M5 Import, M6 Calcul
- **Statut** : acceptée (point 8 provisoire, à confirmer avec SJI et SJM)
- **Écart avec** : aucun ; tranche les questions ouvertes 16 à 19 du `SPEC.md` de M5 et 1 à 4 du `SPEC.md` de M6

## Contexte

Le lot 5a de M5 (import des acquis) a laissé quatre choix provisoires (questions 16 à 19 du `SPEC.md` de M5). Avant d'implémenter M6, quatre questions de son `SPEC.md` attendaient une réponse (1 à 4) ; la question 5 (emplacement des dépôts des résultats) est technique et sera traitée avec M6.

## Décision

### Import des acquis (M5)

1. **Inscription exigée.** Un acquis ne s'importe que pour un étudiant inscrit sur l'année de l'import (`ETUDIANT_NON_INSCRIT` sinon) : l'acquis sert sa délibération, et le périmètre se vérifie sur le niveau de cette inscription.
2. **Année d'acquisition.** Un acquis `IMPORT_HISTORIQUE` porte sur une année strictement antérieure à celle de l'import (`ANNEE_NON_ANTERIEURE` sinon) : les acquis de l'année en cours viennent de sa délibération. Une `EQUIVALENCE` peut porter sur l'année de l'import. Une année postérieure reste signalée `ANNEE_POSTERIEURE`.
3. **Crédits sans maquette.** Quand Delibera n'a pas la maquette de l'année d'acquisition, les crédits du fichier sont acceptés ; quand elle l'a et programme l'EC, les crédits doivent être les siens (`CREDITS_INCOHERENTS`).
4. **Date par défaut.** Sans `date_acquisition`, l'acquis date de la fin de son année d'acquisition.

### Calcul (M6)

5. **Absences et fraude.** Une note `ABSENT_JUSTIFIE` rend l'EC incomplet ; une note `FRAUDE` vaut 0 (algorithme A3, comme proposé par le `SPEC.md` de M6).
6. **Dette reprise.** Une dette reprise et validée compte dans les crédits cumulés, pas dans les crédits annuels du nouveau niveau.
7. **Arrondi.** Les moyennes d'UE et la moyenne annuelle suivent la règle des notes d'EC : `BigDecimal`, deux décimales, `HALF_UP`, une seule fois, à la fin de chaque calcul.
8. **Paramètres de SJI et SJM (provisoire).** En attendant les écoles : `modeMoyenne = PONDEREE_PAR_CREDITS`, `combinaisonCC = MOYENNE`, `traitementAbsence = ZERO`, pour les deux écoles. Ces valeurs servent aux données de démonstration et aux tests ; elles se changent par les paramètres de délibération (M4) sans modifier le code.

## Conséquences

- `TraitementAcquis` : anomalie `ANNEE_NON_ANTERIEURE` ; les autres comportements du lot 5a deviennent la règle.
- `SPEC.md` de M5 : questions 16 à 19 tranchées. `SPEC.md` de M6 : questions 1, 2 et 4 tranchées, question 3 tranchée provisoirement ; les mentions « à confirmer » de la section 6 et de l'algorithme A3 renvoient à cette décision.

## Alternatives écartées

- **Acquis pour un étudiant connu mais non inscrit** : le périmètre ne pourrait plus se vérifier par niveau.
- **Année de l'import admise pour tout acquis** : un acquis historique de l'année en cours doublerait la délibération.
- **Maquette exigée** : obligerait à importer les maquettes des années antérieures, rarement disponibles.
- **Absence justifiée selon `traitementAbsence`, ou comptée 0** : l'étudiant justifié serait pénalisé comme un absent.
- **Dette comptée dans les crédits annuels** : gonflerait les crédits de l'année et fausserait la règle de passage.
- **Pas d'arrondi intermédiaire** : l'affichage et la décision pourraient diverger sur les cas limites (9,995).
