# 0009 – Import : modèles provisoires, fichier en attente, notes après clôture, saisie manuelle

- **Date** : 18/12/2026
- **Modules** : M5 Import (CU03, CU07), M1 Sécurité et accès (permissions)
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M5, section 13 « Questions ouvertes » (questions 1 à 4) ; `SPEC.md` de M1, liste des permissions

## Contexte

Le `SPEC.md` de M5 laissait quatre questions ouvertes, qui bloquaient le développement du module :

1. Les colonnes des modèles d'import doivent reprendre les tables de Saint Jean (`data`, `evaluation`, `type_evaluation`, `enseignement`), mais l'équipe n'a pas encore d'export anonymisé de ces tables.
2. Le fichier téléversé doit être conservé entre l'aperçu (`analyser`) et la validation (`importer`) : ni l'endroit ni la durée n'étaient fixés.
3. Rien ne disait si un import peut apporter une note pour une délibération déjà clôturée.
4. Le modèle prévoit `OrigineNote.SAISIE`, mais aucun cas d'utilisation ne permettait la saisie manuelle d'une note.

## Décision

1. **Modèles provisoires.** L'équipe définit dès maintenant les colonnes de chaque modèle (`TypeDonneesImport`), avec les codes métier comme clés de rattachement (`matricule`, `codeUE`, `codeEC`, codes de niveau et de filière). L'écran de correspondance des colonnes absorbe les écarts avec les exports réels. Les modèles seront ajustés quand les exports anonymisés de SJI seront disponibles.
2. **Fichier en attente stocké en base, 24 heures.** Le contenu du fichier (10 Mo au plus) est enregistré en `BYTEA` dans `import_fichier`, entité qui hérite de `EntiteEcole` (le fichier reste donc isolé par école). Une tâche planifiée supprime au bout de 24 heures les imports non validés. Après validation, le contenu est effacé : seules les métadonnées (nom, empreinte SHA-256, nombres de lignes et d'anomalies) sont conservées, avec la provenance des données.
3. **Note après clôture : refusée, sauf réouverture.** Une ligne qui apporte une note pour une délibération clôturée est rejetée comme anomalie (code `DELIBERATION_CLOTUREE`). Pour corriger une note, il faut d'abord rouvrir la délibération (CU14), ce qui est tracé.
4. **Saisie manuelle de toute note.** Le gestionnaire peut saisir ou corriger à la main n'importe quelle note (`origine = SAISIE`), et pas seulement les notes de rattrapage :
   - la saisie ne modifie jamais une note : elle crée une nouvelle note et appelle `remplacerPar` sur l'ancienne (BNF04), journalisée en `NOTE_REMPLACEE` (ou `NOTE_SAISIE` pour une première note) ;
   - les contrôles sont ceux d'une ligne d'import (section 7 du `SPEC.md` de M5), et la règle 3 s'applique : refus si la délibération est clôturée, sauf réouverture ;
   - une nouvelle permission **`NOTE_SAISIR`** est attribuée au gestionnaire académique ; la saisie des notes RAT reste soumise à `RATTRAPAGE_SAISIR`.

## Conséquences

- `SPEC.md` de M5 : sections 3 à 6 et 8 à 13 mises à jour.
- `SPEC.md` de M1 : `NOTE_SAISIR` ajoutée à la liste des permissions et au rôle de gestionnaire académique. La migration qui l'insère (table des permissions et rôle prédéfini) sera livrée avec M5.
- M5 dépend de M7 pour connaître l'état de la délibération d'un niveau. Tant que M7 n'existe pas, aucune délibération n'est clôturée et le contrôle ne refuse rien.
- Une tâche planifiée (`@Scheduled`) est ajoutée à M5 pour la purge des imports en attente.

## Alternatives écartées

- **Attendre les exports de SJI** : bloque M5, et par conséquent M6 et M7.
- **Fichier sur disque** : impose un volume Docker, sa sauvegarde et son isolation par école, pour des fichiers de 10 Mo au plus.
- **Conserver le fichier source de chaque import validé** : utile comme pièce justificative, mais la provenance et l'empreinte suffisent à la traçabilité (BNF03) ; à revoir si les écoles le demandent.
- **Saisie manuelle limitée au rattrapage** : la correction d'une note isolée aurait imposé de préparer et d'importer un fichier.
