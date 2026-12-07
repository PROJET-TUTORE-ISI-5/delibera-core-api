/**
 * M3 – Référentiel et maquettes.
 *
 * <p>Première livraison (décision 0002) : cycles et niveaux, pour les périmètres de M1. Suit :
 * années et semestres, filières, spécialités, classes, catalogue des UE et des EC, maquettes.
 *
 * <p>Classes principales (cahier de conception, tableau 5) : AnneeAcademique, Cycle, Filiere,
 * Niveau, UE, EC, MaquetteUE, Enseignement. Cas d'utilisation couverts : CU01.
 *
 * <p>Organisation interne : {@code web} (contrôleurs REST et DTO), {@code service} (transactions
 * et règles métier), {@code domaine} (entités JPA), {@code repository} (dépôts Spring Data). Les
 * entités ne sortent jamais de la couche service. Les autres modules n'utilisent que les
 * interfaces de service de ce module.
 *
 * <p>Spécifications : {@code SPEC.md}. État de l'implémentation : {@code README.md}.
 */
package com.delibera.referentiel;
