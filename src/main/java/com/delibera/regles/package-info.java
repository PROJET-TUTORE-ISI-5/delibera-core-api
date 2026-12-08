/**
 * M4 – Règles et paramètres.
 *
 * <p>Saisie et versionnement des règles (seuils limites compris) et des jeux de paramètres ;
 * choix du plus précis pour un étudiant (algorithme A2).
 *
 * <p>Classes principales (cahier de conception, tableau 5) : ReglePassage, ConditionRegle,
 * ParametreDeliberation, chacune versionnée (brouillon, active, archivée ; décision 0007). Cas
 * d'utilisation couverts : CU02, CU13. Interface publique pour M6 : {@code ResolutionService}.
 *
 * <p>Organisation interne : {@code web} (contrôleurs REST et DTO), {@code service} (transactions
 * et règles métier), {@code domaine} (entités JPA), {@code repository} (dépôts Spring Data). Les
 * entités ne sortent jamais de la couche service. Les autres modules n'utilisent que les
 * interfaces de service de ce module.
 *
 * <p>Spécifications détaillées : {@code SPEC.md} ; état de l'implémentation : {@code README.md}.
 */
package com.delibera.regles;
