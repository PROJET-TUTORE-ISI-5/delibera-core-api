# 0035 – Filtre du journal par catégorie d'action

- **Date** : 24/12/2026
- **Modules** : M9 Audit (CU11, « Consulter le journal d'audit »)
- **Statut** : acceptée (choix validé le 24/12/2026)

## Contexte

La maquette mobile du journal filtre les entrées par catégorie : Toutes, Délibération, Notes, Sécurité. `GET /api/v1/journal-audit` ne filtrait que par code d'action exact (`action`). Un paramètre `categorie` envoyé par le client était donc ignoré : la liste et le total restaient ceux de toutes les entrées.

## Décision

1. `FiltreAudit` reçoit `categorie` (`SECURITE`, `NOTE`, `DELIBERATION`, `AUTRE`), facultatif.
2. La catégorie d'un code vient du catalogue des actions (`CatalogueActions`), comme pour les badges. Elle n'est pas stockée dans `journal_audit` : aucune migration.
3. `SECURITE`, `NOTE`, `DELIBERATION` : l'action est l'un des codes du catalogue de cette catégorie.
4. `AUTRE` : l'action n'est dans aucune des trois autres catégories. Ce filtre retrouve donc aussi les actions du référentiel et les codes inconnus, que le catalogue range dans cette catégorie.
5. Le filtre se combine avec les autres critères et avec l'export.

## Conséquences

- Ajouter un code au catalogue suffit à le faire entrer dans le filtre de sa catégorie.
- Le client web peut proposer les mêmes puces que le mobile.
