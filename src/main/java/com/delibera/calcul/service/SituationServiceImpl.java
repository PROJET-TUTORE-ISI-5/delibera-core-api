package com.delibera.calcul.service;

import com.delibera.calcul.repository.SituationAcademiqueRepository;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link SituationService}. */
@Service
@Transactional(readOnly = true)
class SituationServiceImpl implements SituationService {

  private final SituationAcademiqueRepository situations;
  private final Clock horloge;

  @Autowired
  SituationServiceImpl(SituationAcademiqueRepository situations) {
    this(situations, Clock.systemUTC());
  }

  SituationServiceImpl(SituationAcademiqueRepository situations, Clock horloge) {
    this.situations = situations;
    this.horloge = horloge;
  }

  @Override
  @Transactional
  public SituationAcademique enregistrer(Long deliberationId, SituationAcademique situation,
      PropositionDecision proposition) {
    Optional<SituationAcademique> precedente = enVigueur(deliberationId,
        situation.getInscriptionAnnuelle().getId());
    situation.enregistrer(deliberationId, precedente.orElse(null), proposition,
        LocalDateTime.now(horloge));
    // La précédente quitte la vigueur avant l'insertion (index unique partiel)
    precedente.ifPresent(p -> situations.flush());
    return situations.save(situation);
  }

  @Override
  public Optional<SituationAcademique> enVigueur(Long deliberationId,
      Long inscriptionAnnuelleId) {
    return situations.findByDeliberationIdAndInscriptionAnnuelleIdAndEnVigueurTrue(
        deliberationId, inscriptionAnnuelleId);
  }

  @Override
  public List<SituationAcademique> enVigueur(Long deliberationId) {
    return situations.findByDeliberationIdAndEnVigueurTrueOrderByIdAsc(deliberationId);
  }

  @Override
  public List<SituationAcademique> versions(Long deliberationId, Long inscriptionAnnuelleId) {
    return situations.findByDeliberationIdAndInscriptionAnnuelleIdOrderByNumeroVersionAsc(
        deliberationId, inscriptionAnnuelleId);
  }
}
