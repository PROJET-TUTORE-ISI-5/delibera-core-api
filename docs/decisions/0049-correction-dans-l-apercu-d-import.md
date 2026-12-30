# 0049 – Correction des cellules dans l'aperçu d'un import

- **Date** : 30/12/2026
- **Modules** : M5 Import (CU03, CU07), M9 Audit, web
- **Statut** : acceptée (choix validés le 30/12/2026)

## Contexte

L'aperçu d'un import liste les anomalies ligne par ligne. Jusqu'ici, le gestionnaire ne pouvait qu'exclure une ligne fautive, ou corriger le fichier sur son poste et le téléverser à nouveau, puis refaire la correspondance des colonnes.

## Décision

1. **Toute cellule de l'aperçu se corrige** avant la validation, qu'elle soit en anomalie ou non :
   - `PATCH /api/v1/imports/{id}/lignes` reçoit `{corrections: [{ligne, colonne, valeur}], correspondance?}`. `ligne` est le numéro de la ligne dans le fichier (2 : première ligne de données) ; `colonne`, sa position dans le fichier, à partir de 0 ;
   - la valeur du fichier annule une correction ; une cellule hors du fichier est refusée avec `CORRECTION_INVALIDE` (422) ;
   - au plus 500 cellules par appel et 2 000 corrections par aperçu : au-delà, il vaut mieux corriger le fichier.
2. **Recontrôle.** Après chaque correction, les lignes sont recontrôlées avec la correspondance donnée (vide : celle de l'aperçu), et l'aperçu mis à jour est renvoyé, avec `nbCorrections`.
3. **Lecture de toutes les lignes.** L'aperçu ne montre que les 20 premières lignes. `GET /api/v1/imports/{id}/lignes?anomalies=&correspondance=colonne:en-tête&page=&size=` donne les lignes paginées, corrections appliquées. Chaque ligne porte la valeur du fichier de ses cellules corrigées (`valeursFichier`) et ses anomalies.
4. **Validation.** Les corrections remplacent les cellules du fichier. Comme le contenu (décision 0009), elles sont effacées à la validation ; seul leur nombre reste dans l'historique (`ImportVue.nbCorrections`). Elles sont supprimées avec l'aperçu expiré (clé étrangère `on delete cascade`).
5. **Journal.** `IMPORT_CORRIGE` à chaque appel, avec la position des cellules (ligne et en-tête de colonne), **jamais leur valeur** : le journal d'import ne contient pas de note (BNF03). Les notes enregistrées gardent leur propre traçabilité (`NOTE_REMPLACEE`).
6. **Accès** : la permission du type de données de l'import, comme pour la validation.

## Conséquences

- Nouvelle table `import_correction` et colonne `import_fichier.nb_corrections` (migration V38).
- Le client web rend les cellules de l'aperçu modifiables, avec un filtre « lignes en anomalie ».
