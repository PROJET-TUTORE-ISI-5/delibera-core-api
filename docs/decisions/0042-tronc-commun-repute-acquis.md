# 0042 – Tronc commun réputé acquis à l'entrée d'une filière

- **Date** : 27/12/2026
- **Modules** : M4 Règles (jeu de paramètres), M7 Délibération
- **Statut** : acceptée
- **Complète** : décision 0040 (crédits réputés acquis)

## Contexte

La décision 0040 présume les niveaux d'avant l'année précédente, jamais l'année précédente elle-même, pour ne pas couvrir une dette réelle. En ING3 ISI sans historique importé, l'étudiant n'a donc que 60 crédits d'ING1 présumés. Or entrer dans le premier niveau d'une filière suppose d'avoir franchi le tronc commun.

## Décision

1. **Un second réglage du jeu de paramètres**, `presumerTroncCommun` (non par défaut), indépendant du premier (choix de l'équipe). Versionné et figé avec le jeu (décision 0041).
2. **Premier niveau d'une filière** : le niveau de plus petit numéro parmi ceux que la filière couvre (ISI : ING3). Une filière qui commence au premier niveau du cycle n'est pas concernée.
3. **Ce qui est présumé** : pour un étudiant inscrit au premier niveau de sa filière, tous les niveaux précédents du cycle, l'année précédente comprise (`creditsAnnee` par niveau). Les niveaux d'avant l'année précédente ne sont jamais comptés deux fois si les deux réglages sont actifs.
4. **Ce que Delibera sait manquer n'est jamais présumé** : les dettes ouvertes et les EC repris cette année (motif `DETTE`), chacun au niveau d'où il vient. Une reprise validée compte déjà au cumul ; la présumer aussi la compterait deux fois. Cette règle s'applique aussi aux niveaux présumés par la décision 0040, qui l'ignorait.
5. **Les acquis enregistrés priment** : ceux des EC de l'année précédente (maquettes de l'année) diminuent la présomption de l'année précédente ; les autres, celle des niveaux plus anciens.
6. **Tous les inscrits** au premier niveau de la filière en profitent, admis en parallèle compris : l'admission à ce niveau vaut le tronc commun (choix de l'équipe).
7. Comme pour la décision 0040 : au cumul seulement, aucun `AcquisEC` créé, part réputée visible (`creditsReputes`, « dont N réputés acquis »).

## Conséquences

- Avec les deux réglages, un étudiant d'ING3 ISI qui reprend 6 crédits d'ING2 démarre à 60 + 54 crédits cumulés, plus ce qu'il valide dans l'année.
- Migration `V33` : colonne `presumer_tronc_commun`, à faux pour les jeux existants.
