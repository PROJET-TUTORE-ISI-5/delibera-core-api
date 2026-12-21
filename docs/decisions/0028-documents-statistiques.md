# 0028 – Documents : statistiques et export XLSX

- **Date** : 21/12/2026
- **Modules** : M8 Documents (lot 4), M7 Délibération
- **Statut** : proposée (choix d'implémentation à valider)
- **Complète** : décisions 0025 (documents) et 0026 (classeur des listes)

## Contexte

CU10 : taux d'admission et répartition des résultats retenus, par niveau, filière et année, avec des filtres ; export XLSX (« Synthèse », « Par niveau », « Par filière », « Décisions du jury ») ; chiffres provisoires sur une délibération en cours. `STATS_CONSULTER` vient d'un rôle (périmètre école, cycle ou niveau) ou de la qualité de président du jury : l'accès se décide délibération par délibération.

## Décision **[Proposition]**

1. **Source** : `ClotureService.resultats(anneeId, niveauId)` (M7) donne les résultats retenus (décision du jury, sinon proposition) des situations en vigueur des délibérations figées, c'est-à-dire pré-délibérées ou au-delà. Une délibération en préparation n'a pas de résultat à compter.
2. **Accès** : M8 garde les délibérations du filtre où l'utilisateur a `STATS_CONSULTER` (A8 par délibération). Si le filtre en trouve mais qu'aucune n'est accessible : 403, refus journalisé. Si le filtre n'en trouve aucune : statistiques vides.
3. **Indicateurs** :
   - effectif : situations en vigueur ;
   - délibérés : résultat retenu autre que « à délibérer » ;
   - admis : `ADMIS` et `ADMIS_APRES_RATTRAPAGE` ;
   - taux d'admission : admis / délibérés, en pourcentage à une décimale, nul sans délibéré ;
   - répartition par résultat retenu ;
   - nombre de situations sur lesquelles le jury a statué.
4. **Vues** : synthèse de toutes les délibérations retenues, une ligne par délibération (année et niveau), une ligne par délibération et filière (code ; « Sans filière » pour un niveau commun). Le filtre de filière ne garde que ses étudiants.
5. **Provisoire** : une ligne est provisoire si sa délibération n'est pas clôturée ; la synthèse l'est si l'une d'elles ne l'est pas.
6. **Export XLSX** : comme les listes (décision 0026), titre et source en lignes 1 et 2, en-têtes en ligne 4 figés, nombres enregistrés comme nombres, taux par formule (`(admis + admis après rattrapage) / délibérés`, format pourcentage). La source cite les délibérations, la date de génération et, au besoin, « chiffres provisoires ».
7. **« Décisions du jury »** : matricule, nom, prénom, proposition, décision, motif, des situations sur lesquelles le jury a statué, pour les seules délibérations où l'utilisateur a aussi `DOSSIER_CONSULTER`. Sans aucune, la feuille n'existe pas.
8. **Journal** : l'export est journalisé (`STATISTIQUES_EXPORTEES`, avec le filtre, les délibérations et la présence de la feuille nominative) ; la consultation, sans donnée nominative, ne l'est pas.

## Conséquences

- Pas de migration ni de stockage.
- La question ouverte 4 du SPEC (indicateurs attendus au-delà du taux et de la répartition) reste ouverte.
