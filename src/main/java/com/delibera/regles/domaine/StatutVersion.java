package com.delibera.regles.domaine;

/**
 * Statut d'une version de règle de passage ou de jeu de paramètres (décision 0007, à la place du
 * booléen {@code active} du cahier de conception).
 */
public enum StatutVersion {
  /** En préparation : se modifie, ne s'applique à aucune délibération. */
  BROUILLON,
  /** En vigueur : une seule par portée. */
  ACTIVE,
  /** Remplacée par une version plus récente ; reste liée aux délibérations passées (T09). */
  ARCHIVEE
}
