package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.Dette;
import com.delibera.importation.service.DettesOuvertes;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Dettes ouvertes lues dans les délibérations clôturées (M7 pour M5, décision 0024). */
@Component
@Transactional(readOnly = true)
class DettesOuvertesImpl implements DettesOuvertes {

  private final CalculSituations calcul;

  DettesOuvertesImpl(CalculSituations calcul) {
    this.calcul = calcul;
  }

  @Override
  public Map<Long, DettesEtudiant> ouvertes(LocalDate debutAnnee,
      Collection<Long> etudiantIds) {
    Map<Long, DettesEtudiant> parEtudiant = new HashMap<>();
    if (etudiantIds.isEmpty()) {
      return parEtudiant;
    }
    calcul.anterieures(debutAnnee, etudiantIds).forEach((etudiant, h) -> {
      Map<Long, Long> parEc = new HashMap<>();
      for (Dette dette : h.dettes()) {
        parEc.put(dette.getEc().getId(), dette.getId());
      }
      parEtudiant.put(etudiant, new DettesEtudiant(parEc));
    });
    return parEtudiant;
  }
}
