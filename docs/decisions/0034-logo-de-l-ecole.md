# 0034 – Logo de l'école

- **Date** : 23/12/2026
- **Modules** : M2 Écoles (CU15, « Paramétrer son école »), M8 Documents, notification
- **Statut** : acceptée (choix validés le 23/12/2026)

## Contexte

Le SPEC de M2 prévoyait le logo de l'école : dépôt par l'administrateur de l'école ou par la console de la plateforme, affichage dans la barre supérieure et en tête des documents. Ces points étaient marqués [Proposition]. Le dépôt avait été reporté jusqu'au stockage des documents (M8), et `GET /api/v1/ecoles/courante` renvoyait toujours `logo: false`. La maquette prévoit le dépôt dans l'onglet « École » et à la création d'une école.

## Décision

1. **Stockage en base**, table `logo_ecole` (V28) : une ligne par école, avec le contenu, le type, le nom du fichier, la taille, l'empreinte SHA-256 et la date du dépôt. Le SPEC prévoyait le stockage des documents (M8), mais le module documents dépend du module école : l'inverse créerait un cycle. Le logo est sauvegardé avec la base.
2. **Formats** : PNG ou SVG, reconnus à leur contenu et non à leur extension. 1 Mo au plus et carré : largeur égale à la hauteur pour un PNG, `viewBox` carrée (ou `width` = `height`) pour un SVG. Un PNG fait 4 096 px de côté au plus, pour qu'un petit fichier ne demande pas des gigaoctets une fois décodé, et il doit se décoder. Codes `LOGO_FORMAT_INVALIDE`, `LOGO_TROP_VOLUMINEUX`, `LOGO_NON_CARRE` (422). Le logo actuel reste en place en cas de refus.
3. **Nettoyage du SVG** :
   - l'analyse XML refuse toute DTD, ce qui écarte les entités externes ;
   - le document est reconstruit à partir d'une liste blanche d'éléments et d'attributs. `script`, `style`, `image`, `a`, `foreignObject`, les attributs `on*`, les `url(...)` externes, `javascript:` et `data:` disparaissent ;
   - un `<use>` est gardé seulement s'il pointe vers un élément interne (`#id`) ;
   - le SVG nettoyé doit se rendre (Batik), sinon il est refusé.
4. **Routes** :
   - `GET /api/v1/ecoles/courante/logo` pour tout utilisateur de l'école ; `PUT` (multipart, champ `fichier`) et `DELETE` avec `PARAM_GERER` ;
   - `GET`, `PUT` et `DELETE /api/v1/ecoles/{id}/logo` avec `ECOLE_GERER` ;
   - le logo est servi avec son type, `Cache-Control: no-cache, private`, `X-Content-Type-Options: nosniff` et une politique de sécurité qui interdit scripts et ressources externes ;
   - `logo` (vrai si un logo est déposé) apparaît dans `GET /ecoles/courante`, dans la liste et dans la fiche des écoles de la console.
5. **Retrait** : `DELETE` ramène l'en-tête au sigle. Le SPEC ne prévoyait que le remplacement.
6. **Journal** : `ECOLE_MODIFIEE`, avec avant et après le nom, le type, la taille et l'empreinte du fichier, jamais son contenu.
7. **Affichage** :
   - **PDF** : PV, listes et relevés incorporent le logo (adresse `data:`) à la place du sigle. Un SVG est dessiné par Batik (`openhtmltopdf-svg-support`). Un document déjà généré garde le logo de sa génération ;
   - **e-mails** : le logo est joint en image (`cid:logo-ecole`), toujours en PNG de 72 px, car beaucoup de messageries n'affichent pas le SVG. Un logo illisible n'empêche pas l'envoi ; l'en-tête garde alors le sigle ;
   - **barre supérieure du client** : lue par `GET /ecoles/courante/logo`.

## Conséquences

- Dépendance ajoutée : `openhtmltopdf-svg-support` (Batik 1.20, avec le transcodeur PNG).
- Le module notification lit le logo par `EcoleService.logoPng` ; le module école ne dépend pas de la notification.
- Le contenu du logo n'est lu qu'à la demande (lecture, document, e-mail). `GET /ecoles/courante` ne fait qu'un test d'existence.
