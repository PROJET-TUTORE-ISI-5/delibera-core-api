package com.delibera.referentiel.service;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.delibera.referentiel.repository.CycleRepository;
import com.delibera.referentiel.repository.NiveauRepository;

/** Implémentation de {@link ReferentielService}. */
@Service
@Transactional(readOnly = true)
class ReferentielServiceImpl implements ReferentielService {

  private final CycleRepository cycles;
  private final NiveauRepository niveaux;

  ReferentielServiceImpl(CycleRepository cycles, NiveauRepository niveaux) {
    this.cycles = cycles;
    this.niveaux = niveaux;
  }

  @Override
  public Optional<CycleResume> cycle(Long cycleId) {
    if (cycleId == null) {
      return Optional.empty();
    }
    return cycles.findById(cycleId)
        .map(c -> new CycleResume(c.getId(), c.getCode(), c.getLibelle()));
  }

  @Override
  public Optional<NiveauResume> niveau(Long niveauId) {
    if (niveauId == null) {
      return Optional.empty();
    }
    return niveaux.findById(niveauId)
        .map(n -> new NiveauResume(n.getId(), n.getCode(), n.getLibelle(),
            n.getCycle().getId(), n.getCycle().getLibelle()));
  }
}
