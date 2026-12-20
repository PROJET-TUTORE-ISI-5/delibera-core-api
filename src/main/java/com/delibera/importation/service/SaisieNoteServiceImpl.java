package com.delibera.importation.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.Note;
import com.delibera.importation.domaine.OrigineNote;
import com.delibera.importation.domaine.StatutNote;
import com.delibera.importation.domaine.TypeDonneesImport.Permissions;
import com.delibera.importation.repository.InscriptionPedagogiqueRepository;
import com.delibera.importation.repository.NoteRepository;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Evaluation;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.StatutAnnee;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link SaisieNoteService}. */
@Service
@Transactional
class SaisieNoteServiceImpl implements SaisieNoteService {

  static final String NOTE_SAISIE = "NOTE_SAISIE";

  private final InscriptionPedagogiqueRepository pedagogiques;
  private final NoteRepository notes;
  private final ReferentielService referentiel;
  private final ControleAccesService acces;
  private final AuditService audit;
  private final Clock horloge;

  @Autowired
  SaisieNoteServiceImpl(InscriptionPedagogiqueRepository pedagogiques, NoteRepository notes,
      ReferentielService referentiel, ControleAccesService acces, AuditService audit) {
    this(pedagogiques, notes, referentiel, acces, audit, Clock.systemUTC());
  }

  SaisieNoteServiceImpl(InscriptionPedagogiqueRepository pedagogiques, NoteRepository notes,
      ReferentielService referentiel, ControleAccesService acces, AuditService audit,
      Clock horloge) {
    this.pedagogiques = pedagogiques;
    this.notes = notes;
    this.referentiel = referentiel;
    this.acces = acces;
    this.audit = audit;
    this.horloge = horloge;
  }

  @Override
  public NoteSaisie saisir(Long inscriptionPedagogiqueId, Long evaluationId, BigDecimal valeur,
      StatutNote statut) {
    Objects.requireNonNull(statut, "statut");
    InscriptionPedagogique inscription = pedagogiques.findById(inscriptionPedagogiqueId)
        .filter(i -> i.appartientA(ecoleCourante()))
        .orElseThrow(() -> new RessourceIntrouvableException("Inscription pédagogique",
            inscriptionPedagogiqueId));
    Evaluation evaluation = referentiel.evaluationParId(evaluationId);
    if (!evaluation.appartientA(ecoleCourante())) {
      throw new RessourceIntrouvableException("Évaluation", evaluationId);
    }
    Niveau niveau = inscription.getInscriptionAnnuelle().getNiveau();
    acces.verifier(evaluation.getTypeEvaluation().estRattrapage()
            ? Permissions.RATTRAPAGE_SAISIR : Permissions.NOTE_SAISIR,
        Cible.niveau(null, niveau.getCycle().getId(), niveau.getId()));
    AnneeAcademique annee = inscription.getInscriptionAnnuelle().getAnneeAcademique();
    if (annee.getStatut() != StatutAnnee.OUVERTE) {
      throw new RegleMetierException(ImportServiceImpl.ANNEE_NON_OUVERTE, "L'année "
          + annee.getCode() + " n'est pas ouverte : ses notes ne se saisissent plus.");
    }

    Optional<Note> ancienne = notes.actives(List.of(inscription.getId())).stream()
        .filter(n -> Objects.equals(n.getEvaluation().getId(), evaluation.getId()))
        .findFirst();
    if (ancienne.isPresent() && ancienne.get().memeResultat(valeur, statut)) {
      return NoteSaisie.de(ancienne.get(), false);
    }
    Note nouvelle = new Note(inscription, evaluation, valeur, statut, OrigineNote.SAISIE,
        LocalDateTime.now(horloge), null);
    if (ancienne.isPresent()) {
      ancienne.get().remplacerPar(nouvelle);
      // L'ancienne note est désactivée avant l'insertion : une seule note active par
      // inscription et par évaluation (index unique partiel).
      notes.flush();
    }
    notes.save(nouvelle);
    if (ancienne.isPresent()) {
      audit.journaliser(TraitementNotes.NOTE_REMPLACEE, TraitementNotes.ENTITE,
          ancienne.get().getId(), TraitementNotes.trace(ancienne.get()),
          TraitementNotes.trace(nouvelle));
    } else {
      audit.journaliser(NOTE_SAISIE, TraitementNotes.ENTITE, nouvelle.getId(), null,
          TraitementNotes.trace(nouvelle));
    }
    return NoteSaisie.de(nouvelle, true);
  }

  /**
   * Le filtre d'isolation ne s'applique pas à un objet déjà présent dans la session : le service
   * vérifie aussi l'école des objets qu'il charge par identifiant (BNF12).
   */
  private static Long ecoleCourante() {
    return ContexteEcole.ecoleCourante().orElse(ContexteEcole.AUCUNE_ECOLE);
  }
}
