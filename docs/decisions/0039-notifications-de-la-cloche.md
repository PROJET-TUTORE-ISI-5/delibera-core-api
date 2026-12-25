# 0039 – Notifications de la cloche

- **Date** : 25/12/2026
- **Modules** : M10 Notifications (appelé par M7 Délibération et M8 Documents)
- **Statut** : acceptée
- **Écart avec** : décision 0005 (M10 limité aux courriels) ; décision 0015 du front (cloche visuelle, sans effet) ; `SPEC.md` de M10

## Contexte

La barre supérieure du web affiche une cloche sans effet, et le mobile la masque, faute de route M10. L'équipe veut une cloche fonctionnelle sur le web et le mobile.

## Décision

1. **Événements retenus** (choix de l'équipe : jury, réclamations, résultats publiés). On ne se notifie jamais de sa propre action.

   | Type | Événement | Destinataire |
   | --- | --- | --- |
   | `JURY_DESIGNATION` | Désignation dans un jury | La personne désignée (en plus du courriel) |
   | `SEANCE_OUVERTE` | Séance ouverte | Chaque membre du jury |
   | `PV_A_SIGNER` | PV définitif généré (hors projet) | Le président du jury, seul signataire |
   | `RESULTATS_PUBLIES` | Résultats publiés | Chaque membre du jury |
   | `RECLAMATION_ENREGISTREE` | Réclamation enregistrée dans le délai | Le président du jury |
   | `REOUVERTURE_DEMANDEE` | Réouverture demandée | Le président du jury, qui l'autorise |
   | `REOUVERTURE_AUTORISEE` | Réouverture autorisée | La personne qui l'a demandée |
   | `RECLAMATION_CLOTUREE` | Réclamation acceptée ou rejetée | La personne qui l'a enregistrée |

2. **Table `notification`** (`V30`), une ligne par destinataire, rattachée à l'école. Le titre et le message sont rédigés à la création, en français ; `deliberation_id` permet aux clients d'ouvrir le suivi de la délibération. Aucune donnée d'étudiant n'y figure, hors l'objet de la réclamation saisi par le gestionnaire.
3. **Écriture dans la transaction de l'appelant**, comme les courriels : une opération annulée ne laisse aucune notification.
4. **Conservation : 15 jours** (choix de l'équipe). Une tâche planifiée les supprime chaque nuit à 3 h 30 (`delibera.notification.purge`).
5. **Routes** `/api/v1/notifications`, sans permission : chacun ne lit que les siennes. Liste paginée (50 par page au plus), nombre de non lues, marquer une notification ou toutes comme lues. Un compte de la plateforme, sans école, reçoit 403.
6. **Pas de temps réel** : les clients interrogent le nombre de non lues (le web toutes les 60 s, le mobile au retour au premier plan).

## Conséquences

- Le front branche la pastille et un panneau sur la cloche (fin de la décision 0015 du front) ; le mobile affiche la cloche.
- D'autres événements (imports, etc.) s'ajoutent par un nouveau `TypeNotification` et un appel à `ClocheService.notifier`.

## Alternatives écartées

- **Notifications poussées (WebSocket, push mobile)** : infrastructure en plus pour un besoin couvert par une interrogation périodique.
- **Destinataires par permission** (tous les gestionnaires, par exemple) : trop de bruit ; on vise la personne qui doit agir.
