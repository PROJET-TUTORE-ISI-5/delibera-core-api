# 0019 – Délibération : cycle de vie, publication, jury et décisions en lot

- **Date** : 20/12/2026
- **Modules** : M7 Délibération, M1 Sécurité, M8 Documents
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M7, sections 3, 7, 8, 10 et 14 (questions 1 à 5) ; `SPEC.md` de M1, algorithme A8

## Contexte

Le `SPEC.md` de M7 laisse ouvertes cinq questions (ouverture de la séance, publication, décision en lot, dépendance avec M8, nombre de délibérations par niveau). Avant le lot 1, l'équipe a aussi tranché deux points que le `SPEC.md` ne règle pas : ce que valent les propositions qui ne sont pas « à délibérer » à la clôture, et la manière de contrôler l'accès d'un membre de jury qui n'a pas la permission par un rôle.

## Décision

1. **Ouverture de la séance** (question 1) : le président du jury de la délibération (`DELIB_VALIDER`, qualité de président) **ou** le gestionnaire (`PREDELIB_LANCER` sur le niveau). Transition `PRE_DELIBEREE` → `EN_SEANCE`, jury constitué.
2. **Publication** (question 2) : le gestionnaire, avec `PV_GENERER` sur le niveau, sur une délibération `CLOTUREE`. La date de publication ouvre le délai de réclamation.
3. **Décision en lot** (question 3, BF12) : le jury confirme d'un coup les propositions qu'il sélectionne, avec un motif commun, à condition qu'aucune ne soit `A_DELIBERER`. Un dossier à délibérer se tranche un par un.
4. **Clôture sans PV** (question 4) : M7 clôture la délibération, enregistre les acquis et prépare un `record` avec les données du PV. M8 génère le PV plus tard à partir de ce `record`. M7 ne dépend pas de M8.
5. **Une délibération par année et par niveau** (question 5) : contrainte unique `(école, année, niveau)`. Toutes les filières du niveau sont dans la même délibération, filtrable par filière.
6. **Propositions hors « à délibérer »** : elles valent décision. Seuls les dossiers `A_DELIBERER` doivent être tranchés avant la clôture (CU08). À la clôture, le résultat retenu est la décision du jury s'il y en a une, sinon la proposition.
7. **Accès du jury** : les méthodes que le jury peut appeler ne demandent pas la permission dans `@PreAuthorize` (seulement un utilisateur connecté). Le service appelle `ControleAccesService.verifier(permission, Cible.deliberation(...))`, qui accorde la permission par un rôle ou, avec le lot 2, par la qualité de membre ou de président du jury de cette délibération (`permissionsJury`, A8). Un refus est journalisé (`REFUS_ACCES`).

Choix d'implémentation du lot 1, marqués **[Proposition]** :
- Codes d'erreur : `ANNEE_NON_OUVERTE` (création sur une année qui n'est pas ouverte, 422), `DELIBERATION_EXISTANTE` (409) et `TRANSITION_INTERDITE` (pré-délibération relancée une fois la séance ouverte, 422).
- L'action de journal `DELIBERATION_CREEE` est ajoutée au catalogue (M9).
- Le calcul se fait par lots de 50, l'un après l'autre, dans une seule transaction : un calcul parallèle n'apporte rien tant que l'enregistrement domine (décision 0018).
- `ControleAccesService.estAutorise(permission, cible)` filtre la liste des délibérations sans journaliser chaque délibération cachée.

## Conséquences

- La migration V21 crée `deliberation` (contrainte `uk_deliberation_annee_niveau`), `deliberation_regle` (règles figées), et ajoute la clé étrangère `situation_academique.deliberation_id` prévue par la décision 0017.
- Les dettes antérieures (dernière délibération clôturée) et le rattachement des dettes importées (M5) viennent avec le lot 4 de M7. D'ici là, la pré-délibération ne reporte aucune dette antérieure.
- Le client n'affiche pas de filière dans le sélecteur de délibération, mais filtre les situations par filière.

## Alternatives écartées

- **Une délibération par filière** : plusieurs jurys et plusieurs PV pour un même niveau.
- **Toutes les propositions confirmées avant la clôture** : alourdit la séance sans changer le résultat.
- **Une expression `@PreAuthorize` dédiée au jury** : demande de lire la délibération deux fois, avant et dans le service.
- **Génération du PV dans M7** : dépendance circulaire M7 ↔ M8.
