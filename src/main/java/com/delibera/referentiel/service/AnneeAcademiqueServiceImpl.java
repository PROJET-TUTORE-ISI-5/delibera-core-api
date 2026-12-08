package com.delibera.referentiel.service;

import static com.delibera.referentiel.service.JournalReferentiel.CREATION;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Semestre;
import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.TypeSession;
import com.delibera.referentiel.repository.AnneeAcademiqueRepository;
import com.delibera.referentiel.repository.SemestreRepository;
import com.delibera.referentiel.repository.SessionEvaluationRepository;
import com.delibera.referentiel.service.VuesReferentiel.AnneeVue;
import com.delibera.referentiel.service.VuesReferentiel.SemestreVue;
import com.delibera.referentiel.service.VuesReferentiel.SessionVue;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link AnneeAcademiqueService}. */
@Service
@Transactional(readOnly = true)
class AnneeAcademiqueServiceImpl implements AnneeAcademiqueService {

  static final String CODE_ANNEE_DEJA_UTILISE = "CODE_ANNEE_DEJA_UTILISE";
  static final String RANG_SEMESTRE_DEJA_UTILISE = "RANG_SEMESTRE_DEJA_UTILISE";
  static final String SESSION_DEJA_DEFINIE = "SESSION_DEJA_DEFINIE";
  private static final String ANNEE = "ANNEE";

  private final AnneeAcademiqueRepository annees;
  private final SemestreRepository semestres;
  private final SessionEvaluationRepository sessions;
  private final JournalReferentiel journal;

  AnneeAcademiqueServiceImpl(AnneeAcademiqueRepository annees, SemestreRepository semestres,
      SessionEvaluationRepository sessions, JournalReferentiel journal) {
    this.annees = annees;
    this.semestres = semestres;
    this.sessions = sessions;
    this.journal = journal;
  }

  @Override
  public Page<AnneeVue> lister(Pageable page) {
    return annees.findAll(page).map(AnneeVue::de);
  }

  @Override
  public AnneeVue lire(Long anneeId) {
    return AnneeVue.de(annee(anneeId));
  }

  @Override
  @Transactional
  public AnneeVue creer(String code, LocalDate dateDebut, LocalDate dateFin) {
    if (annees.existsByCode(code)) {
      throw new ConflitException(CODE_ANNEE_DEJA_UTILISE,
          "Le code d'année " + code + " est déjà utilisé dans l'école.");
    }
    AnneeAcademique annee = annees.save(new AnneeAcademique(code, dateDebut, dateFin));
    AnneeVue vue = AnneeVue.de(annee);
    journal.ecrire(ANNEE, CREATION, "AnneeAcademique", annee.getId(), null, vue);
    return vue;
  }

  @Override
  @Transactional
  public AnneeVue ouvrir(Long anneeId) {
    return transition(anneeId, "OUVERTURE", AnneeAcademique::ouvrir);
  }

  @Override
  @Transactional
  public AnneeVue cloturer(Long anneeId) {
    return transition(anneeId, "CLOTURE", AnneeAcademique::cloturer);
  }

  @Override
  @Transactional
  public AnneeVue archiver(Long anneeId) {
    return transition(anneeId, "ARCHIVAGE", AnneeAcademique::archiver);
  }

  private AnneeVue transition(Long anneeId, String action, Consumer<AnneeAcademique> changement) {
    AnneeAcademique annee = annee(anneeId);
    AnneeVue avant = AnneeVue.de(annee);
    changement.accept(annee);
    AnneeVue apres = AnneeVue.de(annee);
    journal.ecrire(ANNEE, action, "AnneeAcademique", anneeId, avant, apres);
    return apres;
  }

  @Override
  public List<SemestreVue> semestres(Long anneeId) {
    annee(anneeId);
    return semestres.findByAnneeAcademiqueIdOrderByRang(anneeId).stream()
        .map(SemestreVue::de).toList();
  }

  @Override
  @Transactional
  public SemestreVue ajouterSemestre(Long anneeId, String libelle, int rang) {
    AnneeAcademique annee = annee(anneeId);
    if (semestres.existsByAnneeAcademiqueIdAndRang(anneeId, rang)) {
      throw new ConflitException(RANG_SEMESTRE_DEJA_UTILISE, "L'année " + annee.getCode()
          + " a déjà un semestre de rang " + rang + ".");
    }
    Semestre semestre = semestres.save(new Semestre(annee, libelle, rang));
    SemestreVue vue = SemestreVue.de(semestre);
    journal.ecrire("SEMESTRE", CREATION, "Semestre", semestre.getId(), null, vue);
    return vue;
  }

  @Override
  public List<SessionVue> sessions(Long anneeId) {
    annee(anneeId);
    return sessions.findByAnneeAcademiqueIdOrderByDateDebut(anneeId).stream()
        .map(SessionVue::de).toList();
  }

  @Override
  @Transactional
  public SessionVue ajouterSession(Long anneeId, TypeSession type, LocalDate dateDebut,
      LocalDate dateFin) {
    AnneeAcademique annee = annee(anneeId);
    if (sessions.findByAnneeAcademiqueIdAndType(anneeId, type).isPresent()) {
      throw new ConflitException(SESSION_DEJA_DEFINIE, "L'année " + annee.getCode()
          + " a déjà une session " + type + ".");
    }
    SessionEvaluation session = sessions.save(
        new SessionEvaluation(annee, type, dateDebut, dateFin));
    SessionVue vue = SessionVue.de(session);
    journal.ecrire("SESSION", CREATION, "SessionEvaluation", session.getId(), null, vue);
    return vue;
  }

  private AnneeAcademique annee(Long anneeId) {
    return annees.findById(anneeId)
        .orElseThrow(() -> new RessourceIntrouvableException("Année académique", anneeId));
  }
}
