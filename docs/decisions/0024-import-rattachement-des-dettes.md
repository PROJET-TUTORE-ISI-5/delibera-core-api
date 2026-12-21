# 0024 – Import : rattachement des reprises à leur dette

- **Date** : 21/12/2026
- **Modules** : M5 Import, M7 Délibération, M6 Calcul
- **Statut** : acceptée (points 1 et 2) ; proposée (points 3 à 6, choix d'implémentation à valider)
- **Complète** : décisions 0010 et 0017 (lien `dette_id` reporté à M7), 0022 (dettes antérieures)

## Contexte

Une inscription pédagogique de motif `DETTE` reprend un EC qu'un étudiant doit d'une année précédente. La colonne `dette_id` existe depuis V20 (décision 0017), mais l'import ne la remplissait pas et ne contrôlait pas le motif, faute de dettes connues avant M7. M7 enregistre maintenant les dettes à la clôture (décision 0022).

## Décision

Tranché par l'équipe (21/12/2026) :

1. **Contrôle à l'import** : anomalie bloquante `DETTE_INCONNUE` quand l'étudiant a déjà une délibération clôturée dans Delibera et que sa dernière ne lui connaît pas de dette sur cet EC. Sans historique (années d'avant Delibera), la reprise est acceptée sans lien (décision 0017).
2. **Rattachement tardif** : la pré-délibération (M7) rattache les reprises encore sans lien à la dette ouverte du même EC ; son rapport compte les reprises rattachées et liste celles qui restent sans dette.

Choix d'implémentation **[Proposition]** :

3. **Port M5 → M7** : M5 déclare `DettesOuvertes` (dettes ouvertes par étudiant et par EC, pour une année), implémenté par M7 (`DettesOuvertesImpl`). M5 ne dépend pas de M7, comme pour `AppartenanceJury` (décision 0020).
4. **Dette ouverte** : celle de la situation en vigueur de l'étudiant dans sa plus récente délibération clôturée d'une année antérieure. Une délibération sans dette compte : ses dettes remboursées ne reviennent pas.
5. **Correction du lot 4 de M7** : la plus récente délibération était choisie parmi celles qui avaient des dettes. Un étudiant qui avait tout remboursé l'an dernier se voyait reporter les dettes d'il y a deux ans. Elle est maintenant choisie parmi toutes ses situations en vigueur (`SituationService.deliberationsDesEtudiants`, M6).
6. **Lien stable** : `rattacherDette` n'accepte que le motif `DETTE` et ne remplace jamais une autre dette. Après la réouverture d'une délibération antérieure, le lien reste sur la dette de la version qui était en vigueur.

## Conséquences

- Pas de migration : la clé étrangère `fk_inscription_pedagogique_dette` existe depuis V20.
- Nouveau code d'anomalie `DETTE_INCONNUE` (colonne `code_ec`).
- `RapportPreDeliberation` : `reprisesRattachees`, `reprisesSansDette` ; journal `PRE_DELIBERATION` complété.

## Alternatives écartées

- **Toujours accepter** : une reprise saisie par erreur passerait sans signal.
- **Toujours refuser sans dette** : les reprises des années d'avant Delibera ne pourraient pas être importées.
- **Rattacher à l'import seulement** : il faudrait importer les reprises après la clôture de l'année précédente.
