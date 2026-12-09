package com.delibera.securite.service;

import java.util.Collection;
import java.util.Map;

/**
 * Noms des comptes, pour afficher l'auteur des entrées du journal d'audit (M9, CU11). Appelée par
 * M9 seulement, après son propre contrôle de permission ; aucune route ne l'expose, d'où
 * l'absence de {@code @PreAuthorize}. Ne renvoie que le prénom et le nom.
 */
public interface AnnuaireUtilisateurs {

  /**
   * « Prénom Nom » de chaque compte connu ; un identifiant inconnu est absent de la réponse.
   */
  Map<Long, String> nomsComplets(Collection<Long> utilisateurIds);
}
