# 0020 – Délibération : jury et droits de jury

- **Date** : 20/12/2026
- **Modules** : M7 Délibération, M1 Sécurité, M10 Notifications
- **Statut** : proposée (lot 2 de M7, choix d'implémentation à valider)
- **Écart avec** : `SPEC.md` de M1 (sections 3 et 8 : `QualiteJury` rangée dans M7) ; `SPEC.md` de M7 (CU17)

## Contexte

Le lot 2 de M7 compose le jury d'une délibération (CU17) et applique les droits de jury dans l'algorithme A8 de M1 (`permissionsJury`). La décision 0019 a déjà fixé l'accès : les méthodes du jury vérifient la permission dans le service, par un rôle ou par la qualité de jury. Il reste à placer le code sans dépendance circulaire entre M1 et M7, et à préciser des points que le `SPEC.md` ne règle pas.

## Décision [Proposition]

1. **`QualiteJury` dans M1** (`securite.domaine`), avec ses permissions (`accorde(permission)`), et non dans M7 : les listes de `permissionsJury` appartiennent à A8 (SPEC M1, section 8). `MembreJury` (M7) l'utilise.
2. **Port `AppartenanceJury` dans M1**, implémenté par M7 (`qualite(utilisateurId, deliberationId)`). `ControleAccesServiceImpl` l'appelle quand la cible a une délibération. M1 ne dépend pas de M7.
3. **`ComptesJury` dans M1** : comptes de l'école courante, pour vérifier que les personnes désignées sont actives et pour afficher leur nom ; adresse d'une page du client pour le courriel.
4. **Composition** (`PUT /api/v1/deliberations/{id}/jury`, `JURY_CONSTITUER` sur le niveau) :
   - remplace la composition entière ; une personne déjà désignée garde sa date de désignation, sauf si sa qualité change ;
   - possible tant que la délibération n'est pas clôturée, séance comprise (CU17) ;
   - refusée (`JURY_INVALIDE`) sans président, sans membre, avec une personne désignée deux fois, ou avec un compte désactivé ou d'une autre école. Un compte en attente d'activation peut être désigné.
5. **Courriel `DESIGNATION_JURY`** (M10) : seulement aux personnes nouvellement désignées ou dont la qualité change, avec la qualité, la délibération et un lien vers `/deliberations/{id}` du client. Une personne retirée n'est pas prévenue.
6. **Liste des délibérations** : ouverte à tout compte d'école ; chaque délibération n'apparaît que si l'utilisateur a `DOSSIER_CONSULTER` sur son niveau par un rôle, ou s'il est membre de son jury. Un compte de la plateforme reçoit 403 (BNF13).
7. **Ouverture de la séance** : `estAutorise(DELIB_VALIDER)` (président du jury, ou rôle), sinon `verifier(PREDELIB_LANCER)`, qui journalise le refus.
8. **Panne du journal** : `ControleAccesServiceImpl` laisse le refus en 403 si `REFUS_ACCES` ne peut pas être écrit, comme `JournalRefusAcces` pour `@PreAuthorize`. Jusqu'ici, tous les refus de service passaient d'abord par `@PreAuthorize` ; les méthodes du jury sont les premières à refuser dans le service seul.

## Conséquences

- La migration V22 crée `membre_jury` : clé étrangère composée vers `deliberation`, clé étrangère simple vers `utilisateur` (qui n'a pas de contrainte `(id, ecole_id)`), unicité `(deliberation_id, utilisateur_id)`, index unique partiel pour un seul président.
- `GET /api/v1/moi` renvoie toujours `jurys` vide : à remplir quand le client en aura besoin (menu « Mes jurys »).
- Lot 3 : retirer du jury une personne qui a déjà statué devra être refusé ou conservé (question 6 du `SPEC.md` de M7).

## Alternatives écartées

- **`QualiteJury` dans M7 et M1 qui lit les jurys de M7** : dépendance circulaire M1 ↔ M7.
- **Ajouter et retirer les membres un par un** : la maquette compose le jury en une fois, et la règle « exactement un président » se vérifie mieux sur la composition entière.
- **Prévenir toutes les personnes à chaque modification** : courriels répétés sans nouvelle information.
