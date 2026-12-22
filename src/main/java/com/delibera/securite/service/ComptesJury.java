package com.delibera.securite.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Comptes de l'école courante, pour composer un jury et prévenir les personnes désignées (M7,
 * CU17). Appel interne : M7 vérifie {@code JURY_CONSTITUER} avant, d'où l'absence de
 * {@code @PreAuthorize}.
 */
public interface ComptesJury {

  /** Compte désignable dans un jury. */
  record CompteJury(Long id, String prenom, String nom, String email, boolean actif) {

    public String nomComplet() {
      return prenom + " " + nom;
    }
  }

  /** Comptes de l'école courante parmi ces identifiants ; un compte inconnu est absent. */
  Map<Long, CompteJury> comptes(Collection<Long> utilisateurIds);

  /** Comptes actifs de l'école courante, par nom puis prénom (décision 0030). */
  List<CompteJury> actifs();

  /** Adresse d'une page du client, par exemple {@code /deliberations/7}. */
  String lienClient(String chemin);
}
