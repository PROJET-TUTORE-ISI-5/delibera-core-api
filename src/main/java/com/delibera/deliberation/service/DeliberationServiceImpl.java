package com.delibera.deliberation.service;

import com.delibera.audit.service.AuditService;
import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.service.CalculService;
import com.delibera.calcul.service.CasCritiquesService;
import com.delibera.calcul.service.DossierEtudiant;
import com.delibera.calcul.service.MoteurReglesService;
import com.delibera.calcul.service.SituationCalculee;
import com.delibera.calcul.service.SituationService;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.repository.DeliberationRepository;
import com.delibera.deliberation.service.RapportPreDeliberation.EtudiantSansRegle;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.Note;
import com.delibera.importation.service.InscriptionService;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.StatutAnnee;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.service.ResolutionService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link DeliberationService}. */
@Service
@Transactional(readOnly = true)
class DeliberationServiceImpl implements DeliberationService {

  static final String ANNEE_NON_OUVERTE = "ANNEE_NON_OUVERTE";
  static final String DELIBERATION_EXISTANTE = "DELIBERATION_EXISTANTE";
  static final String PREDELIB_LANCER = "PREDELIB_LANCER";
  static final String DOSSIER_CONSULTER = "DOSSIER_CONSULTER";
  /** Taille des lots de calcul et d'enregistrement (A1, Hibernate batch_size). */
  static final int LOT = 50;

  /** Services appelés. */
  record Dependances(DeliberationRepository deliberations, ReferentielService referentiel,
      ResolutionService resolution, InscriptionService inscriptions, CalculService calcul,
      MoteurReglesService moteur, CasCritiquesService casCritiques,
      SituationService situations, ControleAccesService acces, AuditService audit) {}

  private final Dependances d;
  private final Clock horloge;

  @Autowired
  DeliberationServiceImpl(DeliberationRepository deliberations, ReferentielService referentiel,
      ResolutionService resolution, InscriptionService inscriptions, CalculService calcul,
      MoteurReglesService moteur, CasCritiquesService casCritiques, SituationService situations,
      ControleAccesService acces, AuditService audit) {
    this(new Dependances(deliberations, referentiel, resolution, inscriptions, calcul, moteur,
        casCritiques, situations, acces, audit), Clock.systemUTC());
  }

  DeliberationServiceImpl(Dependances dependances, Clock horloge) {
    this.d = dependances;
    this.horloge = horloge;
  }

  @Override
  @Transactional
  public DeliberationVue creer(Long anneeId, Long niveauId) {
    AnneeAcademique annee = d.referentiel().anneeParId(anneeId);
    Niveau niveau = d.referentiel().niveauParId(niveauId);
    d.acces().verifier(PREDELIB_LANCER, cible(niveau, null));
    if (annee.getStatut() != StatutAnnee.OUVERTE) {
      throw new RegleMetierException(ANNEE_NON_OUVERTE,
          "L'année " + annee.getCode() + " n'est pas ouverte.");
    }
    if (d.deliberations().existsByAnneeIdAndNiveauId(anneeId, niveauId)) {
      throw new ConflitException(DELIBERATION_EXISTANTE, "Une délibération existe déjà pour "
          + niveau.getCode() + " en " + annee.getCode() + ".");
    }
    Deliberation deliberation = d.deliberations().save(new Deliberation(annee, niveau));
    d.audit().journaliser("DELIBERATION_CREEE", "Deliberation", deliberation.getId(),
        deliberation.getId(), niveau.getCode() + " " + annee.getCode(), null, null,
        Map.of("anneeId", anneeId, "niveauId", niveauId));
    return DeliberationVue.de(deliberation, true);
  }

  @Override
  @Transactional
  public RapportPreDeliberation lancerPreDeliberation(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    Niveau niveau = deliberation.getNiveau();
    d.acces().verifier(PREDELIB_LANCER, cible(niveau, deliberationId));
    deliberation.exigerLancable();
    Long anneeId = deliberation.getAnnee().getId();
    boolean figee = deliberation.figer(
        d.resolution().parametresApplicables(anneeId, niveau.getId()),
        d.resolution().reglesActives(niveau.getId()));
    Reglages reglages = deliberation.getParametres().getReglages();

    // Chargement groupé (A1) : aucune requête par étudiant pendant le calcul
    List<InscriptionAnnuelle> inscrites = d.inscriptions().inscriptions(anneeId, niveau.getId());
    List<InscriptionPedagogique> pedagogiques = d.inscriptions().pedagogiques(
        inscrites.stream().map(InscriptionAnnuelle::getId).toList());
    Map<Long, List<InscriptionPedagogique>> pedagogiquesPar = pedagogiques.stream()
        .collect(Collectors.groupingBy(ip -> ip.getInscriptionAnnuelle().getId()));
    Map<Long, List<Note>> notesPar = d.inscriptions()
        .notesActives(pedagogiques.stream().map(InscriptionPedagogique::getId).toList())
        .stream().collect(Collectors.groupingBy(
            n -> n.getInscriptionPedagogique().getInscriptionAnnuelle().getId()));
    Map<Long, List<AcquisEC>> acquisPar = d.inscriptions()
        .acquis(inscrites.stream().map(ia -> ia.getEtudiant().getId()).toList())
        .stream().collect(Collectors.groupingBy(a -> a.getEtudiant().getId()));

    Map<EtatDecision, Integer> parEtat = new EnumMap<>(EtatDecision.class);
    List<EtudiantSansRegle> sansRegle = new ArrayList<>();
    List<SituationCalculee> lot = new ArrayList<>();
    int incompletes = 0;
    for (InscriptionAnnuelle ia : inscrites) {
      Optional<ReglePassage> regle = deliberation.regleApplicable(
          ia.getFiliere() == null ? null : ia.getFiliere().getId(),
          ia.getSpecialite() == null ? null : ia.getSpecialite().getId());
      if (regle.isEmpty()) {
        sansRegle.add(new EtudiantSansRegle(ia.getId(), ia.getEtudiant().getMatricule(),
            ia.getEtudiant().getNom(), ia.getEtudiant().getPrenom()));
        continue;
      }
      // Dettes antérieures : lues dans la dernière délibération clôturée (lot 4 de M7)
      DossierEtudiant dossier = new DossierEtudiant(ia,
          pedagogiquesPar.getOrDefault(ia.getId(), List.of()),
          notesPar.getOrDefault(ia.getId(), List.of()),
          acquisPar.getOrDefault(ia.getEtudiant().getId(), List.of()), List.of(), Map.of());
      SituationCalculee calculee = calculer(dossier, regle.get(), reglages);
      parEtat.merge(calculee.proposition().getEtatPropose(), 1, Integer::sum);
      if (calculee.situation().estIncomplete()) {
        incompletes++;
      }
      lot.add(calculee);
      if (lot.size() == LOT) {
        d.situations().enregistrerTout(deliberationId, lot);
        lot = new ArrayList<>();
      }
    }
    if (!lot.isEmpty()) {
      d.situations().enregistrerTout(deliberationId, lot);
    }
    deliberation.marquerPreDeliberee(LocalDateTime.now(horloge));
    int calculees = parEtat.values().stream().mapToInt(Integer::intValue).sum();
    Map<String, Object> apres = new LinkedHashMap<>();
    apres.put("situations", calculees);
    apres.put("parEtat", parEtat);
    apres.put("incompletes", incompletes);
    apres.put("sansRegle", sansRegle.size());
    apres.put("parametresVersion", deliberation.getParametres().getVersion());
    apres.put("regles", deliberation.getRegles().stream()
        .map(r -> r.getCode() + " v" + r.getVersion()).toList());
    d.audit().journaliser("PRE_DELIBERATION", "Deliberation", deliberationId, deliberationId,
        niveau.getCode() + " " + deliberation.getAnnee().getCode() + " : " + calculees
            + " situations, " + sansRegle.size() + " sans règle",
        null, null, apres);
    return new RapportPreDeliberation(calculees, parEtat, incompletes, sansRegle, figee);
  }

  @Override
  public List<DeliberationVue> lister(Long anneeId, Long niveauId,
      StatutDeliberation statut) {
    return d.deliberations().filtrer(anneeId, niveauId, statut).stream()
        .filter(x -> d.acces().estAutorise(DOSSIER_CONSULTER, cible(x.getNiveau(), x.getId())))
        .map(x -> DeliberationVue.de(x, false))
        .toList();
  }

  @Override
  public DeliberationVue lire(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    d.acces().verifier(DOSSIER_CONSULTER, cible(deliberation.getNiveau(), deliberationId));
    return DeliberationVue.de(deliberation, true);
  }

  @Override
  public List<SituationVue> situations(Long deliberationId, EtatDecision etat) {
    Deliberation deliberation = charger(deliberationId);
    d.acces().verifier(DOSSIER_CONSULTER, cible(deliberation.getNiveau(), deliberationId));
    return d.situations().enVigueur(deliberationId).stream()
        .filter(s -> etat == null || s.getProposition().getEtatPropose() == etat)
        .map(SituationVue::de)
        .toList();
  }

  /** Situation (A3, A4), proposition (A5) et, pour un dossier à délibérer, A6 et A7. */
  private SituationCalculee calculer(DossierEtudiant dossier, ReglePassage regle,
      Reglages reglages) {
    SituationAcademique s = d.calcul().calculerSituation(dossier, reglages, true);
    PropositionDecision p = d.moteur().proposer(s, regle, dossier, reglages);
    p.conditionDerogee().ifPresent(c -> p.completer(
        d.casCritiques().optionsRelevement(s, c, dossier, reglages),
        d.casCritiques().uesPrioritaires(s, c, dossier, reglages)));
    return new SituationCalculee(s, p);
  }

  private Deliberation charger(Long deliberationId) {
    return d.deliberations().trouver(deliberationId)
        .orElseThrow(() -> new RessourceIntrouvableException("Délibération", deliberationId));
  }

  private static Cible cible(Niveau niveau, Long deliberationId) {
    return Cible.deliberation(null, niveau.getCycle().getId(), niveau.getId(), deliberationId);
  }
}
