# 0010 – Import : bibliothèques de lecture, entité Evaluation dans M3, lien vers la dette sans clé étrangère

- **Date** : 18/12/2026
- **Modules** : M5 Import, M3 Référentiel et maquettes, M6 Moteur de calcul
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M5, section 8 (Apache POI) ; `SPEC.md` de M3, section 7 (`ReferentielService`) ; `SPEC.md` de M6, section 5 (lien `InscriptionPedagogique` → `Dette`)

## Contexte

Avant de développer M5, trois points techniques restaient à trancher :

1. Le `SPEC.md` de M5 propose Apache POI pour les `.xlsx` et Apache Commons CSV pour les `.csv`, « avec l'accord de l'équipe ». Le projet utilise déjà `org.dhatim:fastexcel` pour écrire des classeurs (export du journal, M9), et `fastexcel-reader` dans les tests.
2. Chaque note se rattache à une `Evaluation` (libellé, date, type d'évaluation, session). Le `SPEC.md` de M3 rattache cette entité à M3 et précise qu'elle est souvent créée par l'import des notes, mais M3 a été livré sans elle (aucune table `evaluation`).
3. Une `InscriptionPedagogique` de motif `DETTE` est reliée à une `Dette` de M6, qui n'existe pas encore.

## Décision

1. **Lecture des fichiers : `fastexcel-reader` et Apache Commons CSV.** `fastexcel-reader` passe de la portée `test` à la portée par défaut, pour les `.xlsx` (lecture en flux, peu de mémoire, même version que `fastexcel`). Apache Commons CSV est ajouté pour les `.csv` (UTF-8, BOM toléré, séparateur `;` ou `,` détecté). Apache POI n'est pas ajouté.
2. **`Evaluation` appartient à M3.** Entité `Evaluation` (héritant de `EntiteEcole`) et table `evaluation` créées par une migration de M3, avec la contrainte `sessionCoherente` du `SPEC.md` de M3. `ReferentielService` expose `evaluation(Long typeEvaluationId, Long sessionId, String libelle, LocalDate date)`, qui renvoie l'évaluation existante (même type, même session et même libellé) ou la crée. M5 l'appelle pendant l'import des notes et n'accède jamais aux dépôts de M3.
3. **`inscription_pedagogique.dette_id` sans clé étrangère.** La colonne est créée nullable par M5, sans contrainte. Tant que M6 n'existe pas, une inscription de motif `DETTE` est acceptée sans contrôle du lien (`dette_id` reste vide). La migration de M6 qui crée la table `dette` ajoute la clé étrangère, et M6 relie les inscriptions déjà importées à leur dette.

## Conséquences

- `pom.xml` : `fastexcel-reader` sans portée `test`, et `org.apache.commons:commons-csv` ajouté (lot 1 de M5).
- `SPEC.md` de M5 : bibliothèques (section 8), colonne `dette_id` (section 6), dépendance à M3 pour les évaluations (section 10).
- `SPEC.md` de M3 : `Evaluation` n'est plus « rattachement proposé », méthode `evaluation(...)` ajoutée à `ReferentielService`. La migration de la table `evaluation` est livrée avec le lot « notes » de M5.
- `SPEC.md` de M6 : la migration de `dette` ajoute la clé étrangère `inscription_pedagogique.dette_id` et le contrôle `inscriptionCoherente` pour le motif `DETTE`.
- Jusqu'à M6, l'invariant OCL `inscriptionCoherente` n'est vérifié que pour le motif `NORMAL`.

## Alternatives écartées

- **Apache POI** : environ 15 Mo de dépendances et une lecture plus gourmande en mémoire, pour des fichiers simples (une feuille, des valeurs).
- **CSV lu à la main** : guillemets, séparateurs dans les valeurs et BOM à gérer, sans gain réel.
- **`Evaluation` dans M5** : écart avec le `SPEC.md` de M3 et le cahier de conception ; M6 et M8 liraient alors une donnée de référentiel dans M5.
- **Note reliée directement au type d'évaluation et à la session** : perd le libellé et la date de l'évaluation, prévus par le modèle.
- **Refuser le motif `DETTE` avant M6** : bloquerait l'import des étudiants en reprise de dette.
- **Pas de colonne avant M6** : il faudrait relier après coup des inscriptions sans aucune trace de la dette visée.
