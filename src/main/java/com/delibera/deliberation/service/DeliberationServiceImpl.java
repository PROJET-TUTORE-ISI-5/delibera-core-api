package com.delibera.deliberation.service;

import com.delibera.audit.service.AuditService;
import com.delibera.calcul.domaine.Dette;
import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.service.CreditsReputes;
import com.delibera.calcul.service.DossierEtudiant;
import com.delibera.calcul.service.SituationCalculee;
import com.delibera.calcul.service.SituationService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.deliberation.domaine.DecisionJury;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.MembreJury;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.repository.DecisionJuryRepository;
import com.delibera.deliberation.repository.DeliberationRepository;
import com.delibera.deliberation.repository.ReclamationRepository;
import com.delibera.deliberation.repository.RelevementNoteRepository;
import com.delibera.deliberation.service.RapportPreDeliberation.EtudiantSansRegle;
import com.delibera.deliberation.service.RapportPreDeliberation.RepriseSansDette;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.MotifInscriptionEC;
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
import com.delibera.securite.service.ComptesJury;
import com.delibera.securite.service.ComptesJury.CompteJury;
import com.delibera.securite.service.ControleAccesService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
  static final String JURY_CONSTITUER = "JURY_CONSTITUER";
  static final String DELIB_VALIDER = "DELIB_VALIDER";
  /** Taille des lots de calcul et d'enregistrement (A1, Hibernate batch_size). */
  static final int LOT = 50;

  /** Services appelés. */
  record Dependances(DeliberationRepository deliberations, ReferentielService referentiel,
      ResolutionService resolution, InscriptionService inscriptions, CalculSituations calcul,
      SituationService situations, ControleAccesService acces, AuditService audit,
      ComptesJury comptes, DesignationsJury designations, DecisionJuryRepository decisions,
      RelevementNoteRepository relevements, ReclamationRepository reclamations,
      ControlesCloture controles) {}

  private final Dependances d;
  private final Clock horloge;

  @Autowired
  DeliberationServiceImpl(DeliberationRepository deliberations, ReferentielService referentiel,
      ResolutionService resolution, InscriptionService inscriptions, CalculSituations calcul,
      SituationService situations, ControleAccesService acces, AuditService audit,
      ComptesJury comptes, DesignationsJury designations, DecisionJuryRepository decisions,
      RelevementNoteRepository relevements, ReclamationRepository reclamations,
      ControlesCloture controles) {
    this(new Dependances(deliberations, referentiel, resolution, inscriptions, calcul,
        situations, acces, audit, comptes, designations, decisions, relevements, reclamations,
        controles),
        Clock.systemUTC());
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
    return vue(deliberation, true);
  }

  @Override
  @Transactional
  public DeliberationVue constituerJury(Long deliberationId, Long presidentId,
      List<Long> membreIds) {
    Deliberation deliberation = charger(deliberationId);
    d.acces().verifier(JURY_CONSTITUER, cible(deliberation.getNiveau(), deliberationId));
    List<Long> designes = new ArrayList<>();
    designes.add(presidentId);
    if (membreIds != null) {
      designes.addAll(membreIds);
    }
    Map<Long, CompteJury> comptes = d.comptes().comptes(designes.stream()
        .filter(Objects::nonNull).distinct().toList());
    List<String> refuses = designes.stream().filter(Objects::nonNull).distinct()
        .filter(id -> comptes.get(id) == null || !comptes.get(id).actif())
        .map(String::valueOf).toList();
    if (!refuses.isEmpty()) {
      throw new RegleMetierException(Deliberation.JURY_INVALIDE, "Seuls les comptes actifs de "
          + "l'école peuvent être désignés (comptes refusés : " + String.join(", ", refuses)
          + ").");
    }
    List<Long> retires = deliberation.getJury().stream()
        .filter(m -> !designes.contains(m.getUtilisateurId()))
        .map(MembreJury::getId).toList();
    if (!retires.isEmpty() && (d.decisions().existePourMembres(retires)
        || d.relevements().existePourMembres(retires))) {
      throw new RegleMetierException(Deliberation.JURY_INVALIDE, "Une personne qui a déjà "
          + "statué ou relevé une note reste dans le jury (décision 0021).");
    }
    List<Map<String, Object>> avant = composition(deliberation, comptes);
    List<MembreJury> aPrevenir = deliberation.constituerJury(presidentId, membreIds,
        d.designations().aujourdhui());
    List<Map<String, Object>> apres = composition(deliberation, comptes);
    d.audit().journaliser("JURY_CONSTITUE", "Deliberation", deliberationId, deliberationId,
        "Jury de " + deliberation.getNiveau().getCode() + " " + deliberation.getAnnee().getCode()
            + " : " + comptes.get(presidentId).nomComplet() + " (président), "
            + (deliberation.getJury().size() - 1) + " membre(s)",
        null, avant.isEmpty() ? null : Map.of("jury", avant), Map.of("jury", apres));
    aPrevenir.forEach(m -> d.designations().prevenir(deliberation, m,
        comptes.get(m.getUtilisateurId())));
    return vue(deliberation, true);
  }

  @Override
  @Transactional
  public DeliberationVue ouvrirSeance(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    Cible cible = cible(deliberation.getNiveau(), deliberationId);
    if (!d.acces().estAutorise(DELIB_VALIDER, cible)) {
      d.acces().verifier(PREDELIB_LANCER, cible);
    }
    StatutDeliberation avant = deliberation.getStatut();
    if (deliberation.getStatut() == StatutDeliberation.PRE_DELIBEREE) {
      // Gel des versions à l'ouverture de la séance (décision 0041)
      Long niveauId = deliberation.getNiveau().getId();
      deliberation.exigerVersionsAJour(
          d.resolution().parametresApplicables(deliberation.getAnnee().getId(), niveauId),
          d.resolution().reglesActives(niveauId));
      // Après l'ouverture, une note signalée ne se traite plus (décisions 0032 et 0046)
      long signalees = d.controles().notesSignalees(deliberation);
      if (signalees > 0) {
        throw new RegleMetierException(ControlesCloture.NOTES_SIGNALEES, "Ouverture impossible : "
            + signalees + " note(s) de rattrapage signalée(s) à confirmer ou à exclure.");
      }
    }
    deliberation.ouvrirSeance(LocalDateTime.now(horloge));
    d.audit().journaliser("SEANCE_OUVERTE", "Deliberation", deliberationId, deliberationId,
        "Séance de " + deliberation.getNiveau().getCode() + " "
            + deliberation.getAnnee().getCode() + " ouverte",
        null, Map.of("statut", avant), Map.of("statut", deliberation.getStatut()));
    d.designations().seanceOuverte(deliberation);
    return vue(deliberation, true);
  }

  @Override
  @Transactional
  public RapportPreDeliberation lancerPreDeliberation(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    Niveau niveau = deliberation.getNiveau();
    d.acces().verifier(PREDELIB_LANCER, cible(niveau, deliberationId));
    deliberation.exigerLancable();
    Long anneeId = deliberation.getAnnee().getId();
    boolean figee = deliberation.retenirVersions(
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
    Map<Long, List<Dette>> dettesPar = d.calcul().dettesAnterieures(deliberation,
        inscrites.stream().map(ia -> ia.getEtudiant().getId()).toList());
    // Reprises encore sans lien : rattachées à la dette ouverte du même EC (décision 0024)
    int rattachees = 0;
    List<RepriseSansDette> sansDette = new ArrayList<>();
    for (InscriptionPedagogique ip : pedagogiques) {
      if (ip.getMotif() != MotifInscriptionEC.DETTE || ip.getDetteId() != null) {
        continue;
      }
      InscriptionAnnuelle ia = ip.getInscriptionAnnuelle();
      Long ec = ip.getEnseignement().getEc().getId();
      Optional<Dette> dette = dettesPar.getOrDefault(ia.getEtudiant().getId(), List.of())
          .stream().filter(x -> x.getEc().getId().equals(ec)).findFirst();
      if (dette.isPresent()) {
        ip.rattacherDette(dette.get().getId());
        rattachees++;
      } else {
        sansDette.add(new RepriseSansDette(ia.getId(), ia.getEtudiant().getMatricule(),
            ia.getEtudiant().getNom(), ia.getEtudiant().getPrenom(),
            ip.getEnseignement().getEc().getCodeEC()));
      }
    }
    Map<Long, List<AcquisEC>> acquisPar = CalculSituations.anterieurs(deliberation,
            d.inscriptions().acquis(inscrites.stream().map(ia -> ia.getEtudiant().getId())
                .toList()))
        .stream().collect(Collectors.groupingBy(a -> a.getEtudiant().getId()));

    PresomptionCredits.Contexte presomption = d.calcul().presomption(deliberation, reglages);
    int avecReputes = 0;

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
      List<InscriptionPedagogique> sesPedagogiques =
          pedagogiquesPar.getOrDefault(ia.getId(), List.of());
      List<AcquisEC> sesAcquis = acquisPar.getOrDefault(ia.getEtudiant().getId(), List.of());
      List<Dette> sesDettes = dettesPar.getOrDefault(ia.getEtudiant().getId(), List.of());
      CreditsReputes reputes = PresomptionCredits.calculer(presomption, ia, sesPedagogiques,
          sesAcquis, sesDettes);
      if (reputes.total() > 0) {
        avecReputes++;
      }
      DossierEtudiant dossier = new DossierEtudiant(ia, sesPedagogiques,
          notesPar.getOrDefault(ia.getId(), List.of()), sesAcquis, sesDettes, Map.of(), reputes);
      SituationCalculee calculee = d.calcul().calculer(dossier, regle.get(), reglages);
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
    apres.put("reprisesRattachees", rattachees);
    apres.put("reprisesSansDette", sansDette.size());
    apres.put("creditsReputes", avecReputes);
    apres.put("parametresVersion", deliberation.getParametres().getVersion());
    apres.put("regles", deliberation.getRegles().stream()
        .map(r -> r.getCode() + " v" + r.getVersion()).toList());
    d.audit().journaliser("PRE_DELIBERATION", "Deliberation", deliberationId, deliberationId,
        niveau.getCode() + " " + deliberation.getAnnee().getCode() + " : " + calculees
            + " situations, " + sansRegle.size() + " sans règle",
        null, null, apres);
    return new RapportPreDeliberation(calculees, parEtat, incompletes, sansRegle, figee,
        rattachees, sansDette);
  }

  @Override
  public List<DeliberationVue> lister(Long anneeId, Long niveauId,
      StatutDeliberation statut) {
    if (ContexteEcole.ecoleCourante().filter(e -> e != ContexteEcole.AUCUNE_ECOLE).isEmpty()) {
      throw new AccesRefuseException("Les délibérations appartiennent aux écoles : un compte de "
          + "la plateforme ne les voit pas.");
    }
    List<Deliberation> visibles = d.deliberations().filtrer(anneeId, niveauId, statut).stream()
        .filter(x -> peutLire(cible(x.getNiveau(), x.getId())))
        .toList();
    Map<Long, CompteJury> comptes = comptesDuJury(visibles.stream()
        .flatMap(x -> x.getJury().stream()).map(MembreJury::getUtilisateurId).toList());
    return visibles.stream().map(x -> DeliberationVue.de(x, false, comptes, null)).toList();
  }

  @Override
  public PorteeDeliberation portee(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    return new PorteeDeliberation(deliberation.getId(),
        deliberation.getNiveau().getCycle().getId(), deliberation.getNiveau().getId(),
        deliberation.getAnnee().getCode(), deliberation.getNiveau().getCode(),
        deliberation.getStatut(), deliberation.getJury().stream()
            .filter(MembreJury::estPresident).map(MembreJury::getUtilisateurId).findFirst()
            .orElse(null));
  }

  @Override
  public DeliberationVue lire(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    Cible cible = cible(deliberation.getNiveau(), deliberationId);
    if (!d.acces().estAutorise(JURY_CONSTITUER, cible)) {
      d.acces().verifier(DOSSIER_CONSULTER, cible);
    }
    return vue(deliberation, true);
  }

  @Override
  public List<CompteDesignable> comptesDesignables(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    d.acces().verifier(JURY_CONSTITUER, cible(deliberation.getNiveau(), deliberationId));
    return d.comptes().actifs().stream()
        .map(c -> new CompteDesignable(c.id(), c.nomComplet(), c.email()))
        .toList();
  }

  /** Lecture d'une délibération : DOSSIER_CONSULTER, ou JURY_CONSTITUER (décision 0030). */
  private boolean peutLire(Cible cible) {
    return d.acces().estAutorise(DOSSIER_CONSULTER, cible)
        || d.acces().estAutorise(JURY_CONSTITUER, cible);
  }

  @Override
  public List<SituationVue> situations(Long deliberationId, EtatDecision etat) {
    Deliberation deliberation = charger(deliberationId);
    d.acces().verifier(DOSSIER_CONSULTER, cible(deliberation.getNiveau(), deliberationId));
    List<SituationAcademique> situations = d.situations().enVigueur(deliberationId).stream()
        .filter(s -> etat == null || s.getProposition().getEtatPropose() == etat)
        .toList();
    Map<Long, DecisionJury> decisions = d.decisions().findByPropositionIdIn(situations.stream()
            .map(s -> s.getProposition().getId()).toList()).stream()
        .collect(Collectors.toMap(x -> x.getProposition().getId(), x -> x));
    return situations.stream()
        .map(s -> SituationVue.de(s, decisions.get(s.getProposition().getId())))
        .toList();
  }

  private DeliberationVue vue(Deliberation deliberation, boolean avecRegles) {
    return DeliberationVue.de(deliberation, avecRegles, comptesDuJury(deliberation.getJury()
        .stream().map(MembreJury::getUtilisateurId).toList()),
        deliberation.getDateReouverture() == null ? null : d.reclamations()
            .findFirstByDeliberationIdAndDateReouvertureIsNotNullOrderByDateReouvertureDescIdDesc(
                deliberation.getId())
            .orElse(null));
  }

  private Map<Long, CompteJury> comptesDuJury(List<Long> utilisateurIds) {
    return utilisateurIds.isEmpty() ? Map.of() : d.comptes().comptes(utilisateurIds);
  }

  /** Composition lisible du jury, pour le journal. */
  private static List<Map<String, Object>> composition(Deliberation deliberation,
      Map<Long, CompteJury> comptes) {
    return deliberation.getJury().stream()
        .map(m -> Map.<String, Object>of("utilisateurId", m.getUtilisateurId(),
            "nom", comptes.containsKey(m.getUtilisateurId())
                ? comptes.get(m.getUtilisateurId()).nomComplet() : "",
            "qualite", m.getQualite()))
        .toList();
  }

  private Deliberation charger(Long deliberationId) {
    return d.deliberations().trouver(deliberationId)
        .orElseThrow(() -> new RessourceIntrouvableException("Délibération", deliberationId));
  }

  private static Cible cible(Niveau niveau, Long deliberationId) {
    return Cible.deliberation(null, niveau.getCycle().getId(), niveau.getId(), deliberationId);
  }
}
