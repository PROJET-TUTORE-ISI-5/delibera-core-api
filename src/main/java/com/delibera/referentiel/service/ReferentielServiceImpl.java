package com.delibera.referentiel.service;

import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.TypeSession;
import com.delibera.referentiel.domaine.UE;
import com.delibera.referentiel.repository.AnneeAcademiqueRepository;
import com.delibera.referentiel.repository.CycleRepository;
import com.delibera.referentiel.repository.ECRepository;
import com.delibera.referentiel.repository.FiliereRepository;
import com.delibera.referentiel.repository.MaquetteUERepository;
import com.delibera.referentiel.repository.NiveauRepository;
import com.delibera.referentiel.repository.SessionEvaluationRepository;
import com.delibera.referentiel.repository.UERepository;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ReferentielService}. */
@Service
@Transactional(readOnly = true)
class ReferentielServiceImpl implements ReferentielService {

  /** Dépôts lus par le service. */
  record Depots(CycleRepository cycles, NiveauRepository niveaux,
      AnneeAcademiqueRepository annees, FiliereRepository filieres, UERepository ues,
      ECRepository ecs, MaquetteUERepository maquettes, SessionEvaluationRepository sessions) {}

  private final Depots depots;

  ReferentielServiceImpl(CycleRepository cycles, NiveauRepository niveaux,
      AnneeAcademiqueRepository annees, FiliereRepository filieres, UERepository ues,
      ECRepository ecs, MaquetteUERepository maquettes, SessionEvaluationRepository sessions) {
    this.depots = new Depots(cycles, niveaux, annees, filieres, ues, ecs, maquettes, sessions);
  }

  @Override
  public Optional<CycleResume> cycle(Long cycleId) {
    if (cycleId == null) {
      return Optional.empty();
    }
    return depots.cycles().findById(cycleId)
        .map(c -> new CycleResume(c.getId(), c.getCode(), c.getLibelle()));
  }

  @Override
  public Optional<NiveauResume> niveau(Long niveauId) {
    if (niveauId == null) {
      return Optional.empty();
    }
    return depots.niveaux().findById(niveauId)
        .map(n -> new NiveauResume(n.getId(), n.getCode(), n.getLibelle(),
            n.getCycle().getId(), n.getCycle().getLibelle()));
  }

  @Override
  public AnneeAcademique anneeParCode(String code) {
    return depots.annees().findByCode(code)
        .orElseThrow(() -> new RessourceIntrouvableException("Année académique", code));
  }

  @Override
  public Niveau niveauParCode(String code) {
    return depots.niveaux().findByCode(code)
        .orElseThrow(() -> new RessourceIntrouvableException("Niveau", code));
  }

  @Override
  public Optional<Niveau> niveauSuivant(Long niveauId) {
    if (niveauId == null) {
      return Optional.empty();
    }
    return depots.niveaux().findById(niveauId).map(Niveau::getNiveauSuivant);
  }

  @Override
  public Filiere filiereParCode(String code) {
    return depots.filieres().findByCode(code)
        .orElseThrow(() -> new RessourceIntrouvableException("Filière", code));
  }

  @Override
  public UE ueParCode(String codeUE) {
    return depots.ues().findByCodeUE(codeUE)
        .orElseThrow(() -> new RessourceIntrouvableException("UE", codeUE));
  }

  @Override
  public EC ecParCode(String codeEC) {
    return depots.ecs().findByCodeEC(codeEC)
        .orElseThrow(() -> new RessourceIntrouvableException("EC", codeEC));
  }

  @Override
  public List<MaquetteUE> maquettes(Long anneeId, Long niveauId) {
    Objects.requireNonNull(anneeId, "anneeId");
    Objects.requireNonNull(niveauId, "niveauId");
    List<MaquetteUE> maquettes = depots.maquettes().rechercher(anneeId, niveauId);
    for (MaquetteUE maquette : maquettes) {
      Hibernate.initialize(maquette.getFilieres());
      Hibernate.initialize(maquette.getSpecialites());
      for (Enseignement enseignement : maquette.getEnseignements()) {
        Hibernate.initialize(enseignement.getEc());
        Hibernate.initialize(enseignement.getTypesEvaluation());
      }
    }
    return maquettes;
  }

  @Override
  public boolean filiereCouvre(Long filiereId, Long niveauId) {
    return filiereId != null && niveauId != null
        && depots.filieres().couvre(filiereId, niveauId);
  }

  @Override
  public SessionEvaluation session(Long anneeId, TypeSession type) {
    return depots.sessions().findByAnneeAcademiqueIdAndType(anneeId, type)
        .orElseThrow(() -> new RessourceIntrouvableException("Session " + type + " de l'année",
            anneeId));
  }
}
