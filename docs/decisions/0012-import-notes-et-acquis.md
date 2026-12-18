# 0012 – Import des notes : évaluation désignée, date, note identique, statuts sans valeur ; année des acquis

- **Date** : 18/12/2026
- **Modules** : M5 Import, M3 Référentiel et maquettes
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M5, section 12 (« second import d'une note sur la même évaluation : l'ancienne devient inactive ») ; CU03, scénario « fichier d'une année antérieure »

## Contexte

Le lot 4 de M5 (import des notes) a laissé quatre choix provisoires (questions ouvertes 12 à 15 du `SPEC.md` de M5), et le lot 5 (acquis) attendait la question 5 :

1. Un EC peut prévoir plusieurs évaluations de même nature (deux CC, décision 0011).
2. L'`Evaluation` créée par l'import prend une date ; plusieurs lignes peuvent en donner une différente.
3. Un réimport complet d'un fichier de notes rejoue des notes inchangées.
4. Les statuts `FRAUDE` et `DISPENSE` pourraient porter une valeur.
5. CU03 exige une année `OUVERTE`, mais prévoit l'import d'acquis d'années antérieures (crédits cumulés sur 2 à 3 ans).

## Décision

1. **Colonne `evaluation`.** Quand l'EC prévoit plusieurs évaluations de la nature de la ligne, la colonne `evaluation` porte le libellé du type d'évaluation de la maquette ; sans elle, la ligne est signalée `TYPE_EVALUATION_AMBIGU`.
2. **Date incohérente signalée.** La date d'une évaluation est la première donnée dans le fichier. Une autre ligne de la même évaluation (même type, même libellé) avec une autre date est signalée `DATE_EVALUATION_INCOHERENTE` et écartée. La date d'une évaluation déjà en base n'est pas modifiée.
3. **Note identique ignorée.** Une ligne dont la valeur (à l'échelle près) et le statut sont ceux de la note active ne crée pas de nouvelle note ni d'entrée `NOTE_REMPLACEE`. Elle compte parmi les lignes importées : sa note est à jour.
4. **Jamais de valeur hors `PRESENT`.** `ABSENT`, `ABSENT_JUSTIFIE`, `FRAUDE` et `DISPENSE` sont sans valeur ; le calcul (M6) les traite selon les règles de M4.
5. **Acquis sur l'année ouverte.** Un fichier `ACQUIS` s'importe, comme les autres, sur l'année `OUVERTE` ; chaque ligne porte l'année d'acquisition (colonne `annee` du modèle), qui peut être antérieure, clôturée ou archivée.

## Conséquences

- `TraitementNotes` : anomalie `DATE_EVALUATION_INCOHERENTE` ; une ligne identique à la note active n'est pas enregistrée. `Note.memeResultat(valeur, statut)`.
- `SPEC.md` de M5 : questions 5 et 12 à 15 tranchées ; le test d'acceptation « second import d'une note » s'entend pour une note différente.
- Le lot 5 (acquis) garde la précondition d'année ouverte du socle.

## Alternatives écartées

- **Colonne dédiée au libellé du type d'évaluation** : distingue le type (« CC1 ») de l'épreuve (« Examen S1 »), au prix d'une colonne de plus à remplir.
- **Ignorer une date différente** : une erreur de saisie passerait sans message.
- **Remplacer une note identique** : chaque réimport complet doublerait l'historique et le journal sans rien changer.
- **Note `FRAUDE` avec valeur** : mélangerait la sanction (règle de M4) et la note.
- **Accepter `ACQUIS` sur une année clôturée** : ouvrirait une exception à la précondition de CU03 pour un seul type.
