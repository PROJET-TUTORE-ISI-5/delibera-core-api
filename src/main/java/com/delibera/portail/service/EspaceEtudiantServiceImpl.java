package com.delibera.portail.service;

import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.service.SituationService;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.Reclamation;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.service.ReclamationService;
import com.delibera.deliberation.service.ReclamationVue;
import com.delibera.documents.service.DocumentService;
import com.delibera.documents.service.FichierDocument;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.portail.domaine.CompteEtudiant;
import com.delibera.portail.repository.CompteEtudiantRepository;
import com.delibera.portail.repository.DeliberationsPortailRepository;
import com.delibera.portail.repository.InscriptionsPortailRepository;
import com.delibera.portail.service.VuesPortail.AnneeEtudiant;
import com.delibera.portail.service.VuesPortail.DetteEtudiant;
import com.delibera.portail.service.VuesPortail.Publication;
import com.delibera.portail.service.VuesPortail.ReclamationEtudiant;
import com.delibera.portail.service.VuesPortail.Resultat;
import com.delibera.portail.service.VuesPortail.ResultatEc;
import com.delibera.securite.service.SessionsEtudiants;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Espace de l'étudiant connecté (décision 0048). Toute lecture part de l'étudiant du jeton : une
 * situation d'un autre étudiant, ou un résultat non publié, est introuvable (404).
 */
@Service
@Transactional(readOnly = true)
public class EspaceEtudiantServiceImpl implements EspaceEtudiantService {

  private final CompteEtudiantRepository comptes;
  private final InscriptionsPortailRepository inscriptions;
  private final DeliberationsPortailRepository deliberations;
  private final SituationService situations;
  private final ReclamationService reclamations;
  private final DocumentService documents;
  private final EcoleService ecoles;
  private final EntityManager em;
  private final Clock horloge;

  @Autowired
  public EspaceEtudiantServiceImpl(CompteEtudiantRepository comptes,
      InscriptionsPortailRepository inscriptions, DeliberationsPortailRepository deliberations,
      SituationService situations, ReclamationService reclamations, DocumentService documents,
      EcoleService ecoles, EntityManager em) {
    this(comptes, inscriptions, deliberations, situations, reclamations, documents, ecoles, em,
        Clock.systemUTC());
  }

  EspaceEtudiantServiceImpl(CompteEtudiantRepository comptes,
      InscriptionsPortailRepository inscriptions, DeliberationsPortailRepository deliberations,
      SituationService situations, ReclamationService reclamations, DocumentService documents,
      EcoleService ecoles, EntityManager em, Clock horloge) {
    this.comptes = comptes;
    this.inscriptions = inscriptions;
    this.deliberations = deliberations;
    this.situations = situations;
    this.reclamations = reclamations;
    this.documents = documents;
    this.ecoles = ecoles;
    this.em = em;
    this.horloge = horloge;
  }

  @Override
  public Moi moi() {
    Etudiant e = etudiantConnecte();
    InfosEcole ecole = ecole();
    return new Moi(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(),
        new Moi.Ecole(ecole.nom(), ecole.sigle(), ecoles.code(ecole.id()).orElse(null)));
  }

  @Override
  public List<AnneeEtudiant> parcours() {
    Etudiant e = etudiantConnecte();
    LocalDate aujourdhui = aujourdhui();
    return inscriptions.deLEtudiant(e.getId()).stream()
        .map(ia -> annee(ia, aujourdhui))
        .toList();
  }

  @Override
  public FichierDocument releve(Long situationId) {
    Publiee p = publieeDeLEtudiant(situationId);
    return documents.releveEtudiant(p.situation().getId());
  }

  @Override
  public List<DetteEtudiant> dettes() {
    Etudiant e = etudiantConnecte();
    return inscriptions.deLEtudiant(e.getId()).stream()
        .map(this::publiee)
        .flatMap(Optional::stream)
        .findFirst()
        .map(p -> p.situation().getDettes().stream()
            .map(d -> new DetteEtudiant(d.getEc().getCodeEC(), d.getEc().getLibelle(),
                d.getCredits(), d.getNiveauOrigine() == null ? null
                    : d.getNiveauOrigine().getCode(),
                d.getAnneeOrigine() == null ? null : d.getAnneeOrigine().getCode()))
            .sorted(Comparator.comparing(DetteEtudiant::ec))
            .toList())
        .orElse(List.of());
  }

  @Override
  public List<ReclamationEtudiant> reclamations() {
    return reclamations.deLEtudiant(etudiantConnecte().getId()).stream()
        .map(this::vue)
        .toList();
  }

  @Override
  @Transactional
  public ReclamationEtudiant deposer(Long situationId, Long resultatEcId, String objet,
      String motif) {
    Publiee p = publieeDeLEtudiant(situationId);
    if (p.deliberation().getStatut() != StatutDeliberation.CLOTUREE) {
      throw new RegleMetierException(Reclamation.RECLAMATION_INVALIDE, "Ces résultats sont en "
          + "cours de révision.");
    }
    return vue(reclamations.deposerParEtudiant(p.deliberation().getId(),
        p.situation().getInscriptionAnnuelle().getId(), resultatEcId, objet, motif));
  }

  /** Situation en vigueur d'une année dont les résultats sont publiés. */
  private record Publiee(Deliberation deliberation, SituationAcademique situation) {}

  private Optional<Publiee> publiee(InscriptionAnnuelle ia) {
    return deliberations.deLAnneeEtDuNiveau(ia.getAnneeAcademique().getId(),
            ia.getNiveau().getId())
        .filter(d -> publication(d) == Publication.PUBLIE)
        .flatMap(d -> situations.enVigueur(d.getId(), ia.getId())
            .map(s -> new Publiee(d, s)));
  }

  /** La situation, d'une année publiée, est celle de l'étudiant connecté ; sa version en vigueur. */
  private Publiee publieeDeLEtudiant(Long situationId) {
    Etudiant e = etudiantConnecte();
    SituationAcademique lue = situations.parId(situationId)
        .filter(s -> Objects.equals(s.getInscriptionAnnuelle().getEtudiant().getId(), e.getId()))
        .orElseThrow(() -> new RessourceIntrouvableException("Situation", situationId));
    return publiee(lue.getInscriptionAnnuelle())
        .orElseThrow(() -> new RessourceIntrouvableException("Situation", situationId));
  }

  private AnneeEtudiant annee(InscriptionAnnuelle ia, LocalDate aujourdhui) {
    Optional<Deliberation> deliberation = deliberations.deLAnneeEtDuNiveau(
        ia.getAnneeAcademique().getId(), ia.getNiveau().getId());
    Publication publication = deliberation.map(EspaceEtudiantServiceImpl::publication)
        .orElse(Publication.NON_PUBLIE);
    Resultat resultat = publiee(ia).map(p -> resultat(p, aujourdhui)).orElse(null);
    return new AnneeEtudiant(ia.getId(), ia.getAnneeAcademique().getCode(),
        ia.getNiveau().getCode(), ia.getNiveau().getLibelle(),
        ia.getFiliere() == null ? null : ia.getFiliere().getCode(),
        resultat == null && publication == Publication.PUBLIE ? Publication.NON_PUBLIE
            : publication, resultat);
  }

  private Resultat resultat(Publiee p, LocalDate aujourdhui) {
    Deliberation d = p.deliberation();
    SituationAcademique s = p.situation();
    LocalDate fin = d.getDatePublication()
        .plusDays(d.getParametres().getDelaiReclamationJours());
    List<ResultatEc> ecs = s.getResultatsEC().stream()
        .sorted(Comparator.comparing((ResultatEC r) -> r.getEc().getCodeEC()))
        .map(r -> new ResultatEc(r.getId(), r.getEc().getCodeEC(), r.getEc().getLibelle(),
            r.getCredits(), r.getCreditsAcquis(),
            r.getNoteRelevee() != null ? r.getNoteRelevee() : r.getNoteEC()))
        .toList();
    return new Resultat(d.getId(), s.getId(),
        deliberations.decisionSur(s.getProposition().getId())
            .orElse(s.getProposition().getEtatPropose()),
        s.getCreditsAnnuels(), s.getCreditsCumules(), s.getMoyenne(), d.getDatePublication(),
        fin, !aujourdhui.isAfter(fin), ecs);
  }

  static Publication publication(Deliberation d) {
    if (!d.estPubliee()) {
      return Publication.NON_PUBLIE;
    }
    return d.getStatut() == StatutDeliberation.CLOTUREE ? Publication.PUBLIE
        : Publication.EN_REVISION;
  }

  private ReclamationEtudiant vue(ReclamationVue r) {
    Optional<Deliberation> d = deliberations.findById(r.deliberationId());
    return new ReclamationEtudiant(r.id(), r.numero(),
        d.map(x -> x.getAnnee().getCode()).orElse(null),
        d.map(x -> x.getNiveau().getCode()).orElse(null), r.ec(), r.objet(), r.motif(),
        r.dateDepot(), r.statut(), r.issue(), r.dateCloture());
  }

  private InfosEcole ecole() {
    Long ecoleId = ContexteEcole.ecoleCourante().orElseThrow();
    return ecoles.infos(ecoleId)
        .orElseThrow(() -> new RessourceIntrouvableException("École", ecoleId));
  }

  private LocalDate aujourdhui() {
    return LocalDate.now(horloge.withZone(ZoneId.of(ecole().fuseauHoraire())));
  }

  /** Étudiant du jeton : sujet {@code etudiant:<compte>}, vérifié par le filtre de M1. */
  Etudiant etudiantConnecte() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    long compteId = Long.parseLong(auth.getName().substring(
        SessionsEtudiants.PREFIXE_SUJET.length()));
    CompteEtudiant compte = comptes.findById(compteId)
        .orElseThrow(() -> new RessourceIntrouvableException("Compte étudiant", compteId));
    return em.find(Etudiant.class, compte.getEtudiantId());
  }
}
