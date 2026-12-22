# 0033 – Délibération : seuils, délai de réclamation et réclamation de réouverture

- **Date** : 22/12/2026
- **Modules** : M7 Délibération (CU04, CU08, CU14), M4 Règles
- **Statut** : acceptée (choix validés le 22/12/2026)

## Contexte

La maquette affiche plusieurs repères que `GET /api/v1/deliberations/{id}` ne donnait pas :

- les seuils sur le suivi d'une délibération (« seuil 45 crédits, seuil limite 42 ») ;
- la fin du délai de réclamation au moment de la publication (« Fin du délai de réclamation : 20/07 (7 jours) ») et sur l'écran des réclamations (« Délai ouvert jusqu'au 20/07 · 3 jours restants ») ;
- la réclamation qui a rouvert une délibération.

La réponse ne donnait que le code et la version des règles figées.

## Décision

1. **Seuils** : chaque règle figée (`regles[]`) porte ses `conditions`, au format de l'écran des règles (`VuesRegles.ConditionVue` : variable, opérateur, valeur, dérogeable, seuil limite, niveau, UE). L'API ne résume pas : si les filières ont des seuils différents, le client les affiche par filière. La liste `GET /api/v1/deliberations` ne renvoie toujours pas les règles.
2. **Délai de réclamation** :
   - `delaiReclamationJours` vient du jeu de paramètres figé ; il est nul avant le premier lancement ;
   - `finDelaiReclamation` est le dernier jour de dépôt, soit la date de publication + le délai. C'est la règle du classement `HORS_DELAI` (`Reclamation.estDansLeDelai`) ;
   - `finDelaiReclamation` est nulle avant la publication ;
   - le client compte les jours restants dans le fuseau de l'école.
3. **Réouverture** : `reouverture` décrit la dernière réclamation qui a rouvert la délibération : identifiant, numéro, inscription, matricule, nom, prénom, date et motif de la réouverture. Elle est nulle s'il n'y en a pas, et n'est lue que pour le détail d'une délibération. L'API ne limite pas la réouverture au dossier de la réclamation : le client ne doit donc pas l'écrire.
4. **PV signé** : il n'est pas ajouté à la délibération, car le module documents dépend déjà du module délibération. Le client lit la signature dans la liste des PV (`GET /api/v1/deliberations/{id}/proces-verbaux`, M8).

## Conséquences

- La réponse de `GET /api/v1/deliberations/{id}` grandit : chaque règle figée porte ses conditions (quelques lignes) et trois champs s'ajoutent. Les clients existants ignorent les champs qu'ils ne lisent pas.
- `VuesRegles.ConditionVue.de` devient public, pour être réutilisé par la délibération.
