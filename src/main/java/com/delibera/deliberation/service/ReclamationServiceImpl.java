package com.delibera.deliberation.service;

import com.delibera.audit.service.AuditService;
import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.service.SituationService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.Reclamation;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.domaine.StatutReclamation;
import com.delibera.deliberation.repository.DeliberationRepository;
import com.delibera.deliberation.repository.ReclamationRepository;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ComptesJury;
import com.delibera.securite.service.ControleAccesService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ReclamationService}. */
@Service
@Transactional(readOnly = true)
class ReclamationServiceImpl implements ReclamationService {

  static final String RECLAMATION_TRAITER = "RECLAMATION_TRAITER";
  static final String REOUVERTURE_AUTORISER = "REOUVERTURE_AUTORISER";

  /** Services appelés. */
  record Dependances(ReclamationRepository reclamations, DeliberationRepository deliberations,
      SituationService situations, ControleAccesService acces, ComptesJury comptes,
      DesignationsJury designations, AuditService audit) {}

  private final Dependances d;
  private final Clock horloge;

  @Autowired
  ReclamationServiceImpl(ReclamationRepository reclamations,
      DeliberationRepository deliberations, SituationService situations,
      ControleAccesService acces, ComptesJury comptes, DesignationsJury designations,
      AuditService audit) {
    this(new Dependances(reclamations, deliberations, situations, acces, comptes, designations,
        audit), Clock.systemUTC());
  }

  ReclamationServiceImpl(Dependances dependances, Clock horloge) {
    this.d = dependances;
    this.horloge = horloge;
  }

  @Override
  public List<ReclamationVue> lister(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    Cible cible = cible(deliberation);
    if (!d.acces().estAutorise(RECLAMATION_TRAITER, cible)) {
      d.acces().verifier(REOUVERTURE_AUTORISER, cible);
    }
    List<Reclamation> liste = d.reclamations().deLaDeliberation(deliberationId);
    Map<Long, String> noms = noms(liste.stream().flatMap(r -> Stream.of(r.getEnregistreePar(),
        r.getDemandeePar(), r.getAutoriseePar())));
    return liste.stream().map(r -> ReclamationVue.de(r, noms)).toList();
  }

  @Override
  public List<ReclamationRecherchee> rechercher(Predicate<ReclamationVue> retenue, int max) {
    List<ReclamationRecherchee> trouvees = new ArrayList<>();
    for (Deliberation deliberation : d.deliberations().filtrer(null, null, null)) {
      if (trouvees.size() >= max) {
        break;
      }
      Cible cible = cible(deliberation);
      if (!d.acces().estAutorise(RECLAMATION_TRAITER, cible)
          && !d.acces().estAutorise(REOUVERTURE_AUTORISER, cible)) {
        continue;
      }
      List<Reclamation> liste = d.reclamations().deLaDeliberation(deliberation.getId());
      Map<Long, String> noms = noms(liste.stream().flatMap(r -> Stream.of(
          r.getEnregistreePar(), r.getDemandeePar(), r.getAutoriseePar())));
      liste.stream().map(r -> ReclamationVue.de(r, noms)).filter(retenue)
          .limit(max - trouvees.size())
          .map(r -> new ReclamationRecherchee(r, deliberation.getAnnee().getCode(),
              deliberation.getNiveau().getCode()))
          .forEach(trouvees::add);
    }
    return trouvees;
  }

  @Override
  @Transactional
  public ReclamationVue enregistrer(Long deliberationId, Long inscriptionAnnuelleId,
      Long resultatEcId, String objet, String motif) {
    Deliberation deliberation = charger(deliberationId);
    d.acces().verifier(RECLAMATION_TRAITER, cible(deliberation));
    Reclamation r = creer(deliberation, inscriptionAnnuelleId, resultatEcId, objet, motif,
        utilisateurConnecte());
    d.designations().reclamationEnregistree(r);
    return vue(r);
  }

  @Override
  @Transactional
  public ReclamationVue deposerParEtudiant(Long deliberationId, Long inscriptionAnnuelleId,
      Long resultatEcId, String objet, String motif) {
    Deliberation deliberation = charger(deliberationId);
    if (!deliberation.estPubliee()) {
      throw new RegleMetierException(Reclamation.RECLAMATION_INVALIDE, "Les réclamations se "
          + "déposent après la publication des résultats.");
    }
    int delai = deliberation.getParametres().getDelaiReclamationJours();
    if (d.designations().aujourdhui().isAfter(
        deliberation.getDatePublication().plusDays(delai))) {
      throw new RegleMetierException("RECLAMATION_HORS_DELAI", "Le délai de réclamation de "
          + delai + " jour(s) après la publication du " + deliberation.getDatePublication()
          + " est passé. Adressez-vous à votre école.");
    }
    Reclamation r = creer(deliberation, inscriptionAnnuelleId, resultatEcId, objet, motif,
        null);
    d.designations().reclamationEnregistree(r);
    d.designations().reclamationDeposeeParEtudiant(r,
        d.acces().titulaires(RECLAMATION_TRAITER, Cible.deliberation(deliberation.getEcoleId(),
            deliberation.getNiveau().getCycle().getId(), deliberation.getNiveau().getId(),
            deliberation.getId())));
    return vue(r);
  }

  @Override
  public List<ReclamationVue> deLEtudiant(Long etudiantId) {
    List<Reclamation> liste = d.reclamations().deLEtudiant(etudiantId);
    Map<Long, String> noms = noms(liste.stream().flatMap(r -> Stream.of(r.getEnregistreePar(),
        r.getDemandeePar(), r.getAutoriseePar())));
    return liste.stream().map(r -> ReclamationVue.de(r, noms)).toList();
  }

  private Reclamation creer(Deliberation deliberation, Long inscriptionAnnuelleId,
      Long resultatEcId, String objet, String motif, Long auteur) {
    Long deliberationId = deliberation.getId();
    SituationAcademique s = d.situations().enVigueur(deliberationId, inscriptionAnnuelleId)
        .orElseThrow(() -> new RegleMetierException(Reclamation.RECLAMATION_INVALIDE,
            "L'étudiant n'a pas de situation dans cette délibération."));
    ResultatEC resultat = null;
    if (resultatEcId != null) {
      resultat = s.getResultatsEC().stream().filter(r -> r.getId().equals(resultatEcId))
          .findFirst().orElseThrow(() -> new RegleMetierException(
              Reclamation.RECLAMATION_INVALIDE, "Le résultat d'EC " + resultatEcId
                  + " n'appartient pas à la situation en vigueur de l'étudiant."));
    }
    String prefixe = "REC-" + deliberation.getAnnee().getCode() + "-";
    String numero = prefixe + "%04d".formatted(
        d.reclamations().countByNumeroStartingWith(prefixe) + 1);
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    Reclamation r = d.reclamations().save(new Reclamation(numero, deliberation,
        s.getInscriptionAnnuelle(), resultat, objet, motif, d.designations().aujourdhui(),
        auteur, maintenant));
    Map<String, Object> apres = new LinkedHashMap<>();
    apres.put("numero", r.getNumero());
    apres.put("statut", r.getStatut());
    apres.put("objet", r.getObjet());
    if (r.isDeposeeParEtudiant()) {
      apres.put("deposeeParEtudiant", true);
    }
    if (resultat != null) {
      apres.put("ec", resultat.getEc().getCodeEC());
    }
    d.audit().journaliser("RECLAMATION_ENREGISTREE", "Reclamation", r.getId(),
        deliberation.getId(), r.getNumero() + " : " + etudiant(r) + " (" + r.getStatut() + ")",
        r.getMotif(), null, apres);
    return r;
  }

  @Override
  @Transactional
  public ReclamationVue demanderReouverture(Long reclamationId, String motif) {
    Reclamation r = trouver(reclamationId);
    Deliberation deliberation = r.getDeliberation();
    d.acces().verifier(RECLAMATION_TRAITER, cible(deliberation));
    if (deliberation.getStatut() != StatutDeliberation.CLOTUREE) {
      throw new RegleMetierException(Deliberation.TRANSITION_INTERDITE, "La réouverture se "
          + "demande sur une délibération clôturée.");
    }
    StatutReclamation avant = r.getStatut();
    r.demanderReouverture(motif, utilisateurConnecte(), LocalDateTime.now(horloge));
    d.audit().journaliser("REOUVERTURE_DEMANDEE", "Reclamation", r.getId(),
        deliberation.getId(), r.getNumero() + " : réouverture demandée", r.getMotifDemande(),
        Map.of("statut", avant), Map.of("statut", r.getStatut()));
    d.designations().reouvertureDemandee(r);
    return vue(r);
  }

  @Override
  @Transactional
  public ReclamationVue rouvrir(Long deliberationId, Long reclamationId, String motif) {
    Reclamation r = trouver(reclamationId);
    Deliberation deliberation = r.getDeliberation();
    if (!Objects.equals(deliberation.getId(), deliberationId)) {
      throw new RegleMetierException(Reclamation.RECLAMATION_INVALIDE, "La réclamation "
          + r.getNumero() + " ne porte pas sur cette délibération.");
    }
    d.acces().verifier(REOUVERTURE_AUTORISER, cible(deliberation));
    var avant = deliberation.getStatut();
    r.autoriserReouverture(motif, utilisateurConnecte(), LocalDateTime.now(horloge));
    d.audit().journaliser("REOUVERTURE", "Deliberation", deliberation.getId(),
        deliberation.getId(), "Réouverture autorisée (réclamation " + r.getNumero() + ")",
        r.getMotifReouverture(), Map.of("statut", avant),
        Map.of("statut", deliberation.getStatut(), "reclamation", r.getNumero()));
    d.designations().reouvertureAutorisee(r);
    return vue(r);
  }

  @Override
  @Transactional
  public ReclamationVue cloturer(Long reclamationId, StatutReclamation statut, String issue) {
    Reclamation r = trouver(reclamationId);
    d.acces().verifier(RECLAMATION_TRAITER, cible(r.getDeliberation()));
    StatutReclamation avant = r.getStatut();
    r.cloturer(statut, issue, LocalDateTime.now(horloge), d.designations().fuseau());
    d.audit().journaliser("RECLAMATION_CLOTUREE", "Reclamation", r.getId(),
        r.getDeliberation().getId(), r.getNumero() + " : " + r.getStatut(), r.getIssue(),
        Map.of("statut", avant), Map.of("statut", r.getStatut()));
    d.designations().reclamationCloturee(r);
    return vue(r);
  }

  // --- Outils ---

  private ReclamationVue vue(Reclamation r) {
    return ReclamationVue.de(r, noms(Stream.of(r.getEnregistreePar(), r.getDemandeePar(),
        r.getAutoriseePar())));
  }

  private Map<Long, String> noms(Stream<Long> ids) {
    Set<Long> uniques = new HashSet<>();
    ids.filter(Objects::nonNull).forEach(uniques::add);
    Map<Long, String> noms = new HashMap<>();
    if (!uniques.isEmpty()) {
      d.comptes().comptes(List.copyOf(uniques)).forEach((id, c) -> noms.put(id, c.nomComplet()));
    }
    return noms;
  }

  private static String etudiant(Reclamation r) {
    var e = r.getInscriptionAnnuelle().getEtudiant();
    return e.getMatricule() + " " + e.getNom() + " " + e.getPrenom();
  }

  private static Long utilisateurConnecte() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    try {
      return Long.valueOf(auth.getName());
    } catch (RuntimeException sansCompte) {
      throw new AccesRefuseException("Aucun utilisateur connecté.");
    }
  }

  private Reclamation trouver(Long reclamationId) {
    return d.reclamations().trouver(reclamationId)
        .orElseThrow(() -> new RessourceIntrouvableException("Réclamation", reclamationId));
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
