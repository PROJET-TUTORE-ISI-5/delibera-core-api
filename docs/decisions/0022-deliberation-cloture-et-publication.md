# 0022 – Délibération : validation, clôture, publication et dettes antérieures

- **Date** : 21/12/2026
- **Modules** : M7 Délibération, M6 Calcul, M5 Import (acquis)
- **Statut** : acceptée (points 1 et 2) ; proposée (points 3 à 9, choix d'implémentation à valider)
- **Écart avec** : `SPEC.md` de M7 (CU08 : PV généré à la validation)

## Contexte

Le lot 4 de M7 valide et clôture la délibération, enregistre les acquis, prépare les données du PV pour M8 et publie les résultats (CU08). Il reporte aussi les dettes des années précédentes dans le calcul. La décision 0019 a déjà tranché la publication (gestionnaire avec `PV_GENERER`) et la clôture sans PV (M7 prépare les données, M8 les mettra en page).

## Décision

Tranché par l'équipe (21/12/2026) :

1. **Un inscrit sans situation bloque la validation**, comme un dossier à délibérer sans décision : il n'a pas de règle applicable, ou s'est inscrit après la pré-délibération. Le gestionnaire ajoute la règle et relance la pré-délibération avant la séance ; après, il faut une réouverture.
2. **Le rattachement des inscriptions `DETTE` importées (M5) à leur dette**, reporté depuis M6 (décision 0017), fera l'objet d'un petit lot séparé après M7.

Choix d'implémentation **[Proposition]** :

3. **Synthèse** (`GET /deliberations/{id}/synthese`, `DOSSIER_CONSULTER`) : inscrits, situations en vigueur, effectif par résultat retenu, nombre de décisions et de relèvements ; listes des dossiers à délibérer sans décision et des inscrits sans situation ; `validable`.
4. **Validation** (`POST /deliberations/{id}/validation`, `DELIB_VALIDER` : le président par sa qualité de jury, ou un rôle) : en séance ou après réouverture ; refusée avec `DOSSIERS_EN_ATTENTE` (422) si la synthèse n'est pas validable ; sinon `CLOTUREE`, date de clôture, journal `DELIBERATION_CLOTUREE`.
5. **Acquis** : chaque EC validé (crédits acquis > 0) des situations en vigueur devient un `AcquisEC` d'origine `DELIBERATION`, daté du jour dans le fuseau de l'école. Un EC déjà acquis par l'étudiant n'est pas enregistré à nouveau (`uk_acquis_ec`). Les acquis ne dépendent pas de la décision du jury : un étudiant ajourné garde les EC qu'il a validés.
6. **Publication** (`POST /deliberations/{id}/publication`, `PV_GENERER`) : une délibération clôturée et pas encore publiée ; date du jour dans le fuseau de l'école ; journal `RESULTATS_PUBLIES`. La qualité de président donne aussi `PV_GENERER` (décision 0020) : le président peut publier. Une nouvelle clôture, après réouverture, efface la date de publication : les résultats se publient à nouveau.
7. **Données du PV** (`GET /deliberations/{id}/pv/donnees`, `PV_GENERER`, après la pré-délibération) : `record` `DonneesPV` avec règles figées (conditions lisibles, seuil limite), jury (président d'abord), synthèse, résultats retenus de la version en vigueur par ordre alphabétique (nom, prénom, matricule), avec un astérisque (`modifie`) pour une décision différente de la proposition ou un relèvement ; annexes des décisions (proposition d'origine, motif) et des relèvements. M8 les mettra en page sans recalcul.
8. **Dettes antérieures** : pour chaque étudiant, les dettes de sa situation en vigueur dans la plus récente délibération **clôturée** d'une année antérieure (toutes niveaux confondus). Cette situation contient déjà les dettes plus anciennes encore dues (report de M6, A4). M6 retire ensuite celles reprises cette année ou acquises.
9. **Codes** : `DOSSIERS_EN_ATTENTE` (nouveau) ; `TRANSITION_INTERDITE` pour une publication hors `CLOTUREE` ou en double, et pour des données du PV avant la pré-délibération.

## Conséquences

- Pas de migration : les colonnes `date_cloture` et `date_publication` existent depuis V21.
- M6 : `SituationService.dettesEnVigueur(deliberations, etudiants)` et `DetteRepository`.
- `CalculSituations` charge les dettes antérieures pour la pré-délibération et le recalcul après relèvement.
- Audit : nouvelle action `RESULTATS_PUBLIES`.

## Alternatives écartées

- **Clôturer sans les inscrits sans situation** : ils n'auraient ni acquis ni ligne au PV, sans trace de la raison.
- **Acquis seulement pour les admis** : un étudiant ajourné perdrait les EC validés, contraire à la capitalisation des EC.
- **Dettes de toutes les délibérations clôturées** : une dette remboursée une année resterait due d'après une année plus ancienne.
