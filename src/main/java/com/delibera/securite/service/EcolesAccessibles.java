package com.delibera.securite.service;

import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.securite.domaine.Utilisateur;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Écoles où un compte peut travailler (décision 0044) : rattachement accepté et actif, école
 * active. Triées par nom.
 */
final class EcolesAccessibles {

  private EcolesAccessibles() {}

  /** Écoles accessibles, par nom ; vide pour l'administrateur de la plateforme. */
  static List<InfosEcole> liste(Utilisateur utilisateur, EcoleService ecoles) {
    return utilisateur.getRattachements().stream()
        .filter(r -> r.estUtilisable() && ecoles.estActive(r.getEcoleId()))
        .map(r -> ecoles.infos(r.getEcoleId()))
        .flatMap(Optional::stream)
        .sorted(Comparator.comparing(InfosEcole::nom, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(InfosEcole::id))
        .toList();
  }

  /**
   * École où s'ouvre la session : la dernière utilisée si elle est encore accessible, sinon la
   * première par nom ; vide pour l'administrateur de la plateforme ou sans école accessible.
   */
  static Optional<Long> deConnexion(Utilisateur utilisateur, EcoleService ecoles) {
    List<Long> accessibles = liste(utilisateur, ecoles).stream().map(InfosEcole::id).toList();
    Long derniere = utilisateur.getDerniereEcoleId();
    return accessibles.contains(derniere) ? Optional.of(derniere)
        : accessibles.stream().findFirst();
  }
}
