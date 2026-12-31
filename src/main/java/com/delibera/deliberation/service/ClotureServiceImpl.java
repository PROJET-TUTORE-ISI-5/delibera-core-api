package com.delibera.deliberation.service;

import com.delibera.audit.service.AuditService;
import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.service.SituationService;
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
import com.delibera.deliberation.repository.ReclamationRepository;
import com.delibera.deliberation.repository.RelevementNoteRepository;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.service.InscriptionService;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.VariableRegle;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ComptesJury;
import com.delibera.securite.service.ControleAccesService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ClotureService}. */
@Service
@Transactional(readOnly = true)
class ClotureServiceImpl implements ClotureService {

  static final String DOSSIERS_EN_ATTENTE = "DOSSIERS_EN_ATTENTE";

  private static final Comparator<InscriptionAnnuelle> ALPHABETIQUE = Comparator
      .comparing((InscriptionAnnuelle ia) -> ia.getEtudiant().getNom(),
          String.CASE_INSENSITIVE_ORDER)
      .thenComparing(ia -> ia.getEtudiant().getPrenom(), String.CASE_INSENSITIVE_ORDER)
      .thenComparing(ia -> ia.getEtudiant().getMatricule());

  /** Services appelés. */
  record Dependances(DeliberationRepository deliberations, SituationService situations,
      InscriptionService inscriptions, DecisionJuryRepository decisions,
      RelevementNoteRepository relevements, ControleAccesService acces, ComptesJury comptes,
      DesignationsJury designations, AuditService audit, ReclamationRepository reclamations,
      ControlesCloture controles) {}

  /** État de la délibération lu en une fois : inscrits, situations en vigueur, décisions. */
  private record Etat(List<InscriptionAnnuelle> inscrites, List<SituationAcademique> situations,
      Map<Long, DecisionJury> decisions) {

    EtatDecision retenu(SituationAcademique s) {
      DecisionJury decision = decisions.get(s.getProposition().getId());
      return decision != null ? decision.getEtat() : s.getProposition().getEtatPropose();
    }
  }

  private final Dependances d;
  private final Clock horloge;

  @Autowired
  ClotureServiceImpl(DeliberationRepository deliberations, SituationService situations,
      InscriptionService inscriptions, DecisionJuryRepository decisions,
      RelevementNoteRepository relevements, ControleAccesService acces, ComptesJury comptes,
      DesignationsJury designations, AuditService audit, ReclamationRepository reclamations,
      ControlesCloture controles) {
    this(new Dependances(deliberations, situations, inscriptions, decisions, relevements, acces,
        comptes, designations, audit, reclamations, controles), Clock.systemUTC());
  }

  ClotureServiceImpl(Dependances dependances, Clock horloge) {
    this.d = dependances;
    this.horloge = horloge;
  }

  @Override
  public SyntheseDeliberation synthese(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    d.acces().verifier(DossierServiceImpl.DOSSIER_CONSULTER, cible(deliberation));
    return synthese(deliberation, lire(deliberation), anneePrecedente(deliberation));
  }

  @Override
  public ControlesDeliberation controles(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    Cible cible = cible(deliberation);
    if (!d.acces().estAutorise("PV_GENERER", cible)) {
      d.acces().verifier(DossierServiceImpl.DOSSIER_CONSULTER, cible);
    }
    List<ControlesDeliberation.Controle> controles = new ArrayList<>();
    ControlesDeliberation.Etape etape = switch (deliberation.getStatut()) {
      case EN_PREPARATION, PRE_DELIBEREE -> {
        controlesOuverture(deliberation, controles);
        yield ControlesDeliberation.Etape.OUVERTURE_SEANCE;
      }
      case EN_SEANCE, ROUVERTE -> {
        controlesCloture(deliberation, controles);
        yield ControlesDeliberation.Etape.CLOTURE;
      }
      case CLOTUREE -> {
        if (deliberation.estPubliee()) {
          yield null;
        }
        boolean signe = d.controles().pvSigne(deliberation, donnees(deliberation));
        controles.add(bloquant(ControlesCloture.PV_NON_SIGNE, signe ? 0 : 1,
            "La dernière version du PV, générée après la clôture, doit être signée par le "
                + "président du jury avant la publication."));
        yield ControlesDeliberation.Etape.PUBLICATION;
      }
    };
    controles.sort(Comparator.comparing(ControlesDeliberation.Controle::gravite));
    boolean pret = controles.stream().noneMatch(c -> !c.satisfait()
        && c.gravite() == ControlesDeliberation.Gravite.BLOQUANT);
    return new ControlesDeliberation(deliberation.getId(), deliberation.getStatut(), etape, pret,
        controles);
  }

  private void controlesOuverture(Deliberation deliberation,
      List<ControlesDeliberation.Controle> controles) {
    controles.add(bloquant("PRE_DELIBERATION_ABSENTE",
        deliberation.getStatut() == StatutDeliberation.PRE_DELIBEREE ? 0 : 1,
        "La pré-délibération doit être lancée."));
    controles.add(bloquant("JURY_NON_CONSTITUE", deliberation.estJuryConstitue() ? 0 : 1,
        "Le jury doit être constitué, avec son président."));
    controles.add(bloquant(ControlesCloture.NOTES_SIGNALEES,
        (int) d.controles().notesSignalees(deliberation),
        "Notes de rattrapage signalées à confirmer ou à exclure : après l'ouverture de la "
            + "séance, elles ne se traitent plus."));
  }

  private void controlesCloture(Deliberation deliberation,
      List<ControlesDeliberation.Controle> controles) {
    Etat etat = lire(deliberation);
    SyntheseDeliberation synthese = synthese(deliberation, etat, null);
    controles.add(bloquant(DOSSIERS_EN_ATTENTE, synthese.enAttente().size(),
        "Dossiers à délibérer sans décision du jury."));
    controles.add(bloquant("INSCRITS_SANS_SITUATION", synthese.sansSituation().size(),
        "Inscrits sans situation : relancez la pré-délibération."));
    controles.add(bloquant(ControlesCloture.JURY_INACTIF,
        d.controles().juryInactif(deliberation).size(),
        "Membres du jury au compte désactivé ou détaché de l'école : remplacez-les."));
    long ecarts = etat.situations().stream()
        .filter(s -> s.getProposition().getEtatPropose() != EtatDecision.A_DELIBERER)
        .filter(s -> etat.retenu(s) != s.getProposition().getEtatPropose())
        .count();
    controles.add(avertissement("DECISIONS_ECARTEES", (int) ecarts,
        "Décisions du jury différentes de la proposition calculée : vérifiez-les."));
    controles.add(avertissement("RELEVEMENTS_NOMBREUX",
        d.controles().relevementsNombreux(deliberation),
        "Étudiants ayant plus de " + ControlesCloture.SEUIL_RELEVEMENTS
            + " relèvements de notes."));
  }

  private static ControlesDeliberation.Controle bloquant(String code, int nombre,
      String message) {
    return new ControlesDeliberation.Controle(code, ControlesDeliberation.Gravite.BLOQUANT,
        nombre == 0, nombre, message);
  }

  private static ControlesDeliberation.Controle avertissement(String code, int nombre,
      String message) {
    return new ControlesDeliberation.Controle(code,
        ControlesDeliberation.Gravite.AVERTISSEMENT, nombre == 0, nombre, message);
  }

  @Override
  @Transactional
  public RapportCloture valider(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    d.acces().verifier("DELIB_VALIDER", cible(deliberation));
    deliberation.exigerEnSeance();
    Etat etat = lire(deliberation);
    SyntheseDeliberation synthese = synthese(deliberation, etat, null);
    if (!synthese.validable()) {
      throw new RegleMetierException(DOSSIERS_EN_ATTENTE, "Validation impossible : "
          + synthese.enAttente().size() + " dossier(s) à délibérer sans décision du jury, "
          + synthese.sansSituation().size() + " inscrit(s) sans situation. "
          + "Consultez la synthèse.");
    }
    List<MembreJury> inactifs = d.controles().juryInactif(deliberation);
    if (!inactifs.isEmpty()) {
      throw new RegleMetierException(ControlesCloture.JURY_INACTIF, "Validation impossible : "
          + inactifs.size() + " membre(s) du jury au compte désactivé ou détaché de l'école. "
          + "Remplacez-les dans le jury.");
    }
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    deliberation.cloturer(maintenant);
    int[] acquis = enregistrerAcquis(deliberation, etat);
    Map<String, Object> apres = new LinkedHashMap<>();
    apres.put("statut", deliberation.getStatut());
    apres.put("resultats", synthese.parResultat());
    apres.put("acquis", acquis[0]);
    apres.put("acquisRetires", acquis[2]);
    d.audit().journaliser("DELIBERATION_CLOTUREE", "Deliberation", deliberation.getId(),
        deliberation.getId(), "Clôture : " + synthese.situations() + " situation(s), "
            + acquis[0] + " acquis enregistré(s), " + acquis[2] + " retiré(s)", null, null,
        apres);
    return new RapportCloture(deliberation.getId(), maintenant, synthese, acquis[0], acquis[1],
        acquis[2]);
  }

  @Override
  @Transactional
  public DonneesPV publier(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    d.acces().verifier("PV_GENERER", cible(deliberation));
    if (deliberation.getStatut() == StatutDeliberation.CLOTUREE && !deliberation.estPubliee()
        && !d.controles().pvSigne(deliberation, donnees(deliberation))) {
      throw new RegleMetierException(ControlesCloture.PV_NON_SIGNE, "Publication impossible : "
          + "la dernière version du PV, générée après la clôture, n'est pas signée par le "
          + "président du jury.");
    }
    deliberation.publier(d.designations().aujourdhui());
    d.audit().journaliser("RESULTATS_PUBLIES", "Deliberation", deliberation.getId(),
        deliberation.getId(), "Résultats publiés le " + deliberation.getDatePublication(),
        null, null, Map.of("datePublication", deliberation.getDatePublication()));
    d.designations().resultatsPublies(deliberation);
    return donnees(deliberation);
  }

  @Override
  public DonneesPV donneesPV(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    d.acces().verifier("PV_GENERER", cible(deliberation));
    if (!deliberation.aDesVersions()) {
      throw new RegleMetierException(Deliberation.TRANSITION_INTERDITE, "Le PV se prépare "
          + "après la pré-délibération.");
    }
    return donnees(deliberation);
  }

  @Override
  public List<ResultatsDeliberation> resultats(Long anneeId, Long niveauId) {
    List<Deliberation> figees = d.deliberations().filtrer(anneeId, niveauId, null).stream()
        .filter(Deliberation::aDesVersions).toList();
    Map<Long, String> presidents = new HashMap<>();
    List<Long> presidentIds = figees.stream().flatMap(x -> x.getJury().stream())
        .filter(MembreJury::estPresident).map(MembreJury::getUtilisateurId).distinct().toList();
    if (!presidentIds.isEmpty()) {
      d.comptes().comptes(presidentIds).forEach((id, c) -> presidents.put(id, c.nomComplet()));
    }
    List<ResultatsDeliberation> resultats = new ArrayList<>();
    for (Deliberation deliberation : figees) {
      List<SituationAcademique> situations = d.situations().enVigueur(deliberation.getId());
      Map<Long, DecisionJury> decisions = decisions(situations);
      Map<Long, Long> relevements = d.relevements().deLaDeliberation(deliberation.getId())
          .stream().collect(Collectors.groupingBy(r -> r.getInscriptionPedagogique()
              .getInscriptionAnnuelle().getId(), Collectors.counting()));
      String president = deliberation.getJury().stream().filter(MembreJury::estPresident)
          .findFirst().map(m -> presidents.get(m.getUtilisateurId())).orElse(null);
      resultats.add(new ResultatsDeliberation(deliberation.getId(),
          deliberation.getNiveau().getCycle().getId(), deliberation.getNiveau().getId(),
          deliberation.getAnnee().getCode(), deliberation.getNiveau().getCode(),
          deliberation.getNiveau().getLibelle(), deliberation.getStatut(), president,
          deliberation.getDateCloture(), seuils(deliberation),
          situations.stream().map(s -> {
            InscriptionAnnuelle ia = s.getInscriptionAnnuelle();
            PropositionDecision p = s.getProposition();
            DecisionJury decision = decisions.get(p.getId());
            return new ResultatsDeliberation.Resultat(ia.getEtudiant().getMatricule(),
                ia.getEtudiant().getNom(), ia.getEtudiant().getPrenom(),
                ia.getFiliere() == null ? null : ia.getFiliere().getId(),
                ia.getFiliere() == null ? null : ia.getFiliere().getCode(),
                p.getEtatPropose(), decision == null ? p.getEtatPropose() : decision.getEtat(),
                decision != null, decision == null ? null : decision.getMotif(),
                s.getCreditsAnnuels(), s.getCreditsAnnuelsSessionNormale(),
                relevements.getOrDefault(ia.getId(), 0L).intValue(),
                s.getResultatsUE().stream().map(r -> new ResultatsDeliberation.Ue(
                    r.getMaquetteUE().getId(), r.getMaquetteUE().getUe().getCodeUE(),
                    r.getMaquetteUE().getUe().getLibelle(),
                    r.getMaquetteUE().getNiveau().getCode(), r.getCredits(), r.isValide(),
                    r.getValideSessionNormale(), r.getPresenteeRattrapage())).toList());
          }).toList()));
    }
    return resultats;
  }

  /** Seuils des conditions sur les crédits annuels des règles figées, sans doublon (0031). */
  private static List<ResultatsDeliberation.Seuil> seuils(Deliberation deliberation) {
    return deliberation.getRegles().stream().flatMap(r -> r.getConditions().stream())
        .filter(c -> c.getVariable() == VariableRegle.CREDITS_ANNUELS)
        .map(c -> new ResultatsDeliberation.Seuil(c.getValeur(), c.getSeuilLimite()))
        .distinct().toList();
  }

  // --- Lecture ---

  private Etat lire(Deliberation deliberation) {
    List<InscriptionAnnuelle> inscrites = d.inscriptions().inscriptions(
        deliberation.getAnnee().getId(), deliberation.getNiveau().getId());
    List<SituationAcademique> situations = d.situations().enVigueur(deliberation.getId());
    return new Etat(inscrites, situations, decisions(situations));
  }

  private Map<Long, DecisionJury> decisions(List<SituationAcademique> situations) {
    return situations.isEmpty() ? Map.of()
        : d.decisions().findByPropositionIdIn(situations.stream()
            .map(s -> s.getProposition().getId()).toList()).stream()
            .collect(Collectors.toMap(x -> x.getProposition().getId(), Function.identity()));
  }

  /**
   * Délibération clôturée la plus récente du même niveau, d'une année antérieure (décision 0047)
   * : sa répartition par résultat retenu.
   */
  private SyntheseDeliberation.AnneePrecedente anneePrecedente(Deliberation deliberation) {
    Long niveauId = deliberation.getNiveau().getId();
    return d.deliberations().clotureesAvant(deliberation.getAnnee().getDateDebut()).stream()
        .filter(x -> x.getNiveau().getId().equals(niveauId))
        .max(Comparator.comparing((Deliberation x) -> x.getAnnee().getDateDebut())
            .thenComparing(Deliberation::getId))
        .map(x -> {
          List<SituationAcademique> situations = d.situations().enVigueur(x.getId());
          Etat etat = new Etat(List.of(), situations, decisions(situations));
          Map<EtatDecision, Integer> parResultat = new EnumMap<>(EtatDecision.class);
          situations.forEach(s -> parResultat.merge(etat.retenu(s), 1, Integer::sum));
          return new SyntheseDeliberation.AnneePrecedente(x.getId(), x.getAnnee().getCode(),
              situations.size(), parResultat);
        })
        .orElse(null);
  }

  private SyntheseDeliberation synthese(Deliberation deliberation, Etat etat,
      SyntheseDeliberation.AnneePrecedente anneePrecedente) {
    Map<EtatDecision, Integer> parResultat = new EnumMap<>(EtatDecision.class);
    List<SyntheseDeliberation.Etudiant> enAttente = new ArrayList<>();
    Set<Long> avecSituation = new HashSet<>();
    for (SituationAcademique s : etat.situations()) {
      avecSituation.add(s.getInscriptionAnnuelle().getId());
      EtatDecision retenu = etat.retenu(s);
      parResultat.merge(retenu, 1, Integer::sum);
      if (retenu == EtatDecision.A_DELIBERER) {
        enAttente.add(etudiant(s.getInscriptionAnnuelle(), s.getId()));
      }
    }
    List<SyntheseDeliberation.Etudiant> sansSituation = etat.inscrites().stream()
        .filter(ia -> !avecSituation.contains(ia.getId())).sorted(ALPHABETIQUE)
        .map(ia -> etudiant(ia, null)).toList();
    enAttente.sort(Comparator.comparing(SyntheseDeliberation.Etudiant::nom,
        String.CASE_INSENSITIVE_ORDER).thenComparing(SyntheseDeliberation.Etudiant::prenom,
        String.CASE_INSENSITIVE_ORDER));
    int relevements = d.relevements().deLaDeliberation(deliberation.getId()).size();
    boolean validable = !etat.situations().isEmpty() && enAttente.isEmpty()
        && sansSituation.isEmpty();
    return new SyntheseDeliberation(deliberation.getId(), deliberation.getStatut(),
        etat.inscrites().size(), etat.situations().size(), parResultat,
        etat.decisions().size(), relevements, enAttente, sansSituation, validable,
        anneePrecedente);
  }

  /**
   * Aligne les acquis accordés par cette délibération sur les EC validés des situations en
   * vigueur (décision 0023) : ajoute les nouveaux, retire ceux qu'une nouvelle clôture après
   * réouverture ne confirme plus. Un EC déjà acquis autrement (année antérieure, équivalence)
   * n'est pas enregistré une seconde fois (un acquis par étudiant et par EC).
   *
   * @return acquis enregistrés, EC déjà acquis autrement, acquis retirés
   */
  private int[] enregistrerAcquis(Deliberation deliberation, Etat etat) {
    Map<String, AcquisEC> accordes = new HashMap<>();
    d.inscriptions().acquisDeLaDeliberation(deliberation.getId()).forEach(a -> accordes.put(
        cle(a.getEtudiant().getId(), a.getEc().getId()), a));
    Map<String, ResultatEC> valides = new LinkedHashMap<>();
    Map<String, Etudiant> etudiants = new HashMap<>();
    for (SituationAcademique s : etat.situations()) {
      Etudiant etudiant = s.getInscriptionAnnuelle().getEtudiant();
      for (ResultatEC r : s.getResultatsEC()) {
        if (r.isValide() && r.getCreditsAcquis() > 0) {
          String cle = cle(etudiant.getId(), r.getEc().getId());
          valides.put(cle, r);
          etudiants.put(cle, etudiant);
        }
      }
    }
    List<AcquisEC> retires = accordes.entrySet().stream()
        .filter(x -> !valides.containsKey(x.getKey())).map(Map.Entry::getValue).toList();
    d.inscriptions().retirerAcquis(retires);

    Set<String> existants = new HashSet<>();
    d.inscriptions().acquis(etat.situations().stream()
            .map(s -> s.getInscriptionAnnuelle().getEtudiant().getId()).toList())
        .forEach(a -> existants.add(cle(a.getEtudiant().getId(), a.getEc().getId())));
    LocalDate date = d.designations().aujourdhui();
    List<AcquisEC> nouveaux = new ArrayList<>();
    int autrement = 0;
    for (Map.Entry<String, ResultatEC> v : valides.entrySet()) {
      if (accordes.containsKey(v.getKey())) {
        continue;
      }
      if (existants.contains(v.getKey())) {
        autrement++;
        continue;
      }
      ResultatEC r = v.getValue();
      nouveaux.add(AcquisEC.deLaDeliberation(etudiants.get(v.getKey()), r.getEc(),
          deliberation.getAnnee(), r.getCreditsAcquis(), date, deliberation.getId()));
    }
    d.inscriptions().enregistrerAcquis(nouveaux);
    return new int[] {nouveaux.size(), autrement, retires.size()};
  }

  private static String cle(Long etudiantId, Long ecId) {
    return etudiantId + ":" + ecId;
  }

  // --- Données du PV ---

  private DonneesPV donnees(Deliberation deliberation) {
    Etat etat = lire(deliberation);
    Map<Long, String> noms = new HashMap<>();
    d.comptes().comptes(deliberation.getJury().stream().map(MembreJury::getUtilisateurId)
        .toList()).forEach((id, c) -> noms.put(id, c.nomComplet()));
    List<RelevementNote> relevements = d.relevements().deLaDeliberation(deliberation.getId());
    Set<Long> releves = new HashSet<>();
    relevements.forEach(r -> releves.add(
        r.getInscriptionPedagogique().getInscriptionAnnuelle().getId()));

    Map<EtatDecision, Integer> synthese = new EnumMap<>(EtatDecision.class);
    List<SituationAcademique> triees = etat.situations().stream()
        .sorted(Comparator.comparing(SituationAcademique::getInscriptionAnnuelle, ALPHABETIQUE))
        .toList();
    List<DonneesPV.Resultat> resultats = new ArrayList<>();
    List<DonneesPV.Decision> decisions = new ArrayList<>();
    for (SituationAcademique s : triees) {
      InscriptionAnnuelle ia = s.getInscriptionAnnuelle();
      Etudiant e = ia.getEtudiant();
      PropositionDecision p = s.getProposition();
      DecisionJury decision = etat.decisions().get(p.getId());
      EtatDecision retenu = etat.retenu(s);
      synthese.merge(retenu, 1, Integer::sum);
      boolean modifie = (decision != null && decision.estDifferenteDe(p))
          || releves.contains(ia.getId());
      resultats.add(new DonneesPV.Resultat(e.getMatricule(), e.getNom(), e.getPrenom(),
          ia.getFiliere() == null ? null : ia.getFiliere().getCode(), s.getCreditsAnnuels(),
          s.getCreditsCumules(), s.getDetteTotale(), s.getMoyenne(), p.getEtatPropose(),
          retenu, modifie, s.getNumeroVersion()));
      if (decision != null) {
        decisions.add(new DonneesPV.Decision(e.getMatricule(), e.getNom(), e.getPrenom(),
            p.getEtatPropose(), decision.getEtat(), decision.getMotif(),
            decision.getUesExigees().stream().map(m -> m.getUe().getCodeUE()).toList(),
            noms.get(decision.getMembre().getUtilisateurId()), decision.getDateDecision()));
      }
    }
    List<DonneesPV.Membre> jury = deliberation.getJury().stream()
        .sorted(Comparator.comparing((MembreJury m) -> !m.estPresident())
            .thenComparing(MembreJury::getId))
        .map(m -> new DonneesPV.Membre(noms.get(m.getUtilisateurId()), m.getQualite()))
        .toList();
    return new DonneesPV(deliberation.getId(), deliberation.getAnnee().getCode(),
        deliberation.getNiveau().getCode(), deliberation.getNiveau().getLibelle(),
        deliberation.getNiveau().getCycle().getLibelle(), deliberation.getDateSeance(),
        deliberation.getDateCloture(), deliberation.getDatePublication(),
        deliberation.getParametres() == null ? 0 : deliberation.getParametres().getVersion(),
        deliberation.getRegles().stream().map(ClotureServiceImpl::regle).toList(), jury,
        synthese, resultats, decisions,
        relevements.stream().map(r -> relevement(r, noms)).toList(), reouvertures(deliberation));
  }

  private List<DonneesPV.Reouverture> reouvertures(Deliberation deliberation) {
    List<Reclamation> rouvertes = d.reclamations().deLaDeliberation(deliberation.getId())
        .stream().filter(r -> r.getDateReouverture() != null)
        .sorted(Comparator.comparing(Reclamation::getDateReouverture)).toList();
    Map<Long, String> noms = new HashMap<>();
    if (!rouvertes.isEmpty()) {
      d.comptes().comptes(rouvertes.stream().map(Reclamation::getAutoriseePar).distinct()
          .toList()).forEach((id, c) -> noms.put(id, c.nomComplet()));
    }
    return rouvertes.stream().map(r -> new DonneesPV.Reouverture(r.getDateReouverture(),
        noms.get(r.getAutoriseePar()), r.getNumero(),
        r.getInscriptionAnnuelle().getEtudiant().getMatricule(), r.getMotifReouverture()))
        .toList();
  }

  private static DonneesPV.Regle regle(ReglePassage r) {
    return new DonneesPV.Regle(r.getCode(), r.getVersion(), r.getLibelle(),
        r.getFiliere() == null ? null : r.getFiliere().getCode(),
        r.getSpecialite() == null ? null : r.getSpecialite().getCode(),
        r.getConditions().stream().map(ClotureServiceImpl::condition).toList());
  }

  /** Condition lisible : « CREDITS_ANNUELS >= 60 (seuil limite 54) ». */
  private static String condition(ConditionRegle c) {
    StringBuilder texte = new StringBuilder(c.getVariable().name());
    if (c.getUe() != null) {
      texte.append(' ').append(c.getUe().getCodeUE());
    }
    if (c.getNiveau() != null) {
      texte.append(' ').append(c.getNiveau().getCode());
    }
    texte.append(' ').append(c.getOperateur().getSymbole()).append(' ')
        .append(c.getValeur().stripTrailingZeros().toPlainString());
    if (c.getSeuilLimite() != null) {
      texte.append(" (seuil limite ")
          .append(c.getSeuilLimite().stripTrailingZeros().toPlainString()).append(')');
    }
    return texte.toString();
  }

  private static DonneesPV.Relevement relevement(RelevementNote r, Map<Long, String> noms) {
    Etudiant e = r.getInscriptionPedagogique().getInscriptionAnnuelle().getEtudiant();
    return new DonneesPV.Relevement(e.getMatricule(), e.getNom(), e.getPrenom(),
        r.getInscriptionPedagogique().getEnseignement().getEc().getCodeEC(),
        r.getAncienneValeur(), r.getNouvelleValeur(), r.getMotif(),
        noms.get(r.getMembre().getUtilisateurId()), r.getDateRelevement());
  }

  // --- Outils ---

  private static SyntheseDeliberation.Etudiant etudiant(InscriptionAnnuelle ia,
      Long situationId) {
    Etudiant e = ia.getEtudiant();
    return new SyntheseDeliberation.Etudiant(ia.getId(), situationId, e.getMatricule(),
        e.getNom(), e.getPrenom());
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
