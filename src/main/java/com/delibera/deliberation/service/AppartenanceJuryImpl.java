package com.delibera.deliberation.service;

import com.delibera.deliberation.repository.MembreJuryRepository;
import com.delibera.securite.domaine.QualiteJury;
import com.delibera.securite.service.AppartenanceJury;
import com.delibera.securite.service.DesignationJury;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Appartenance au jury, lue par le contrôle d'accès de M1 (A8). */
@Service
@Transactional(readOnly = true)
class AppartenanceJuryImpl implements AppartenanceJury {

  private final MembreJuryRepository membres;

  AppartenanceJuryImpl(MembreJuryRepository membres) {
    this.membres = membres;
  }

  @Override
  public Optional<QualiteJury> qualite(Long utilisateurId, Long deliberationId) {
    return membres.qualite(utilisateurId, deliberationId);
  }

  @Override
  public List<DesignationJury> designations(Long utilisateurId) {
    return membres.designations(utilisateurId).stream()
        .map(m -> new DesignationJury(m.getDeliberation().getId(), m.getQualite(),
            m.getDeliberation().getAnnee().getCode(), m.getDeliberation().getNiveau().getCode(),
            m.getDeliberation().getStatut().name()))
        .toList();
  }
}
