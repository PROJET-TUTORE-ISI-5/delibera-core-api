package com.delibera.securite.service;

import com.delibera.ecole.service.InfosEcole;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.AffectationRole;
import java.util.Optional;

/**
 * Libellé du périmètre d'une affectation : nom de l'école, du cycle, ou « niveau · cycle », lus
 * dans M3 (décision 0002) et filtrés par l'école courante. Nul si le cycle ou le niveau n'existe
 * plus.
 */
final class LibellesPerimetres {

  private LibellesPerimetres() {}

  static String libelle(ReferentielService referentiel, AffectationRole affectation,
      Optional<InfosEcole> ecole) {
    Long id = affectation.getPerimetreId();
    return switch (affectation.getTypePerimetre()) {
      case ECOLE -> ecole.map(InfosEcole::nom).orElse(null);
      case CYCLE -> referentiel.cycle(id).map(c -> c.libelle()).orElse(null);
      case NIVEAU -> referentiel.niveau(id)
          .map(n -> n.libelle() + " · " + n.libelleCycle()).orElse(null);
    };
  }
}
