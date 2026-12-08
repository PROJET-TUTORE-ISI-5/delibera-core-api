package com.delibera.referentiel.service;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.repository.CycleRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link CycleService}. */
@Service
@Transactional(readOnly = true)
class CycleServiceImpl implements CycleService {

  static final String CODE_CYCLE_DEJA_UTILISE = "CODE_CYCLE_DEJA_UTILISE";

  private final CycleRepository cycles;
  private final JournalReferentiel journal;

  CycleServiceImpl(CycleRepository cycles, JournalReferentiel journal) {
    this.cycles = cycles;
    this.journal = journal;
  }

  @Override
  public Page<Cycle> lister(Pageable page) {
    return cycles.findAll(page);
  }

  @Override
  public Cycle lire(Long cycleId) {
    return cycles.findById(cycleId)
        .orElseThrow(() -> new RessourceIntrouvableException("Cycle", cycleId));
  }

  @Override
  @Transactional
  public Cycle creer(String code, String libelle) {
    if (cycles.existsByCode(code)) {
      throw codeDejaUtilise(code);
    }
    Cycle cycle = cycles.save(new Cycle(code, libelle));
    journal.ecrire("CYCLE", JournalReferentiel.CREATION, "Cycle", cycle.getId(), null,
        VuesReferentiel.Reference.de(cycle));
    return cycle;
  }

  @Override
  @Transactional
  public Cycle modifier(Long cycleId, String code, String libelle) {
    Cycle cycle = lire(cycleId);
    if (cycles.existsByCodeAndIdNot(code, cycleId)) {
      throw codeDejaUtilise(code);
    }
    var avant = VuesReferentiel.Reference.de(cycle);
    cycle.modifier(code, libelle);
    var apres = VuesReferentiel.Reference.de(cycle);
    if (!apres.equals(avant)) {
      journal.ecrire("CYCLE", JournalReferentiel.MODIFICATION, "Cycle", cycleId, avant, apres);
    }
    return cycle;
  }

  private static ConflitException codeDejaUtilise(String code) {
    return new ConflitException(CODE_CYCLE_DEJA_UTILISE,
        "Le code de cycle " + code + " est déjà utilisé dans l'école.");
  }
}
