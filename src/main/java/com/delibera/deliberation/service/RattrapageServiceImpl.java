package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.calcul.domaine.ResultatUE;
import com.delibera.calcul.service.CalculService;
import com.delibera.calcul.service.DossierEtudiant;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.repository.DeliberationRepository;
import com.delibera.deliberation.service.RattrapageVue.Etat;
import com.delibera.deliberation.service.RattrapageVue.Ligne;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.Note;
import com.delibera.importation.domaine.StatutNote;
import com.delibera.importation.service.InscriptionService;
import com.delibera.importation.service.SaisieNoteService;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.regles.domaine.Reglages;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link RattrapageService} (décision 0032). */
@Service
@Transactional(readOnly = true)
class RattrapageServiceImpl implements RattrapageService {

  static final String RATTRAPAGE_SAISIR = "RATTRAPAGE_SAISIR";
  static final String RATTRAPAGE_CLOS = "RATTRAPAGE_CLOS";
  static final String NOTE_NON_SIGNALEE = "NOTE_NON_SIGNALEE";

  /** Statuts où les notes de rattrapage se saisissent encore (CU07 : avant la séance). */
  private static final Set<StatutDeliberation> OUVERTS =
      Set.of(StatutDeliberation.EN_PREPARATION, StatutDeliberation.PRE_DELIBEREE);

  private final DeliberationRepository deliberations;
  private final InscriptionService inscriptions;
  private final CalculService calcul;
  private final SaisieNoteService saisieNotes;
  private final ControleAccesService acces;

  RattrapageServiceImpl(DeliberationRepository deliberations, InscriptionService inscriptions,
      CalculService calcul, SaisieNoteService saisieNotes, ControleAccesService acces) {
    this.deliberations = deliberations;
    this.inscriptions = inscriptions;
    this.calcul = calcul;
    this.saisieNotes = saisieNotes;
    this.acces = acces;
  }

  @Override
  public RattrapageVue lire(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    Cible cible = cible(deliberation);
    boolean saisit = acces.estAutorise(RATTRAPAGE_SAISIR, cible);
    if (!saisit) {
      acces.verifier(DeliberationServiceImpl.DOSSIER_CONSULTER, cible);
    }
    return vue(deliberation, saisit && OUVERTS.contains(deliberation.getStatut()));
  }

  @Override
  @Transactional
  public RattrapageVue saisir(Long deliberationId, List<Saisie> saisies) {
    Deliberation deliberation = ouverte(deliberationId);
    Map<Long, InscriptionAnnuelle> inscrites = inscrites(deliberation);
    Map<Long, InscriptionPedagogique> pedagogiques = inscriptions
        .pedagogiques(inscrites.keySet()).stream()
        .collect(Collectors.toMap(InscriptionPedagogique::getId, ip -> ip));
    for (Saisie saisie : saisies) {
      if (!pedagogiques.containsKey(saisie.inscriptionPedagogiqueId())) {
        throw new RessourceIntrouvableException("Inscription pédagogique de la délibération",
            saisie.inscriptionPedagogiqueId());
      }
    }
    // Toutes ou aucune : la première erreur annule la transaction.
    for (Saisie saisie : saisies) {
      saisieNotes.saisirRattrapage(saisie.inscriptionPedagogiqueId(), saisie.valeur(),
          saisie.statut());
    }
    return vue(deliberation, true);
  }

  @Override
  @Transactional
  public RattrapageVue confirmer(Long deliberationId, Long noteId) {
    Deliberation deliberation = ouverte(deliberationId);
    signalee(deliberation, noteId, Set.of(Etat.SIGNALEE));
    saisieNotes.confirmerRattrapage(noteId, deliberationId);
    return vue(deliberation, true);
  }

  @Override
  @Transactional
  public RattrapageVue exclure(Long deliberationId, Long noteId) {
    Deliberation deliberation = ouverte(deliberationId);
    signalee(deliberation, noteId, Set.of(Etat.SIGNALEE, Etat.CONFIRMEE));
    saisieNotes.exclureRattrapage(noteId, deliberationId);
    return vue(deliberation, true);
  }

  /** Délibération où le gestionnaire saisit encore le rattrapage. */
  private Deliberation ouverte(Long deliberationId) {
    Deliberation deliberation = charger(deliberationId);
    acces.verifier(RATTRAPAGE_SAISIR, cible(deliberation));
    if (!OUVERTS.contains(deliberation.getStatut())) {
      throw new RegleMetierException(RATTRAPAGE_CLOS, "La séance est ouverte ou la "
          + "délibération est close : les notes de rattrapage ne changent plus. Une erreur se "
          + "corrige par une réclamation, après la publication des résultats.");
    }
    return deliberation;
  }

  private void signalee(Deliberation deliberation, Long noteId, Set<Etat> etats) {
    boolean trouvee = vue(deliberation, true).lignes().stream()
        .anyMatch(l -> Objects.equals(l.noteId(), noteId) && etats.contains(l.etat()));
    if (!trouvee) {
      throw new RegleMetierException(NOTE_NON_SIGNALEE, "Cette note de rattrapage ne porte pas "
          + "sur un EC acquis en session normale, ou elle a déjà été traitée.");
    }
  }

  /**
   * Lignes de la délibération. Attendue : EC non acquis en session normale (ni validé ni
   * compensé), prévu au rattrapage par la maquette, et pas acquis une année antérieure. Toute
   * note de rattrapage active a aussi sa ligne.
   */
  /**
   * Notes de rattrapage signalées, ni confirmées ni exclues : elles bloquent l'ouverture de la
   * séance, après laquelle on ne peut plus les traiter (décision 0046).
   */
  long signalees(Deliberation deliberation) {
    return vue(deliberation, false).lignes().stream()
        .filter(l -> l.etat() == RattrapageVue.Etat.SIGNALEE)
        .count();
  }

  private RattrapageVue vue(Deliberation deliberation, boolean modifiable) {
    Map<Long, InscriptionAnnuelle> inscrites = inscrites(deliberation);
    List<InscriptionPedagogique> pedagogiques = inscriptions.pedagogiques(inscrites.keySet());
    Map<Long, List<InscriptionPedagogique>> pedagogiquesPar = pedagogiques.stream()
        .collect(Collectors.groupingBy(ip -> ip.getInscriptionAnnuelle().getId()));
    Map<Long, List<Note>> notesPar = inscriptions
        .notesActives(pedagogiques.stream().map(InscriptionPedagogique::getId).toList())
        .stream().collect(Collectors.groupingBy(
            n -> n.getInscriptionPedagogique().getInscriptionAnnuelle().getId()));
    Map<Long, List<AcquisEC>> acquisPar = CalculSituations.anterieurs(deliberation,
            inscriptions.acquis(inscrites.values().stream()
                .map(ia -> ia.getEtudiant().getId()).toList()))
        .stream().collect(Collectors.groupingBy(a -> a.getEtudiant().getId()));
    Reglages reglages = deliberation.aDesVersions()
        ? deliberation.getParametres().getReglages() : null;

    List<Ligne> lignes = new ArrayList<>();
    int apresCalcul = 0;
    for (InscriptionAnnuelle ia : inscrites.values()) {
      List<InscriptionPedagogique> siennes = pedagogiquesPar.getOrDefault(ia.getId(), List.of());
      List<Note> notes = notesPar.getOrDefault(ia.getId(), List.of());
      DossierEtudiant dossier = new DossierEtudiant(ia, siennes, notes,
          acquisPar.getOrDefault(ia.getEtudiant().getId(), List.of()), List.of(), Map.of());
      Map<Long, ResultatEC> sessionNormale = new HashMap<>();
      if (reglages != null) {
        for (ResultatUE ue : calcul.calculerSituation(dossier, reglages, false)
            .getResultatsUE()) {
          ue.getResultatsEC().forEach(r -> sessionNormale.put(
              r.getInscriptionPedagogique().getId(), r));
        }
      }
      Set<Long> acquis = dossier.ecsAcquis();
      for (InscriptionPedagogique ip : siennes) {
        Optional<Note> rattrapage = dossier.notesDe(ip).stream()
            .filter(n -> n.getEvaluation().getTypeEvaluation().estRattrapage()).findFirst();
        ResultatEC sn = sessionNormale.get(ip.getId());
        boolean acquisSn = sn != null && sn.getCreditsAcquis() > 0;
        boolean prevu = ip.getEnseignement().getTypesEvaluation().stream()
            .anyMatch(TypeEvaluation::estRattrapage);
        boolean attendue = sn != null && !acquisSn && prevu
            && !acquis.contains(ip.getEnseignement().getEc().getId());
        if (!attendue && rattrapage.isEmpty()) {
          continue;
        }
        Note note = rattrapage.orElse(null);
        if (note != null && deliberation.getDatePreDeliberation() != null
            && note.getDateSaisie().isAfter(deliberation.getDatePreDeliberation())) {
          apresCalcul++;
        }
        lignes.add(ligne(ia, ip, sn, acquisSn, note));
      }
    }
    lignes.sort(Comparator.comparing(Ligne::matricule).thenComparing(Ligne::codeEC));
    return new RattrapageVue(deliberation.getId(), deliberation.getStatut(), modifiable,
        reglages != null, deliberation.getDatePreDeliberation(), apresCalcul, lignes);
  }

  private static Ligne ligne(InscriptionAnnuelle ia, InscriptionPedagogique ip, ResultatEC sn,
      boolean acquisSn, Note note) {
    Etat etat;
    if (note == null) {
      etat = Etat.A_SAISIR;
    } else if (acquisSn) {
      etat = note.isRattrapageConfirme() ? Etat.CONFIRMEE : Etat.SIGNALEE;
    } else if (note.getStatut() == StatutNote.ABSENT
        || note.getStatut() == StatutNote.ABSENT_JUSTIFIE) {
      etat = Etat.ABSENTE;
    } else {
      etat = Etat.SAISIE;
    }
    return new Ligne(ip.getId(), ia.getId(), ia.getEtudiant().getMatricule(),
        ia.getEtudiant().getNom(), ia.getEtudiant().getPrenom(),
        ip.getEnseignement().getMaquetteUE().getUe().getCodeUE(),
        ip.getEnseignement().getEc().getCodeEC(), ip.getEnseignement().getEc().getLibelle(),
        sn == null || sn.estIncomplet() ? null : sn.getNoteEC(), acquisSn,
        note == null ? null : note.getId(), note == null ? null : note.getValeur(),
        note == null ? null : note.getStatut(), note == null ? null : note.getDateSaisie(),
        etat);
  }

  private Map<Long, InscriptionAnnuelle> inscrites(Deliberation deliberation) {
    Map<Long, InscriptionAnnuelle> parId = new LinkedHashMap<>();
    inscriptions.inscriptions(deliberation.getAnnee().getId(), deliberation.getNiveau().getId())
        .forEach(ia -> parId.put(ia.getId(), ia));
    return parId;
  }

  private Deliberation charger(Long deliberationId) {
    return deliberations.trouver(deliberationId)
        .orElseThrow(() -> new RessourceIntrouvableException("Délibération", deliberationId));
  }

  private static Cible cible(Deliberation deliberation) {
    Niveau niveau = deliberation.getNiveau();
    return Cible.deliberation(null, niveau.getCycle().getId(), niveau.getId(),
        deliberation.getId());
  }
}
