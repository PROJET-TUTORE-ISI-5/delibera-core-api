package com.delibera.referentiel.service;

import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Classe;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.domaine.TypeSession;
import com.delibera.referentiel.domaine.UE;
import com.delibera.referentiel.repository.AnneeAcademiqueRepository;
import com.delibera.referentiel.repository.ClasseRepository;
import com.delibera.referentiel.repository.CycleRepository;
import com.delibera.referentiel.repository.ECRepository;
import com.delibera.referentiel.repository.FiliereRepository;
import com.delibera.referentiel.repository.MaquetteUERepository;
import com.delibera.referentiel.repository.NiveauRepository;
import com.delibera.referentiel.repository.SessionEvaluationRepository;
import com.delibera.referentiel.repository.SpecialiteRepository;
import com.delibera.referentiel.repository.UERepository;
import java.util.Comparator;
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
      ECRepository ecs, MaquetteUERepository maquettes, SessionEvaluationRepository sessions,
      SpecialiteRepository specialites, ClasseRepository classes) {}

  private final Depots depots;

  ReferentielServiceImpl(CycleRepository cycles, NiveauRepository niveaux,
      AnneeAcademiqueRepository annees, FiliereRepository filieres, UERepository ues,
      ECRepository ecs, MaquetteUERepository maquettes, SessionEvaluationRepository sessions,
      SpecialiteRepository specialites, ClasseRepository classes) {
    this.depots = new Depots(cycles, niveaux, annees, filieres, ues, ecs, maquettes, sessions,
        specialites, classes);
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

  @Override
  public AnneeAcademique anneeParId(Long anneeId) {
    return Chargement.un(depots.annees(), anneeId, "Année académique");
  }

  @Override
  public Cycle cycleParId(Long cycleId) {
    return Chargement.un(depots.cycles(), cycleId, "Cycle");
  }

  @Override
  public Niveau niveauParId(Long niveauId) {
    return Chargement.un(depots.niveaux(), niveauId, "Niveau");
  }

  @Override
  public Filiere filiereParId(Long filiereId) {
    return Chargement.un(depots.filieres(), filiereId, "Filière");
  }

  @Override
  public Specialite specialiteParId(Long specialiteId) {
    return Chargement.un(depots.specialites(), specialiteId, "Spécialité");
  }

  @Override
  public UE ueParId(Long ueId) {
    return Chargement.un(depots.ues(), ueId, "UE");
  }

  @Override
  public List<Niveau> niveaux() {
    return depots.niveaux().findAll().stream()
        .sorted(Comparator.comparing((Niveau n) -> n.getCycle().getCode())
            .thenComparingInt(Niveau::getNumero))
        .toList();
  }

  @Override
  public List<Filiere> filieres() {
    return depots.filieres().toutes();
  }

  @Override
  public List<Specialite> specialites() {
    return depots.specialites().toutes();
  }

  @Override
  public List<Classe> classes(Long anneeId) {
    return depots.classes().findByAnneeAcademiqueId(Objects.requireNonNull(anneeId, "anneeId"));
  }
}
