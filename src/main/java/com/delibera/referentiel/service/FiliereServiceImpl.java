package com.delibera.referentiel.service;

import static com.delibera.referentiel.service.JournalReferentiel.CREATION;
import static com.delibera.referentiel.service.JournalReferentiel.MODIFICATION;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.repository.ClasseRepository;
import com.delibera.referentiel.repository.CycleRepository;
import com.delibera.referentiel.repository.FiliereRepository;
import com.delibera.referentiel.repository.MaquetteUERepository;
import com.delibera.referentiel.repository.NiveauRepository;
import com.delibera.referentiel.repository.SpecialiteRepository;
import com.delibera.referentiel.service.VuesReferentiel.FiliereVue;
import com.delibera.referentiel.service.VuesReferentiel.SpecialiteVue;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link FiliereService}. */
@Service
@Transactional(readOnly = true)
class FiliereServiceImpl implements FiliereService {

  static final String CODE_FILIERE_DEJA_UTILISE = "CODE_FILIERE_DEJA_UTILISE";
  static final String CODE_SPECIALITE_DEJA_UTILISE = "CODE_SPECIALITE_DEJA_UTILISE";
  static final String NIVEAU_UTILISE = "NIVEAU_UTILISE";

  /** Dépôts lus par le service. */
  record Depots(FiliereRepository filieres, SpecialiteRepository specialites,
      CycleRepository cycles, NiveauRepository niveaux, ClasseRepository classes,
      MaquetteUERepository maquettes) {}

  private final Depots depots;
  private final JournalReferentiel journal;

  FiliereServiceImpl(FiliereRepository filieres, SpecialiteRepository specialites,
      CycleRepository cycles, NiveauRepository niveaux, ClasseRepository classes,
      MaquetteUERepository maquettes, JournalReferentiel journal) {
    this.depots = new Depots(filieres, specialites, cycles, niveaux, classes, maquettes);
    this.journal = journal;
  }

  @Override
  public Page<FiliereVue> lister(Long cycleId, Pageable page) {
    Page<Filiere> filieres = cycleId == null ? depots.filieres().findAll(page)
        : depots.filieres().findByCycleId(cycleId, page);
    return filieres.map(FiliereVue::de);
  }

  @Override
  public FiliereVue lire(Long filiereId) {
    return FiliereVue.de(filiere(filiereId));
  }

  @Override
  @Transactional
  public FiliereVue creer(String code, String libelle, Long cycleId, List<Long> niveauIds) {
    if (depots.filieres().existsByCode(code)) {
      throw codeFiliereDejaUtilise(code);
    }
    Filiere filiere = depots.filieres().save(new Filiere(code, libelle,
        Chargement.un(depots.cycles(), cycleId, "Cycle"), niveaux(niveauIds)));
    FiliereVue vue = FiliereVue.de(filiere);
    journal.ecrire("FILIERE", CREATION, "Filiere", filiere.getId(), null, vue);
    return vue;
  }

  @Override
  @Transactional
  public FiliereVue modifier(Long filiereId, String code, String libelle) {
    Filiere filiere = filiere(filiereId);
    if (depots.filieres().existsByCodeAndIdNot(code, filiereId)) {
      throw codeFiliereDejaUtilise(code);
    }
    FiliereVue avant = FiliereVue.de(filiere);
    filiere.modifier(code, libelle);
    return journaliserModification(filiere, avant);
  }

  @Override
  @Transactional
  public FiliereVue definirNiveaux(Long filiereId, List<Long> niveauIds) {
    Filiere filiere = filiere(filiereId);
    FiliereVue avant = FiliereVue.de(filiere);
    List<Niveau> nouveaux = niveaux(niveauIds);
    Set<Long> retires = filiere.getNiveaux().stream().map(Niveau::getId)
        .filter(id -> nouveaux.stream().noneMatch(n -> n.getId().equals(id)))
        .collect(Collectors.toSet());
    if (!retires.isEmpty()
        && (depots.classes().existsByFiliereIdAndNiveauIdIn(filiereId, retires)
            || depots.maquettes().existsPourFiliereEtNiveaux(filiereId, retires))) {
      throw new ConflitException(NIVEAU_UTILISE, "Une classe ou une maquette relie encore la "
          + "filière " + filiere.getCode() + " à un niveau retiré.");
    }
    filiere.couvrir(nouveaux);
    return journaliserModification(filiere, avant);
  }

  private FiliereVue journaliserModification(Filiere filiere, FiliereVue avant) {
    FiliereVue apres = FiliereVue.de(filiere);
    if (!apres.equals(avant)) {
      journal.ecrire("FILIERE", MODIFICATION, "Filiere", filiere.getId(), avant, apres);
    }
    return apres;
  }

  @Override
  public Page<SpecialiteVue> listerSpecialites(Long filiereId, Pageable page) {
    Page<Specialite> specialites = filiereId == null ? depots.specialites().findAll(page)
        : depots.specialites().findByFiliereId(filiereId, page);
    return specialites.map(SpecialiteVue::de);
  }

  @Override
  public SpecialiteVue lireSpecialite(Long specialiteId) {
    return SpecialiteVue.de(Chargement.un(depots.specialites(), specialiteId, "Spécialité"));
  }

  @Override
  @Transactional
  public SpecialiteVue creerSpecialite(Long filiereId, String code, String libelle) {
    if (depots.specialites().existsByCode(code)) {
      throw codeSpecialiteDejaUtilise(code);
    }
    Specialite specialite = depots.specialites().save(
        new Specialite(code, libelle, filiere(filiereId)));
    SpecialiteVue vue = SpecialiteVue.de(specialite);
    journal.ecrire("SPECIALITE", CREATION, "Specialite", specialite.getId(), null, vue);
    return vue;
  }

  @Override
  @Transactional
  public SpecialiteVue modifierSpecialite(Long specialiteId, String code, String libelle) {
    Specialite specialite = Chargement.un(depots.specialites(), specialiteId, "Spécialité");
    if (depots.specialites().existsByCodeAndIdNot(code, specialiteId)) {
      throw codeSpecialiteDejaUtilise(code);
    }
    SpecialiteVue avant = SpecialiteVue.de(specialite);
    specialite.modifier(code, libelle);
    SpecialiteVue apres = SpecialiteVue.de(specialite);
    if (!apres.equals(avant)) {
      journal.ecrire("SPECIALITE", MODIFICATION, "Specialite", specialiteId, avant, apres);
    }
    return apres;
  }

  private Filiere filiere(Long filiereId) {
    return Chargement.un(depots.filieres(), filiereId, "Filière");
  }

  private List<Niveau> niveaux(List<Long> niveauIds) {
    return Chargement.tous(depots.niveaux(), niveauIds, "Niveau");
  }

  private static ConflitException codeFiliereDejaUtilise(String code) {
    return new ConflitException(CODE_FILIERE_DEJA_UTILISE,
        "Le code de filière " + code + " est déjà utilisé dans l'école.");
  }

  private static ConflitException codeSpecialiteDejaUtilise(String code) {
    return new ConflitException(CODE_SPECIALITE_DEJA_UTILISE,
        "Le code de spécialité " + code + " est déjà utilisé dans l'école.");
  }
}
