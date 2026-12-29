package com.delibera.deliberation.service;

import com.delibera.audit.service.AuditService;
import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.calcul.domaine.ResultatUE;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.service.SituationCalculee;
import com.delibera.calcul.service.SituationService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.deliberation.domaine.DecisionJury;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.MembreJury;
import com.delibera.deliberation.domaine.Reclamation;
import com.delibera.deliberation.domaine.RelevementNote;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.repository.DecisionJuryRepository;
import com.delibera.deliberation.repository.DeliberationRepository;
import com.delibera.deliberation.repository.RelevementNoteRepository;
import com.delibera.deliberation.service.DossierVue.DecisionVue;
import com.delibera.deliberation.service.DossierVue.DetteVue;
import com.delibera.deliberation.service.DossierVue.ECVue;
import com.delibera.deliberation.service.DossierVue.OptionVue;
import com.delibera.deliberation.service.DossierVue.RelevementVue;
import com.delibera.deliberation.service.DossierVue.UEPrioritaireVue;
import com.delibera.deliberation.service.DossierVue.UEVue;
import com.delibera.deliberation.service.DossierVue.VersionVue;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.Semestre;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ComptesJury;
import com.delibera.securite.service.ControleAccesService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link DossierService}. */
@Service
@Transactional(readOnly = true)
class DossierServiceImpl implements DossierService {

  static final String DOSSIER_CONSULTER = "DOSSIER_CONSULTER";
  static final String DOSSIER_STATUER = "DOSSIER_STATUER";
  static final String MODIFICATION_CONCURRENTE = "MODIFICATION_CONCURRENTE";

  /** Services appelés. */
  record Dependances(DeliberationRepository deliberations, SituationService situations,
      DecisionJuryRepository decisions, RelevementNoteRepository relevements,
      CalculSituations calcul, ControleAccesService acces, ComptesJury comptes,
      AuditService audit, EntityManager em) {}

  private final Dependances d;
  private final Clock horloge;

  @Autowired
  DossierServiceImpl(DeliberationRepository deliberations, SituationService situations,
      DecisionJuryRepository decisions, RelevementNoteRepository relevements,
      CalculSituations calcul, ControleAccesService acces, ComptesJury comptes,
      AuditService audit, EntityManager em) {
    this(new Dependances(deliberations, situations, decisions, relevements, calcul, acces,
        comptes, audit, em), Clock.systemUTC());
  }

  DossierServiceImpl(Dependances dependances, Clock horloge) {
    this.d = dependances;
    this.horloge = horloge;
  }

  @Override
  public DossierVue dossier(Long situationId) {
    SituationAcademique s = d.situations().parId(situationId)
        .orElseThrow(() -> new RessourceIntrouvableException("Situation", situationId));
    Deliberation deliberation = charger(s.getDeliberationId());
    d.acces().verifier(DOSSIER_CONSULTER, cible(deliberation));
    return vue(deliberation, s);
  }

  @Override
  public DonneesReleve donneesReleve(Long situationId, Integer version) {
    SituationAcademique lue = d.situations().parId(situationId)
        .orElseThrow(() -> new RessourceIntrouvableException("Situation", situationId));
    Deliberation deliberation = charger(lue.getDeliberationId());
    d.acces().verifier(DOSSIER_CONSULTER, cible(deliberation));
    return donneesReleve(lue, deliberation, version);
  }

  @Override
  public DonneesReleve donneesRelevePourEtudiant(Long situationId) {
    SituationAcademique lue = d.situations().parId(situationId)
        .orElseThrow(() -> new RessourceIntrouvableException("Situation", situationId));
    return donneesReleve(lue, charger(lue.getDeliberationId()), null);
  }

  private DonneesReleve donneesReleve(SituationAcademique lue, Deliberation deliberation,
      Integer version) {
    Long situationId = lue.getId();
    InscriptionAnnuelle ia = lue.getInscriptionAnnuelle();
    SituationAcademique s = d.situations().versions(deliberation.getId(), ia.getId()).stream()
        .filter(v -> version == null ? v.isEnVigueur() : v.getNumeroVersion() == version)
        .findFirst().orElseThrow(() -> new RessourceIntrouvableException("Version "
            + (version == null ? "en vigueur" : version) + " de la situation", situationId));
    PropositionDecision p = s.getProposition();
    Optional<DecisionJury> decision = d.decisions().findByPropositionId(p.getId());

    Map<Semestre, List<DonneesReleve.UE>> parSemestre = new TreeMap<>(
        Comparator.comparingInt(Semestre::getRang).thenComparing(Semestre::getId));
    for (ResultatUE r : s.getResultatsUE()) {
      parSemestre.computeIfAbsent(r.getMaquetteUE().getSemestre(), x -> new ArrayList<>())
          .add(new DonneesReleve.UE(r.getMaquetteUE().getUe().getCodeUE(),
              r.getMaquetteUE().getUe().getLibelle(), r.getCredits(), r.getCreditsAcquis(),
              r.getMoyenne(), resultat(r)));
    }
    List<Reclamation> reclamations = d.em().createQuery("""
        select r from Reclamation r
        where r.deliberation.id = :deliberation and r.inscriptionAnnuelle.id = :inscription
          and r.dateReouverture is not null and r.dateReouverture <= :calcul
        order by r.dateReouverture desc, r.id desc""", Reclamation.class)
        .setParameter("deliberation", deliberation.getId())
        .setParameter("inscription", ia.getId())
        .setParameter("calcul", s.getDateCalcul())
        .setMaxResults(1).getResultList();

    return new DonneesReleve(deliberation.getId(), deliberation.getStatut(),
        deliberation.getAnnee().getCode(), deliberation.getNiveau().getCode(),
        deliberation.getNiveau().getLibelle(), deliberation.getNiveau().getCycle().getLibelle(),
        ia.getEtudiant().getMatricule(), ia.getEtudiant().getNom(), ia.getEtudiant().getPrenom(),
        ia.getFiliere() == null ? null : ia.getFiliere().getLibelle(),
        ia.getSpecialite() == null ? null : ia.getSpecialite().getLibelle(),
        s.getNumeroVersion(), s.isEnVigueur(), s.getDateCalcul(), s.getCreditsAnnuels(),
        s.getCreditsCumules(), s.getCreditsReputes(), s.getDetteTotale(), s.getMoyenne(),
        p.getEtatPropose(), decision.map(DecisionJury::getEtat).orElse(p.getEtatPropose()),
        decision.map(x -> new DonneesReleve.Decision(x.getEtat(), x.getDateDecision(),
            x.getUesExigees().stream().map(m -> m.getUe().getCodeUE()).toList()))
            .orElse(null),
        parSemestre.entrySet().stream().map(e -> new DonneesReleve.Semestre(
            e.getKey().getLibelle(), e.getKey().getRang(), e.getValue())).toList(),
        s.getDettes().stream().map(x -> new DonneesReleve.Dette(x.getEc().getCodeEC(),
            x.getEc().getLibelle(), x.getCredits(), x.getNiveauOrigine().getCode(),
            x.getAnneeOrigine().getCode())).toList(),
        reclamations.stream().findFirst().map(r -> new DonneesReleve.Reclamation(
            r.getNumero(), r.getObjet(), r.getIssue())).orElse(null));
  }

  private static DonneesReleve.ResultatUE resultat(ResultatUE r) {
    if (r.isValide()) {
      return DonneesReleve.ResultatUE.VALIDEE;
    }
    if (!r.isComplete()) {
      return DonneesReleve.ResultatUE.INCOMPLETE;
    }
    return r.getCreditsAcquis() > 0 ? DonneesReleve.ResultatUE.PARTIELLE
        : DonneesReleve.ResultatUE.NON_VALIDEE;
  }

  @Override
  @Transactional
  public DossierVue statuer(Long propositionId, EtatDecision etat, String motif,
      List<Long> maquetteUeIds, int verrou) {
    SituationAcademique s = d.situations().deLaProposition(propositionId)
        .orElseThrow(() -> new RessourceIntrouvableException("Proposition", propositionId));
    Deliberation deliberation = charger(s.getDeliberationId());
    MembreJury membre = membreQuiStatue(deliberation);
    exigerAJour(s, verrou);
    PropositionDecision p = s.getProposition();
    Map<Long, MaquetteUE> nonValidees = s.getResultatsUE().stream()
        .filter(r -> !r.isValide()).map(ResultatUE::getMaquetteUE)
        .collect(Collectors.toMap(MaquetteUE::getId, m -> m, (a, b) -> a, LinkedHashMap::new));
    List<MaquetteUE> exigees = new ArrayList<>();
    for (Long id : maquetteUeIds == null ? List.<Long>of() : maquetteUeIds) {
      MaquetteUE m = nonValidees.get(id);
      if (m == null) {
        throw new RegleMetierException(DecisionJury.UE_EXIGEES_INCOHERENTES, "L'UE " + id
            + " n'est pas une UE non validée de l'étudiant.");
      }
      exigees.add(m);
    }
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    Optional<DecisionJury> existante = d.decisions().findByPropositionId(propositionId);
    Map<String, Object> avant = new LinkedHashMap<>();
    avant.put("etatPropose", p.getEtatPropose());
    existante.ifPresent(x -> avant.put("decision", x.getEtat()));
    DecisionJury decision;
    if (existante.isPresent()) {
      decision = existante.get();
      decision.modifier(membre, etat, motif, exigees, nonValidees.values(), maintenant);
    } else {
      decision = d.decisions().save(new DecisionJury(p, membre, etat, motif, exigees,
          nonValidees.values(), maintenant));
    }
    d.em().lock(s, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
    journaliserDecision(deliberation, s, decision, avant);
    return vue(deliberation, s);
  }

  @Override
  @Transactional
  public int confirmerEnLot(Long deliberationId, List<Long> propositionIds, String motif) {
    Deliberation deliberation = charger(deliberationId);
    MembreJury membre = membreQuiStatue(deliberation);
    if (motif == null || motif.isBlank()) {
      throw new RegleMetierException(DecisionJury.MOTIF_OBLIGATOIRE, "Le motif commun est "
          + "obligatoire.");
    }
    if (propositionIds == null || propositionIds.isEmpty()) {
      throw new RegleMetierException(DecisionJury.DECISION_INVALIDE, "Aucune proposition à "
          + "confirmer.");
    }
    Map<Long, SituationAcademique> parProposition = d.situations().enVigueur(deliberationId)
        .stream().collect(Collectors.toMap(s -> s.getProposition().getId(), s -> s));
    List<Long> refusees = new ArrayList<>();
    for (Long id : propositionIds.stream().distinct().toList()) {
      SituationAcademique s = parProposition.get(id);
      if (s == null || s.getProposition().getEtatPropose() == EtatDecision.A_DELIBERER) {
        refusees.add(id);
      }
    }
    Map<Long, DecisionJury> deja = d.decisions().findByPropositionIdIn(propositionIds).stream()
        .collect(Collectors.toMap(x -> x.getProposition().getId(), x -> x));
    refusees.addAll(deja.keySet());
    if (!refusees.isEmpty()) {
      throw new RegleMetierException(DecisionJury.DECISION_INVALIDE, "Propositions refusées "
          + "(à délibérer, déjà décidées, ou hors des situations en vigueur) : "
          + refusees.stream().distinct().map(String::valueOf).collect(Collectors.joining(", "))
          + ".");
    }
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    int nombre = 0;
    for (Long id : propositionIds.stream().distinct().toList()) {
      SituationAcademique s = parProposition.get(id);
      PropositionDecision p = s.getProposition();
      DecisionJury decision = d.decisions().save(new DecisionJury(p, membre,
          p.getEtatPropose(), motif, List.of(), List.of(), maintenant));
      d.em().lock(s, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
      journaliserDecision(deliberation, s, decision, Map.of("etatPropose", p.getEtatPropose()));
      nombre++;
    }
    return nombre;
  }

  @Override
  @Transactional
  public DossierVue relever(Long resultatEcId, BigDecimal nouvelleNote, String motif,
      int verrou) {
    SituationAcademique s = d.situations().duResultatEC(resultatEcId)
        .orElseThrow(() -> new RessourceIntrouvableException("Résultat d'EC", resultatEcId));
    Deliberation deliberation = charger(s.getDeliberationId());
    MembreJury membre = membreQuiStatue(deliberation);
    exigerAJour(s, verrou);
    ResultatEC resultat = s.getResultatsEC().stream()
        .filter(r -> r.getId().equals(resultatEcId)).findFirst().orElseThrow();
    RelevementNote relevement = d.relevements().save(new RelevementNote(deliberation, resultat,
        membre, nouvelleNote, motif, LocalDateTime.now(horloge)));

    InscriptionAnnuelle ia = s.getInscriptionAnnuelle();
    SituationAcademique nouvelle = recalculer(deliberation, s);

    Map<String, Object> apres = new LinkedHashMap<>();
    apres.put("note", relevement.getNouvelleValeur());
    apres.put("version", nouvelle.getNumeroVersion());
    apres.put("etatPropose", nouvelle.getProposition().getEtatPropose());
    Map<String, Object> avant = new LinkedHashMap<>();
    avant.put("note", relevement.getAncienneValeur());
    avant.put("version", s.getNumeroVersion());
    avant.put("etatPropose", s.getProposition().getEtatPropose());
    d.audit().journaliser("RELEVEMENT_NOTE", "ResultatEC", resultatEcId, deliberation.getId(),
        etudiant(ia) + ", " + resultat.getEc().getCodeEC() + " : "
            + texte(relevement.getAncienneValeur()) + " → "
            + relevement.getNouvelleValeur().toPlainString(),
        relevement.getMotif(), avant, apres);
    return vue(deliberation, nouvelle);
  }

  @Override
  @Transactional
  public DossierVue recalculer(Long situationId, String motif, int verrou) {
    SituationAcademique s = d.situations().parId(situationId)
        .orElseThrow(() -> new RessourceIntrouvableException("Situation", situationId));
    Deliberation deliberation = charger(s.getDeliberationId());
    Cible cible = cible(deliberation);
    boolean jury = deliberation.membre(utilisateurConnecte()).isPresent()
        && d.acces().estAutorise(DOSSIER_STATUER, cible);
    if (!jury) {
      d.acces().verifier("PREDELIB_LANCER", cible);
    }
    if (deliberation.getStatut() != StatutDeliberation.ROUVERTE) {
      throw new RegleMetierException(Deliberation.TRANSITION_INTERDITE, "Un dossier se "
          + "recalcule seulement pendant une réouverture (décision 0023).");
    }
    if (motif == null || motif.isBlank()) {
      throw new RegleMetierException(DecisionJury.MOTIF_OBLIGATOIRE, "Le motif du recalcul "
          + "est obligatoire.");
    }
    exigerAJour(s, verrou);
    SituationAcademique nouvelle = recalculer(deliberation, s);
    d.audit().journaliser("RECALCUL_SITUATION", "SituationAcademique", nouvelle.getId(),
        deliberation.getId(), etudiant(s.getInscriptionAnnuelle()) + " : version "
            + s.getNumeroVersion() + " → " + nouvelle.getNumeroVersion() + ", "
            + s.getProposition().getEtatPropose() + " → "
            + nouvelle.getProposition().getEtatPropose(),
        motif.strip(), Map.of("version", s.getNumeroVersion(), "creditsAnnuels",
            s.getCreditsAnnuels()), Map.of("version", nouvelle.getNumeroVersion(),
            "creditsAnnuels", nouvelle.getCreditsAnnuels()));
    return vue(deliberation, nouvelle);
  }

  /**
   * Nouvelle version de la situation : notes actuelles, toutes les notes relevées de l'étudiant
   * (la plus récente par EC), règle figée de la proposition.
   */
  private SituationAcademique recalculer(Deliberation deliberation, SituationAcademique s) {
    InscriptionAnnuelle ia = s.getInscriptionAnnuelle();
    Map<Long, BigDecimal> relevees = new HashMap<>();
    d.relevements().deLEtudiant(deliberation.getId(), ia.getId())
        .forEach(r -> relevees.put(r.getInscriptionPedagogique().getId(), r.getNouvelleValeur()));
    SituationCalculee calculee = d.calcul().calculer(d.calcul().dossier(deliberation, ia, relevees),
        s.getProposition().getRegle(), deliberation.getParametres().getReglages());
    return d.situations().enregistrer(deliberation.getId(), calculee.situation(),
        calculee.proposition());
  }

  // --- Contrôles ---

  /** DOSSIER_STATUER (rôle ou jury), membre du jury, séance ouverte. */
  private MembreJury membreQuiStatue(Deliberation deliberation) {
    d.acces().verifier(DOSSIER_STATUER, cible(deliberation));
    MembreJury membre = deliberation.membre(utilisateurConnecte())
        .orElseThrow(() -> new AccesRefuseException("Seul un membre du jury de cette "
            + "délibération statue ou relève une note."));
    deliberation.exigerEnSeance();
    return membre;
  }

  private static void exigerAJour(SituationAcademique s, int verrou) {
    if (!s.isEnVigueur() || s.getVerrou() != verrou) {
      throw new ConflitException(MODIFICATION_CONCURRENTE, "Le dossier a changé depuis votre "
          + "lecture : rechargez-le.");
    }
  }

  private static Long utilisateurConnecte() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    try {
      return Long.valueOf(auth.getName());
    } catch (RuntimeException sansCompte) {
      throw new AccesRefuseException("Aucun utilisateur connecté.");
    }
  }

  // --- Journal et vues ---

  private void journaliserDecision(Deliberation deliberation, SituationAcademique s,
      DecisionJury decision, Map<String, Object> avant) {
    Map<String, Object> apres = new LinkedHashMap<>();
    apres.put("etat", decision.getEtat());
    apres.put("version", s.getNumeroVersion());
    if (!decision.getUesExigees().isEmpty()) {
      apres.put("uesExigees", decision.getUesExigees().stream()
          .map(m -> m.getUe().getCodeUE()).toList());
    }
    d.audit().journaliser("DECISION_JURY", "DecisionJury", decision.getId(),
        deliberation.getId(), etudiant(s.getInscriptionAnnuelle()) + " : "
            + s.getProposition().getEtatPropose() + " → " + decision.getEtat(),
        decision.getMotif(), avant, apres);
  }

  private DossierVue vue(Deliberation deliberation, SituationAcademique s) {
    PropositionDecision p = s.getProposition();
    Optional<DecisionJury> decision = d.decisions().findByPropositionId(p.getId());
    InscriptionAnnuelle ia = s.getInscriptionAnnuelle();
    List<RelevementNote> relevements = d.relevements().deLEtudiant(deliberation.getId(),
        ia.getId());
    Map<Long, String> noms = noms(deliberation);
    return new DossierVue(deliberation.getId(), SituationVue.de(s, decision.orElse(null)),
        s.isEnVigueur(), s.getDateCalcul(),
        s.getResultatsUE().stream().map(DossierServiceImpl::ue).toList(),
        s.getDettes().stream().map(x -> new DetteVue(x.getEc().getCodeEC(), x.getCredits(),
            x.getNiveauOrigine().getCode(), x.getAnneeOrigine().getCode())).toList(),
        p.getOptions().stream().map(o -> new OptionVue(o.getResultatEC().getId(),
            o.getResultatEC().getEc().getCodeEC(), o.getNoteActuelle(), o.getNoteCible(),
            o.getPointsAjoutes(), o.getCreditsObtenus(), o.getRang())).toList(),
        p.getUesPrioritaires().stream().map(u -> new UEPrioritaireVue(
            u.getResultatUE().getMaquetteUE().getId(),
            u.getResultatUE().getMaquetteUE().getUe().getCodeUE(), u.getCreditsApportes(),
            u.getEcart(), u.getRang())).toList(),
        decision.map(x -> new DecisionVue(x.getId(), x.getEtat(), x.getMotif(),
            x.getMembre().getUtilisateurId(), noms.get(x.getMembre().getUtilisateurId()),
            x.getDateDecision(), x.getUesExigees().stream().map(m -> m.getUe().getCodeUE())
                .toList(), x.estDifferenteDe(p))).orElse(null),
        relevements.stream().map(r -> new RelevementVue(
            r.getInscriptionPedagogique().getEnseignement().getEc().getCodeEC(),
            r.getAncienneValeur(), r.getNouvelleValeur(), r.getMotif(),
            noms.get(r.getMembre().getUtilisateurId()), r.getDateRelevement())).toList(),
        d.situations().versions(deliberation.getId(), ia.getId()).stream()
            .map(v -> new VersionVue(v.getId(), v.getNumeroVersion(), v.isEnVigueur(),
                v.getDateCalcul(), v.getProposition().getEtatPropose(), v.getCreditsAnnuels()))
            .toList());
  }

  private static UEVue ue(ResultatUE r) {
    return new UEVue(r.getMaquetteUE().getId(), r.getMaquetteUE().getUe().getCodeUE(),
        r.getMaquetteUE().getUe().getLibelle(), r.getCredits(), r.getMoyenne(),
        r.isComplete(), r.isValide(), r.getCreditsAcquis(),
        r.getResultatsEC().stream().map(e -> new ECVue(e.getId(), e.getEc().getCodeEC(),
            e.getEc().getLibelle(), e.getCredits(), e.getNoteEC(), e.getNoteRelevee(),
            e.noteRetenue(), e.isValide(), e.isEliminatoire(), e.estIncomplet(),
            e.getCreditsAcquis())).toList());
  }

  private Map<Long, String> noms(Deliberation deliberation) {
    Map<Long, String> noms = new HashMap<>();
    d.comptes().comptes(deliberation.getJury().stream().map(MembreJury::getUtilisateurId)
        .toList()).forEach((id, c) -> noms.put(id, c.nomComplet()));
    return noms;
  }

  private static String etudiant(InscriptionAnnuelle ia) {
    return ia.getEtudiant().getMatricule() + " " + ia.getEtudiant().getNom() + " "
        + ia.getEtudiant().getPrenom();
  }

  private static String texte(BigDecimal note) {
    return note == null ? "aucune" : note.toPlainString();
  }

  private Deliberation charger(Long deliberationId) {
    return d.deliberations().trouver(deliberationId)
        .orElseThrow(() -> new RessourceIntrouvableException("Délibération", deliberationId));
  }

  private static Cible cible(Deliberation deliberation) {
    return Cible.deliberation(null, deliberation.getNiveau().getCycle().getId(),
        deliberation.getNiveau().getId(), deliberation.getId());
  }
}
