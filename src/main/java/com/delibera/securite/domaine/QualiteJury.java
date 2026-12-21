package com.delibera.securite.domaine;

import java.util.Set;

/**
 * Qualité d'un membre du jury d'une délibération (décision 0006) : ce n'est pas un rôle. Ses
 * permissions ({@code permissionsJury}, A8) ne valent que pour la délibération du jury et ne se
 * paramètrent pas (matrice du cahier d'analyse, §3.5).
 */
public enum QualiteJury {
  MEMBRE(Set.of("DOSSIER_CONSULTER", "DOSSIER_STATUER")),
  PRESIDENT(Set.of("DOSSIER_CONSULTER", "DOSSIER_STATUER", "DELIB_VALIDER", "PV_GENERER",
      "REOUVERTURE_AUTORISER", "STATS_CONSULTER"));

  private final Set<String> permissions;

  QualiteJury(Set<String> permissions) {
    this.permissions = permissions;
  }

  /** {@code permissionsJury} de l'algorithme A8. */
  public boolean accorde(String permission) {
    return permissions.contains(permission);
  }
}
