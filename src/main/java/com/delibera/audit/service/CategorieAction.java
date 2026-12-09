package com.delibera.audit.service;

/**
 * Catégorie d'une action du journal : elle fixe la couleur du badge et du point de la chronologie
 * dans le client (SPEC, section 8).
 */
public enum CategorieAction {
  SECURITE,
  NOTE,
  DELIBERATION,
  AUTRE
}
