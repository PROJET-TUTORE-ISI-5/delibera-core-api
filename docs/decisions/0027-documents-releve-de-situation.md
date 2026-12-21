# 0027 – Documents : relevé de situation

- **Date** : 21/12/2026
- **Modules** : M8 Documents (lot 3), M7 Délibération
- **Statut** : acceptée (validée le 21/12/2026)
- **Complète** : décisions 0025 (rendu) et 0022 (données préparées par M7)

## Contexte

Le SPEC de M8 décrit le relevé de situation : identité, synthèse, UE par semestre avec sous-totaux, dettes, motif quand la décision fait suite à une réclamation, et la mention « seul le PV signé fait foi ». Il se génère pour une version donnée de la situation, par défaut celle en vigueur. `DossierVue` (M7) n'a ni le semestre des UE, ni la réclamation à l'origine d'une version.

## Décision

1. **Données préparées par M7** : `DossierService.donneesReleve(situationId, version)` (DOSSIER_CONSULTER) renvoie `DonneesReleve`, comme `DonneesPV` pour le PV. M8 les met en page sans recalcul.
2. **Route** : `GET /api/v1/situations/{id}/releve?version=`. `{id}` désigne n'importe quelle version de la situation de l'étudiant ; `version` choisit le numéro, celle en vigueur par défaut. Une version inconnue donne 404.
3. **Destiné à l'étudiant** : le relevé ne contient ni le motif du jury, ni les options de relèvement, ni les relèvements. Il donne le résultat retenu, la décision du jury avec sa date et, pour un admis sous condition, les UE exigées.
4. **Réclamation** : si une réouverture autorisée sur une réclamation de l'étudiant a précédé le calcul de la version, le relevé en donne le numéro, l'objet et l'issue (une fois la réclamation close).
5. **Résultat d'une UE** : « Validée », « Partielle (EC capitalisés) » (non validée, mais des EC apportent des crédits), « Non validée » ou « Incomplète » (des notes manquent). « Validée après rattrapage », prévue par le SPEC, n'est pas affichée : les résultats enregistrés ne disent pas si une UE n'a été validée que grâce au rattrapage. Le 21/12/2026, il a été décidé de ne pas l'enregistrer pour l'instant.
6. **Sous-totaux** : par semestre et pour l'année, calculés à la mise en page à partir des résultats d'UE : crédits obtenus sur crédits des UE, moyenne des UE pondérée par leurs crédits (UE sans moyenne exclues).
7. **Provisoire** : avant la clôture, le relevé porte la mention « Situation provisoire ».
8. **PV de référence** : la dernière version signée du PV (numéro, version, date de signature), sinon « PV non signé ».
9. **Non stocké, non journalisé** : le relevé se génère à chaque demande, comme la consultation du dossier, qui n'est pas journalisée non plus.

## Conséquences

- Pas de migration.
- Modèle `modeles-documents/releve.html`, remplaçable par école.
- « Validée après rattrapage » par UE n'est pas enregistrée au calcul (M6) ; à reprendre dans un lot dédié si les écoles le demandent.
