package com.delibera.referentiel.service;

import static com.delibera.referentiel.service.JournalReferentiel.CREATION;
import static com.delibera.referentiel.service.JournalReferentiel.MODIFICATION;
import static com.delibera.referentiel.service.JournalReferentiel.SUPPRESSION;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionEnseignement;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionTypeEvaluation;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Semestre;
import com.delibera.referentiel.domaine.UE;
import com.delibera.referentiel.repository.ECRepository;
import com.delibera.referentiel.repository.FiliereRepository;
import com.delibera.referentiel.repository.MaquetteUERepository;
import com.delibera.referentiel.repository.NiveauRepository;
import com.delibera.referentiel.repository.SemestreRepository;
import com.delibera.referentiel.repository.SpecialiteRepository;
import com.delibera.referentiel.repository.UERepository;
import com.delibera.referentiel.service.VuesReferentiel.DonneesEnseignement;
import com.delibera.referentiel.service.VuesReferentiel.DonneesMaquette;
import com.delibera.referentiel.service.VuesReferentiel.MaquetteVue;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link MaquetteService}. */
@Service
@Transactional(readOnly = true)
class MaquetteServiceImpl implements MaquetteService {

  static final String MAQUETTE_DEJA_DEFINIE = "MAQUETTE_DEJA_DEFINIE";
  private static final String MAQUETTE = "MAQUETTE";
  private static final String ENTITE = "MaquetteUE";

  /** Dépôts lus par le service. */
  record Depots(MaquetteUERepository maquettes, UERepository ues, ECRepository ecs,
      NiveauRepository niveaux, SemestreRepository semestres, FiliereRepository filieres,
      SpecialiteRepository specialites) {}

  private final Depots depots;
  private final JournalReferentiel journal;

  MaquetteServiceImpl(MaquetteUERepository maquettes, UERepository ues, ECRepository ecs,
      NiveauRepository niveaux, SemestreRepository semestres, FiliereRepository filieres,
      SpecialiteRepository specialites, JournalReferentiel journal) {
    this.depots = new Depots(maquettes, ues, ecs, niveaux, semestres, filieres, specialites);
    this.journal = journal;
  }

  @Override
  public List<MaquetteVue> lister(Long anneeId, Long niveauId) {
    return depots.maquettes().rechercher(anneeId, niveauId).stream()
        .map(MaquetteVue::de).toList();
  }

  @Override
  public MaquetteVue lire(Long maquetteId) {
    return MaquetteVue.de(maquette(maquetteId));
  }

  @Override
  @Transactional
  public MaquetteVue creer(DonneesMaquette d) {
    if (depots.maquettes().existsByUeIdAndNiveauIdAndSemestreId(d.ueId(), d.niveauId(),
        d.semestreId())) {
      throw dejaDefinie();
    }
    UE ue = Chargement.un(depots.ues(), d.ueId(), "UE");
    MaquetteUE maquette = depots.maquettes().save(new MaquetteUE(ue, niveau(d), semestre(d),
        d.obligatoire(), Chargement.tous(depots.filieres(), d.filiereIds(), "Filière"),
        Chargement.tous(depots.specialites(), d.specialiteIds(), "Spécialité"),
        enseignements(d)));
    MaquetteVue vue = MaquetteVue.de(maquette);
    journal.ecrire(MAQUETTE, CREATION, ENTITE, maquette.getId(), null, vue);
    return vue;
  }

  @Override
  @Transactional
  public MaquetteVue modifier(Long maquetteId, DonneesMaquette d) {
    MaquetteUE maquette = maquette(maquetteId);
    if (depots.maquettes().existsByUeIdAndNiveauIdAndSemestreIdAndIdNot(d.ueId(), d.niveauId(),
        d.semestreId(), maquetteId)) {
      throw dejaDefinie();
    }
    MaquetteVue avant = MaquetteVue.de(maquette);
    maquette.definir(Chargement.un(depots.ues(), d.ueId(), "UE"), niveau(d), semestre(d),
        d.obligatoire(), Chargement.tous(depots.filieres(), d.filiereIds(), "Filière"),
        Chargement.tous(depots.specialites(), d.specialiteIds(), "Spécialité"),
        enseignements(d));
    // Identifiants des nouveaux enseignements et types d'évaluation, pour la réponse.
    depots.maquettes().flush();
    MaquetteVue apres = MaquetteVue.de(maquette);
    if (!apres.equals(avant)) {
      journal.ecrire(MAQUETTE, MODIFICATION, ENTITE, maquetteId, avant, apres);
    }
    return apres;
  }

  @Override
  @Transactional
  public void supprimer(Long maquetteId) {
    MaquetteUE maquette = maquette(maquetteId);
    maquette.getSemestre().getAnneeAcademique().exigerModifiable();
    MaquetteVue avant = MaquetteVue.de(maquette);
    depots.maquettes().delete(maquette);
    journal.ecrire(MAQUETTE, SUPPRESSION, ENTITE, maquetteId, avant, null);
  }

  private MaquetteUE maquette(Long maquetteId) {
    return Chargement.un(depots.maquettes(), maquetteId, "Maquette");
  }

  private Niveau niveau(DonneesMaquette d) {
    return Chargement.un(depots.niveaux(), d.niveauId(), "Niveau");
  }

  private Semestre semestre(DonneesMaquette d) {
    return Chargement.un(depots.semestres(), d.semestreId(), "Semestre");
  }

  private List<DefinitionEnseignement> enseignements(DonneesMaquette d) {
    Map<Long, EC> ecs = Chargement.tous(depots.ecs(),
            d.enseignements().stream().map(DonneesEnseignement::ecId).toList(), "EC")
        .stream().collect(Collectors.toMap(EC::getId, Function.identity()));
    return d.enseignements().stream()
        .map(e -> new DefinitionEnseignement(ecs.get(e.ecId()), e.credits(),
            e.typesEvaluation().stream()
                .map(t -> new DefinitionTypeEvaluation(t.nature(), t.libelle(), t.pourcentage()))
                .toList()))
        .toList();
  }

  private static ConflitException dejaDefinie() {
    return new ConflitException(MAQUETTE_DEJA_DEFINIE,
        "Cette UE est déjà programmée à ce niveau et à ce semestre.");
  }
}
