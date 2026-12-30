# 0051 – Notifications push (mobile, puis web)

- **Date** : 30/12/2026
- **Modules** : M10 Notifications, mobile, web
- **Statut** : acceptée (choix validés le 30/12/2026)

## Contexte

La cloche (décision 0039) n'avertit que dans l'application ouverte : le web relit le nombre de non lues toutes les 60 s, le mobile à l'ouverture. Un membre de jury désigné, ou un président qui doit signer le PV, ne le sait pas tant qu'il n'ouvre pas Délibéra.

## Décision

1. **Ce qui est poussé.** Chaque nouvelle notification de la cloche, une seule fois.
   - Le message reprend son **titre tel quel** et son **texte détaillé**.
   - Les données jointes sont l'identifiant de la notification, son type et la délibération concernée, pour ouvrir le bon écran.
   - **Les étudiants ne reçoivent pas de push** : leur espace n'a pas de cloche.
2. **Au choix de chacun.** Un interrupteur « Notifications push » par appareil, dans « Mon compte ».
   - L'allumer inscrit l'appareil : `PUT /api/v1/notifications/appareils` avec `{canal, jeton, cleP256dh?, cleAuth?, libelle?}`.
   - Le couper le retire : `POST /api/v1/notifications/appareils/retrait` avec `{jeton}`. Le client le retire aussi à la déconnexion.
   - Sur mobile, la permission est demandée après la première connexion. Un refus est respecté : l'interrupteur reste coupé, et le réglage du téléphone est indiqué.
   - Rien n'est journalisé : c'est un réglage personnel.
3. **Un jeton appartient à un seul compte.** Un autre compte qui l'inscrit sur le même appareil le reprend.
   - L'appareil n'est pas rattaché à une école : il reçoit les notifications de toutes les écoles du compte (décision 0044).
4. **Canaux.**
   - `EXPO` : application mobile, par le service push d'Expo. Un jeton d'accès Expo est facultatif (`DELIBERA_PUSH_EXPO_JETON`).
   - `WEB` : navigateur, par Web Push (VAPID). Le message est chiffré pour l'abonnement (RFC 8291, `aes128gcm`) et signé VAPID (RFC 8292), avec la cryptographie du JDK, sans bibliothèque tierce.
     - Clés VAPID : `DELIBERA_PUSH_VAPID_PUBLIQUE`, `DELIBERA_PUSH_VAPID_PRIVEE`, `DELIBERA_PUSH_VAPID_SUJET` (`mailto:` de l'exploitant). Sans les trois, `GET /api/v1/notifications/appareils/web` rend une clé nulle et le site n'offre pas l'interrupteur.
     - L'adresse d'abonnement vient du navigateur : l'API ne poste que vers les services push connus (Google, Mozilla, Microsoft, Apple), en https, sans redirection. Une autre adresse est refusée (`JETON_PUSH_INVALIDE`).
     - Une réponse 404 ou 410 du service push retire l'abonnement.
5. **Envoi.** Une tâche planifiée (10 s) réserve les notifications non traitées (`FOR UPDATE SKIP LOCKED`), les pousse vers les appareils des destinataires, puis les marque traitées (`notification.push_traite_le`).
   - **Une seule tentative** : la cloche reste la référence.
   - Un jeton qu'Expo déclare désinscrit (`DeviceNotRegistered`) est retiré.
   - Les journaux applicatifs ne contiennent ni jeton ni texte.
   - Les notifications d'avant la mise en service ne sont pas poussées.

## Conséquences

- Migration V39 : table `appareil_push` et colonne `notification.push_traite_le`. Elle suppose V38 (décision 0049) déjà appliquée.
- Mobile : Expo exige un projet EAS (`projectId`) et les identifiants FCM (Android) et APNs (iOS) pour délivrer les push. Ils sont à créer par l'équipe (`eas init`, `eas credentials`). Les push ne fonctionnent pas dans Expo Go sur Android : il faut un build de développement.
