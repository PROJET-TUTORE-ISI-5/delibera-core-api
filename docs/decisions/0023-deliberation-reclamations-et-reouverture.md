# 0023 – Délibération : réclamations, réouverture et nouvelle clôture

- **Date** : 21/12/2026
- **Modules** : M7 Délibération, M5 Import (acquis)
- **Statut** : acceptée (points 1 à 4) ; proposée (points 5 à 11, choix d'implémentation à valider)
- **Écart avec** : `SPEC.md` de M7 (CU14 : nouveau PV à la clôture de la réclamation)

## Contexte

Le lot 5 de M7 traite les réclamations déposées après la publication et la réouverture qu'elles motivent (CU14). Une délibération rouverte est corrigée puis clôturée de nouveau : les acquis, les situations et le PV doivent suivre.

## Décision

Tranché par l'équipe (21/12/2026) :

1. **Acquis réalignés à chaque clôture** : les acquis d'origine `DELIBERATION` sont liés à leur délibération (`acquis_ec.deliberation_id`, V24). Une nouvelle clôture ajoute ceux des EC nouvellement validés et retire ceux que les situations en vigueur ne confirment plus.
2. **Recalcul d'un dossier pendant la réouverture** (`POST /situations/{id}/recalcul`) : après l'import d'une note corrigée (M5), un membre du jury ou le gestionnaire (`PREDELIB_LANCER`) recalcule la situation dans une nouvelle version (notes actuelles, relèvements, règle figée), avec un motif et le `verrou` lu.
3. **La réouverture exige une réclamation** : le gestionnaire la demande sur une réclamation reçue, le président l'autorise avec un motif. D'autres réclamations peuvent être traitées pendant la même réouverture.
4. **Le gestionnaire seul enregistre une réclamation** (`RECLAMATION_TRAITER`), reçue de l'étudiant.

Choix d'implémentation **[Proposition]** :

5. **Dépôt** : l'étudiant doit avoir une situation dans la délibération ; l'EC contesté (facultatif, sinon la décision) appartient à sa situation en vigueur. La délibération doit être publiée (`RECLAMATION_INVALIDE`). Délai : dépôt au plus tard le jour de la publication + `delaiReclamationJours` du jeu de paramètres figé ; au-delà, la réclamation est enregistrée puis close `HORS_DELAI`, avec l'issue.
6. **Numéro** : `REC-<année>-<compteur sur 4 chiffres>`, par exemple `REC-2026-2027-0001`, unique dans l'école.
7. **Étapes** : `RECUE` → `EN_INSTRUCTION` (réouverture demandée) ; close `ACCEPTEE` seulement si la délibération a été rouverte depuis le dépôt puis clôturée de nouveau ; `REJETEE` à tout moment. Issue obligatoire. La demande et l'autorisation (motif, date, auteur) sont enregistrées sur la réclamation.
8. **Qui** : demander la réouverture, clore : `RECLAMATION_TRAITER` ; autoriser : `REOUVERTURE_AUTORISER` (le président par sa qualité de jury) ; lister : l'un ou l'autre.
9. **Réouverture** : `CLOTUREE` et publiée → `ROUVERTE`, date de réouverture. Le jury statue, relève ou recalcule comme en séance ; une nouvelle validation clôture à nouveau et efface la publication (décision 0022) : les résultats se publient de nouveau, et le délai de réclamation repart.
10. **Acquis de la délibération elle-même** : un recalcul (relèvement ou recalcul) ignore les acquis que cette délibération a accordés à une clôture précédente. Sinon, un EC validé cette année compterait comme acquis antérieur : il sortirait des crédits annuels.
11. **PV** : les données du PV (`DonneesPV`) listent les réouvertures (date, président, réclamation, matricule, motif). M8 générera le nouveau PV à partir de ces données ; la réclamation se clôt sans attendre M8.

## Conséquences

- Migration V24 : `deliberation.date_reouverture`, `acquis_ec.deliberation_id` (clé étrangère composée, seulement pour l'origine `DELIBERATION`), table `reclamation`.
- M5 : `AcquisEC.deLaDeliberation(...)`, `InscriptionService.acquisDeLaDeliberation` et `retirerAcquis` (acquis d'une délibération seulement).
- Routes : `GET`/`POST /deliberations/{id}/reclamations`, `POST /reclamations/{id}/demande-reouverture`, `POST /deliberations/{id}/reouverture`, `POST /reclamations/{id}/cloture`, `POST /situations/{id}/recalcul`.
- Audit : `RECLAMATION_ENREGISTREE`, `REOUVERTURE_DEMANDEE`, `REOUVERTURE`, `RECLAMATION_CLOTUREE`, et nouvelle action `RECALCUL_SITUATION`.

## Alternatives écartées

- **Ajouter les acquis sans jamais retirer** : un acquis resterait alors que l'EC n'est plus validé.
- **Correction par relèvement seulement** : une note mal reportée se corrige à la source (import M5), pas par une décision du jury.
- **Réouverture d'office par le président** : sans réclamation, la réouverture n'aurait pas d'origine tracée.
