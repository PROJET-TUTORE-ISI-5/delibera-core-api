# 0001 – Jeton d'étape entre le mot de passe et la session

- **Date** : 04/12/2026
- **Module** : M1 Sécurité et accès (CU00, CU12)
- **Statut** : acceptée
- **Écart avec** : cahier de conception, §6.1.8 (`AuthService.verifierCode`)

## Contexte

Après un mot de passe correct, la session ne s'ouvre pas toujours aussitôt. Les maquettes Figma (« Écrans – Authentification ») enchaînent plusieurs écrans avant l'ouverture de la session :

- le code TOTP, quand l'école exige la double authentification ;
- le changement du mot de passe imposé ;
- l'enrôlement d'une application d'authentification (QR code et clé à saisir), dans l'assistant « Première connexion » ;
- « Vos accès ».

Le cahier de conception prévoit `verifierCode(Long utilisateurId, String codeTotp)`. Avec cette signature, **c'est le client qui désigne le compte visé** : n'importe qui pourrait soumettre des codes pour le compte d'un autre, sans avoir vérifié son mot de passe. Il faut donc une preuve, remise par le serveur, que la première étape a été franchie pour ce compte précis.

## Décision

1. **Jeton d'étape opaque.** Après un mot de passe correct (ou un lien d'activation utilisé), si une étape reste à franchir, le serveur renvoie l'étape attendue et un jeton d'étape :
   - aléa de 256 bits ; seule son empreinte SHA-256 est stockée, dans `JetonUtilisateur` avec le nouveau type `ETAPE_CONNEXION` ;
   - valable 5 min (`delibera.securite.duree-jeton-etape`) ;
   - un seul jeton d'étape actif par compte ;
   - consommé à l'ouverture de la session, révoqué au verrouillage du compte ;
   - envoyé dans le corps de la requête (`jetonEtape`), jamais dans `Authorization`.
2. **Le compte est retrouvé à partir du jeton**, jamais à partir d'un identifiant envoyé par le client.
3. **L'étape suivante est recalculée à chaque appel** à partir de l'état du compte, dans cet ordre : `CODE_TOTP`, puis `CHANGEMENT_MOT_DE_PASSE`, puis `ENROLEMENT_TOTP`, puis ouverture de la session. Le code TOTP passe avant le changement de mot de passe.
4. **Interface** : `verifierCode(String jetonEtape, String codeTotp)`, et ajout de `changerMotDePasseInitial`, `demarrerEnrolement` et `confirmerEnrolement`. `UtilisateurService.activer` renvoie un `ResultatConnexion`.
5. **Routes** sous `/api/v1/auth/**` : `/code`, `/mot-de-passe-initial`, `/enrolement`, `/enrolement/confirmation`.
6. **Enrôlement** : le secret généré est rangé dans `Utilisateur.secretTotpEnAttenteChiffre` jusqu'à la confirmation par un code valide. L'API renvoie le secret en base32 et l'URI `otpauth://` ; le client dessine le QR code. Le même champ sert au changement d'application depuis « Mon compte ».
7. **Erreur** : 401 `JETON_ETAPE_INVALIDE` pour un jeton absent, inconnu, expiré, consommé ou révoqué.

Le détail est dans `src/main/java/com/delibera/securite/SPEC.md` (CU00, sections 5, 6, 7, 9 et 12).

## Conséquences

- Le cahier de conception doit être mis à jour (§6.1.8 : signature de `verifierCode`, nouvelles méthodes, nouvelle valeur de `TypeJeton`).
- Aucune table supplémentaire : `jeton_utilisateur` accueille le nouveau type.
- Les codes TOTP faux restent comptés dans `nbEchecs` (décision du 04/12/2026) : le jeton d'étape ne donne pas d'essais supplémentaires.
- Aucune nouvelle dépendance : le TOTP (RFC 6238) se calcule avec la JDK et le QR code est dessiné par le client.

## Alternatives écartées

- **Identifiant de l'utilisateur envoyé par le client** (cahier de conception) : permet de viser n'importe quel compte.
- **JWT signé de courte durée** : ne peut être ni consommé (usage unique) ni révoqué au verrouillage sans table supplémentaire, et risque d'être confondu avec un jeton d'accès si le décodeur ne vérifie pas son usage.
- **Session « partielle » ouverte dès le mot de passe** : mélange une session sans double authentification avec les sessions complètes ; chaque route devrait vérifier l'étape.
