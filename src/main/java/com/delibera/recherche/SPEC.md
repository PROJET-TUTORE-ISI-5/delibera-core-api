# Recherche globale : spécifications

Décision 0050.

## 1. Rôle

Recherche du client web (Ctrl+K) dans l'école active : étudiants, délibérations, comptes et réclamations. Le module n'a ni table ni règle d'accès propre : chaque rubrique reprend la permission et le périmètre de la liste dont elle vient.

## 2. API REST

| Verbe | Route | Permission |
| --- | --- | --- |
| GET | `/api/v1/recherche?q=` → `{etudiants, deliberations, comptes, reclamations}` | Utilisateur d'une école ; chaque rubrique selon sa liste |

| Rubrique | Permission | Champs cherchés | Lien rendu |
| --- | --- | --- | --- |
| Étudiants | `DOSSIER_CONSULTER` | matricule, nom, prénom | dossier le plus récent parmi les délibérations visibles (`deliberationId`, `situationId`), ou nul |
| Délibérations | périmètre et jurys (`GET /deliberations`) | année, niveau, cycle | délibération |
| Comptes | `UTILISATEUR_GERER` | nom, prénom, e-mail | compte |
| Réclamations | `RECLAMATION_TRAITER` ou `REOUVERTURE_AUTORISER` sur la délibération | numéro, matricule, nom | délibération de la réclamation |

Au plus 5 résultats par rubrique. Moins de 2 caractères : résultats vides. Plus de 100 : 400. Compte de la plateforme : 403.

## 3. Tests d'acceptation

`DeliberationIntegrationTest.laRechercheGlobaleSuitLaPermissionDeChaqueRubrique` :
- le consultant trouve l'étudiant, avec son dossier, et la délibération ; il ne voit ni compte ni réclamation ;
- la scolarité trouve la réclamation par son numéro ou par le nom ;
- l'administrateur des comptes trouve les comptes ;
- un texte trop court ou trop long est traité.
