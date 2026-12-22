# 0031 – Statistiques : onglets « UE et rattrapage » et « Décisions du jury »

- **Date** : 22/12/2026
- **Modules** : M8 Documents (CU10), M6 Calcul, M7 Délibération
- **Statut** : acceptée (choix validés le 22/12/2026)
- **Complète** : décision 0028 (statistiques)

## Contexte

La maquette de l'écran Statistiques a trois onglets ; la décision 0028 ne couvre que la vue d'ensemble. Pour les deux autres :

- « UE et rattrapage » compare chaque situation avant et après le rattrapage (crédits annuels, UE validées). Or le calcul sans les notes de rattrapage (A5) était fait en mémoire, pour distinguer `ADMIS` de `ADMIS_APRES_RATTRAPAGE`, puis abandonné ;
- « Décisions du jury » classe les modifications par motif. Or le motif d'une décision est un texte libre.

## Décision

1. **Session normale figée au calcul** : à la pré-délibération et à chaque recalcul, M6 retient ce que la situation aurait été sans les notes de rattrapage : crédits annuels (`situation_academique.credits_annuels_session_normale`) et, pour chaque UE, validée en session normale (`resultat_ue.valide_session_normale`) et présentée au rattrapage (`resultat_ue.presentee_rattrapage` : un EC de l'UE a une note de rattrapage retenue, c'est-à-dire non dispensée). Le second calcul n'est fait que si une note de rattrapage compte ; sinon la session normale donne la même situation. Migration V26 ; les colonnes sont nulles pour les situations calculées avant elle.
2. **Périmètre** : comme la vue d'ensemble (décision 0028) : délibérations figées où l'utilisateur a `STATS_CONSULTER`, filtres année, niveau et filière, chiffres provisoires si une délibération n'est pas clôturée, aucune donnée nominative. Pas de filtre « Session ».
3. **`GET /api/v1/statistiques/rattrapage`** :
   - étudiant au rattrapage : une UE de sa situation est présentée au rattrapage ;
   - UE présentées au rattrapage et, parmi elles, UE validées ; admis grâce au rattrapage (`ADMIS_APRES_RATTRAPAGE`) ;
   - crédits gagnés en moyenne (crédits annuels moins crédits de session normale, sur les étudiants au rattrapage), à une décimale ;
   - issue du rattrapage : résultat retenu des étudiants au rattrapage ;
   - par délibération : crédits annuels moyens avant et après le rattrapage des étudiants au rattrapage, et le seuil des crédits annuels s'il est le même pour toutes les règles figées ;
   - par UE (maquette) : inscrits, présentés au rattrapage, taux de validation en session normale et après rattrapage, du plus faible taux de session normale au plus fort ;
   - `situationsNonRenseignees` : situations calculées avant V26, exclues de l'avant/après et des taux par UE (un recalcul les renseigne).
4. **`GET /api/v1/statistiques/jury`** :
   - cas à délibérer : proposition « à délibérer » ; leur résultat retenu par délibération (« à délibérer » tant que le jury n'a pas statué) ;
   - propositions définitives (autres que « à délibérer ») confirmées ou modifiées (le jury a retenu un autre résultat) ;
   - **nature des modifications** : modifiées avec ou sans relèvement d'une note d'EC de l'étudiant, à la place des motifs de la maquette (pas de catégorie de motif) ;
   - relèvements de note et étudiants concernés ;
   - par délibération : président du jury, seuils et seuils limites des crédits annuels des règles figées, cas examinés, cas admis par le jury, date de clôture.
5. **Export** : inchangé (décision 0028).

## Conséquences

- `CalculService.completerSessionNormale` (M6), appelé par M7 avant l'enregistrement de la situation ; jusqu'à un second calcul par étudiant présenté au rattrapage.
- `ResultatsDeliberation` (M7 → M8) porte en plus le président, la date de clôture, les seuils, et par étudiant les crédits, les relèvements et les résultats d'UE.
- Tests : `CalculServiceImplTest` (session normale retenue), `CalculStatistiquesOngletsTest`, et `DeliberationIntegrationTest.lesStatistiquesSontProvisoires…` (deux routes, sans nom, 403).
