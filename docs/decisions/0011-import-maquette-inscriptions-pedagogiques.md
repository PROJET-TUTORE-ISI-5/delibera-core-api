# 0011 – Import de la maquette et des inscriptions aux enseignements

- **Date** : 18/12/2026
- **Modules** : M5 Import, M3 Référentiel et maquettes
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M5, sections 6 et 7 (modèle provisoire `MAQUETTE`, invariant `inscriptionCoherente`) ; décision [0010](0010-import-lecture-evaluation-dette.md), point 3 (contrôle du motif `DETTE` avant M6)

## Contexte

Le lot 3 de M5 (import de la maquette, puis des inscriptions aux enseignements) a fait apparaître trois questions (questions ouvertes 9 à 11 du `SPEC.md` de M5) :

1. Une ligne de maquette peut citer une UE ou un EC absents du catalogue de M3, ou une UE déjà programmée au même niveau et au même semestre.
2. Le modèle provisoire de la maquette ne permet ni de déclarer une UE optionnelle, ni de distinguer deux évaluations de même nature dans un EC (deux CC, par exemple).
3. Une inscription de motif `DETTE` doit désigner un enseignement de l'année, mais un même EC peut être programmé dans plusieurs UE, niveaux ou semestres.

## Décision

1. **UE et EC inconnus ajoutés au catalogue ; UE déjà programmée jamais modifiée.** L'import crée l'UE ou l'EC avec le libellé du fichier ; une UE ou un EC connus sont repris tels quels. Une UE déjà programmée au même niveau et au même semestre est signalée `MAQUETTE_EXISTANTE` ; sa modification passe par les écrans de M3.
2. **Deux colonnes facultatives dans le modèle `MAQUETTE`.** `libelle_evaluation` (libellé unique dans l'EC, le type par défaut) et `obligatoire` (`OUI` ou `NON`, `OUI` par défaut). Une UE dite obligatoire et optionnelle selon les lignes est signalée `OBLIGATOIRE_INCOHERENT` ; une valeur illisible `OUI_NON_INVALIDE`.
3. **Une dette se rattache à un niveau antérieur.** Pour le motif `DETTE`, seuls les enseignements d'un niveau du même cycle et de numéro inférieur à celui de l'étudiant sont candidats. Aucun candidat : `ENSEIGNEMENT_INTROUVABLE` ; plusieurs : `ENSEIGNEMENT_AMBIGU`. `InscriptionPedagogique.verifier` applique cette règle.

## Conséquences

- `TypeDonneesImport` : colonnes facultatives `libelle_evaluation` et `obligatoire` du modèle `MAQUETTE`.
- `TraitementMaquette` : UE optionnelle et contrôle de cohérence de la colonne `obligatoire`.
- `TraitementInscriptionsPedagogiques` et `InscriptionPedagogique` : règle du niveau antérieur pour le motif `DETTE`. L'invariant `inscriptionCoherente` est donc vérifié en partie pour `DETTE` avant M6 (niveau antérieur) ; le lien à la dette elle-même reste pour M6 (décision 0010).
- `README.md` et `SPEC.md` de M5 : questions 9 à 11 tranchées.

## Alternatives écartées

- **Exiger la saisie de l'UE et de l'EC dans M3 avant l'import** : plus strict contre les fautes de frappe, mais impose une double saisie à la première mise en place de l'année.
- **Remplacer par import une UE déjà programmée tant qu'aucune note n'y est rattachée** : plus souple, mais une erreur de fichier écraserait une maquette validée.
- **Toute UE importée obligatoire, sans `libelle_evaluation`** : les UE optionnelles et les EC à deux CC ne pourraient pas être importés.
- **Préférer l'enseignement hors du niveau de l'étudiant, sans l'exiger** : accepterait une dette sur un niveau supérieur ou sur le niveau même de l'étudiant.
- **Colonne `code_ue` dans le modèle des inscriptions** : lève l'ambiguïté, mais ajoute une colonne que les scolarités devraient renseigner pour chaque dette.
