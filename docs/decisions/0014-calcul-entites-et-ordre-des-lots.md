# 0014 – Calcul : entités de résultat dans M6, calcul pur avant M7

- **Date** : 20/12/2026
- **Modules** : M6 Calcul, M7 Délibération
- **Statut** : acceptée
- **Écart avec** : `SPEC.md` de M6, section 7 (signatures qui reçoivent une `Deliberation`) ; tranche la question ouverte 5

## Contexte

1. Le `SPEC.md` de M6 propose (section 10) de définir les entités de résultat (`SituationAcademique`, `ResultatUE`, `ResultatEC`, `Dette`, `PropositionDecision`, `OptionRelevement`, `UEPrioritaire`) dans M6, avec un service de persistance que seul M7 appelle (question ouverte 5).
2. Les signatures des services de calcul reçoivent une `Deliberation` (paramètres et règles figés, relevés du jury). M7 n'existe pas encore.

## Décision

1. **Entités dans M6.** Les entités de résultat sont définies dans `calcul.domaine`, leurs dépôts dans `calcul.depot`, et un `SituationService` les enregistre ; seul M7 l'appelle. Les services de calcul (`CalculService`, `MoteurReglesService`, `CasCritiquesService`) n'accèdent jamais aux dépôts.
2. **Calcul pur d'abord.** Les lots 1 à 3 de M6 livrent les algorithmes A3 à A7 en mémoire. À la place de la `Deliberation`, les services reçoivent ce que M7 leur fournira :
   - les réglages figés (`Reglages` de M4) et, pour A5 à A7, la règle figée ;
   - le dossier de l'étudiant (`DossierEtudiant`) : inscription annuelle, inscriptions pédagogiques, notes actives, acquis, dettes antérieures, notes relevées par le jury.
3. **Persistance ensuite.** Le lot 4 ajoute le mapping JPA des classes de résultat, la migration (tables et clé étrangère `inscription_pedagogique.dette_id`, décision 0010) et `SituationService`, juste avant M7. Les classes de résultat sont écrites dès le lot 1 dans `calcul.domaine`, sans annotation JPA.

## Conséquences

- `CalculService.calculerSituation(DossierEtudiant, Reglages, boolean)` et `calculerNoteEC(InscriptionPedagogique, List<Note>, BigDecimal, Reglages, boolean)` remplacent les signatures du `SPEC.md` ; M7 construira le dossier à partir de `InscriptionService` (M5).
- Versions, état « en vigueur » et date de calcul de `SituationAcademique` arrivent avec la persistance (lot 4).

## Alternatives écartées

- **M6 sans persistance, entités dans M7** : écarte le modèle du cahier de conception.
- **`Deliberation` minimale tout de suite** : crée M7 en morceaux avant d'en avoir les cas d'utilisation, et lie les tests du calcul à une entité encore instable.
