# 0052 – Logo de l'école de toutes proportions, redimensionné au dépôt

- **Date** : 01/01/2027
- **Modules** : M2 Écoles, M8 Documents, notification
- **Statut** : acceptée (choix validés le 01/01/2027)
- **Modifie** : la décision 0034, point 2 (formats et contrainte carrée)

## Contexte

La décision 0034 refusait tout logo qui n'était pas carré (`LOGO_NON_CARRE`). Beaucoup d'écoles ont un logo en bandeau, avec leur nom à côté du symbole. Elles devaient retoucher l'image avant de la déposer. La décision refusait aussi un PNG de plus de 4 096 px de côté, et n'acceptait pas le JPEG.

## Décision

1. **Plus de contrainte carrée.** Un logo de toutes proportions est accepté. Le code `LOGO_NON_CARRE` disparaît.
2. **Redimensionnement au dépôt**, par l'API :
   - une image PNG ou JPEG est réduite à **512 px au plus grand côté**, proportions gardées. Elle n'est jamais agrandie ;
   - la réduction se fait par moitiés successives, puis en bicubique, pour éviter le crénelage. La transparence d'un PNG est conservée ;
   - un PNG déjà assez petit est gardé tel quel.
3. **JPEG accepté**, reconnu à son contenu et toujours converti en PNG. Le stockage ne contient donc que du PNG ou du SVG.
4. **SVG** : il reste vectoriel et n'est pas redimensionné. Il doit avoir une `viewBox`, ou une largeur et une hauteur absolues, sinon il est refusé (`LOGO_FORMAT_INVALIDE`). Le nettoyage de la décision 0034 est inchangé.
5. **Garde-fou au décodage** : les dimensions sont lues avant de décoder l'image. Au-delà de 8 192 px de côté ou de 40 millions de pixels, le logo est refusé (`LOGO_TROP_VOLUMINEUX`). Cette limite remplace celle de 4 096 px. La limite de 1 Mo du fichier déposé est inchangée.
6. **Affichage sans déformation** : chaque usage place le logo dans un cadre, proportions gardées.
   - En-tête des PV, listes et relevés : 14 mm de haut, 40 mm de large au plus. La taille est calculée par l'API.
   - E-mails : 36 px de haut, 108 px de large au plus. Le PNG joint est au double, pour les écrans haute densité. Un logo dont la taille ne se lit pas n'empêche pas l'envoi.
   - Site et application mobile : hauteur fixe, largeur selon les proportions.

## Conséquences

- Les logos déjà déposés, tous carrés, restent valables et s'affichent comme avant.
- Le journal (`ECOLE_MODIFIEE`) décrit le fichier enregistré, c'est-à-dire après réduction et conversion.
- Le site retire son contrôle « doit être carré » et accepte le JPEG.
