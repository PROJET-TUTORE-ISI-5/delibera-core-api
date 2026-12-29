# 0046 – Contrôles avant la clôture (« Prêt à clôturer ? »)

- **Date** : 29/12/2026
- **Modules** : M7 Délibération (CU04, CU07, CU08), M8 Documents, web, mobile
- **Statut** : acceptée (choix validés le 29/12/2026)
- **Modifie** : décisions 0022 (validation), 0032 (notes signalées), 0019 (publication)

## Contexte

Avant de clôturer, le jury doit vérifier plusieurs points qui se trouvent dans des écrans différents : la synthèse, le rattrapage, le jury et le PV. Certains oublis ne se rattrapent plus ensuite :

- une note de rattrapage signalée ne se traite plus une fois la séance ouverte (`RATTRAPAGE_CLOS`) ;
- un membre du jury dont le compte est désactivé reste dans le jury ;
- des résultats peuvent être publiés sans PV signé.

Le président et le motif sont déjà obligatoires : on ne les contrôle pas à nouveau.

## Décision

1. **Écran de contrôles.** `GET /api/v1/deliberations/{id}/controles` renvoie les contrôles de la prochaine étape, avec pour chacun :
   - un code ;
   - une gravité, `BLOQUANT` ou `AVERTISSEMENT` ;
   - `satisfait` ;
   - le nombre d'éléments en cause ;
   - un message.

   La réponse indique aussi `pret`, vrai quand il ne reste aucun contrôle bloquant non satisfait. Les contrôles bloquants viennent en premier. Le code d'un contrôle bloquant est celui du refus de l'étape. Permission : `DOSSIER_CONSULTER` ou `PV_GENERER`.

2. **Ouverture de la séance**, depuis `EN_PREPARATION` ou `PRE_DELIBEREE`. Trois contrôles, tous bloquants :

   | Code | Contrôle |
   |---|---|
   | `PRE_DELIBERATION_ABSENTE` | Pré-délibération lancée (règle existante) |
   | `JURY_NON_CONSTITUE` | Jury constitué (règle existante) |
   | `NOTES_SIGNALEES` | Aucune note de rattrapage signalée qui ne soit ni confirmée ni exclue. **Nouveau** : `POST .../seance` est refusé (422) tant qu'il en reste. Le blocage porte sur l'ouverture et non sur la clôture : après l'ouverture, ces notes ne se traitent plus |

3. **Clôture**, depuis `EN_SEANCE` ou `ROUVERTE`.

   | Code | Gravité | Contrôle |
   |---|---|---|
   | `DOSSIERS_EN_ATTENTE` | bloquant | Dossiers à délibérer sans décision (règle existante) |
   | `INSCRITS_SANS_SITUATION` | bloquant | Inscrits sans situation (règle existante, refus `DOSSIERS_EN_ATTENTE`) |
   | `JURY_INACTIF` | bloquant | Membre du jury dont le compte est désactivé ou n'est plus rattaché à l'école. **Nouveau** : `POST .../validation` est refusé (422). On remplace le membre dans le jury, ce qui reste possible en séance |
   | `DECISIONS_ECARTEES` | avertissement | Décisions du jury différentes de la proposition calculée. Les propositions `A_DELIBERER` ne comptent pas |
   | `RELEVEMENTS_NOMBREUX` | avertissement | Étudiants ayant plus de 3 relèvements de notes |

4. **Publication**, depuis `CLOTUREE` non publiée. Un contrôle, `PV_NON_SIGNE`, bloquant : la dernière version du PV doit être signée et décrire les résultats actuels (même empreinte de contenu que pour la signature).
   - **Nouveau** : `POST .../publication` est refusé (422) sinon.
   - Un PV signé pendant la séance ou avant une réouverture ne compte pas, car la date de clôture fait partie de son contenu.
   - M7 lit cet état par le port `SignaturePV`, que M8 implémente : M8 dépend déjà de M7, l'inverse créerait un cycle.

5. **Après la publication**, il n'y a plus d'étape : `etape` est absente et la liste est vide.

## Conséquences

- La publication suppose désormais qu'un PV a été généré après la clôture puis signé par le président.
- Simulation et comparaison avec l'année précédente : un chantier distinct, à venir.
- Les clients affichent l'écran « Prêt à clôturer ? » et traduisent les codes.
