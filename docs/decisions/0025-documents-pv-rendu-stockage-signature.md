# 0025 – Documents : rendu, stockage et signature du PV

- **Date** : 21/12/2026
- **Modules** : M8 Documents (lot 1), M7 Délibération
- **Statut** : acceptée (points 1 à 4) ; proposée (points 5 à 9, choix d'implémentation à valider)
- **Remplace** : SPEC M8, section 6 (JasperReports et Apache POI)

## Contexte

Le SPEC de M8 prévoyait JasperReports, avec un modèle `.jrxml` par école, et Apache POI pour les XLSX : deux grosses dépendances à faire accepter par l'équipe. Thymeleaf est déjà dans le projet (courriels, M10), comme fastexcel (export du journal, M9). Le SPEC laissait aussi ouverts le stockage des PDF, le moment de la génération et le contenu de la liste des admis.

## Décision

Tranché par l'équipe (21/12/2026) :

1. **Rendu** : un modèle Thymeleaf (XHTML et CSS paginé) par document, converti en PDF par OpenHTMLtoPDF (`io.github.openhtmltopdf:openhtmltopdf-pdfbox`). Le modèle par défaut, `modeles-documents/pv.html`, suit les maquettes Figma ; une école peut avoir le sien, `modeles-documents/<SIGLE>/pv.html`. Les XLSX (lots suivants) utiliseront fastexcel.
2. **Stockage** : les PDF sont écrits dans un dossier configurable (`DELIBERA_DOSSIER_DOCUMENTS`), un volume Docker sauvegardé avec la base. Le chemin relatif est `<école>/<délibération>/<numéro>-v<version>.pdf` ; un fichier écrit n'est jamais remplacé.
3. **Génération à la demande** : `POST /api/v1/deliberations/{id}/proces-verbaux` (PV_GENERER), pendant la séance ou après la clôture. La clôture ne génère pas de PV : M7 n'appelle pas M8, et M8 lit les données préparées par M7 (`DonneesPV`, décision 0022).
4. **Liste des admis** : l'observation « Après rattrapage » seulement, jamais « Décision du jury » (liste affichée publiquement ; question 5 du SPEC, lot 2).

Choix d'implémentation **[Proposition]** :

5. **Versions** : chaque génération crée une version (1, 2, …) qui reprend le numéro de la première. Aucune version n'est supprimée. Le numéro suit le format `<sigle>-PV-<année de la première génération>-<compteur de l'école sur 4 chiffres>`.
6. **Projet** : un PV généré avant la clôture est un projet, marqué comme tel sur le document, et ne se signe pas.
7. **Signature** : seul le président du jury signe, seulement la dernière version, quand la délibération est clôturée et que l'empreinte du contenu correspond encore aux données. Un PV signé ne change plus. Une nouvelle version est refusée (`PV_DEJA_SIGNE`) tant que les résultats n'ont pas changé ; après une réouverture et une nouvelle clôture, elle est permise.
8. **Empreintes** : `empreinteContenu` est le SHA-256 des données du PV en JSON (champs dans l'ordre des `record`), sans la date de publication (publier ne change pas le PV). Elle est imprimée, abrégée, en pied de page. `empreinteSha256` est celle du fichier : elle est vérifiée à chaque téléchargement (`PV_ALTERE` en cas d'écart).
9. **Dates** : elles sont enregistrées en UTC et imprimées dans le fuseau de l'école.

## Conséquences

- Migration V25 : table `proces_verbal`.
- `DeliberationService.portee` (M7) donne à M8 le niveau, le cycle, le statut et le président d'une délibération, pour contrôler l'accès sans dépendre des entités de M7.
- Le Dockerfile crée `/var/lib/delibera/documents` (volume), appartenant à l'utilisateur de l'application.
- Le premier PV après le démarrage prend quelques secondes de plus (chargement des polices) ; ensuite, environ 2 s pour 500 étudiants (BNF06 : moins de 5 s).
- Polices : celles intégrées au PDF (Helvetica) couvrent le français. Un nom avec des caractères hors de l'alphabet latin demandera d'embarquer une police Unicode.

## Alternatives écartées

- **JasperReports** : modèles `.jrxml` peu lisibles, dépendance lourde.
- **PDF en base (`bytea`)** : la base grossit à chaque version.
- **Génération automatique à la clôture** : un échec de mise en page bloquerait la clôture, et M7 dépendrait de M8.
