package com.delibera.importation.service;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.Note;
import com.delibera.importation.repository.AcquisECRepository;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.repository.InscriptionPedagogiqueRepository;
import com.delibera.importation.repository.NoteRepository;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link InscriptionService}. */
@Service
@Transactional(readOnly = true)
class InscriptionServiceImpl implements InscriptionService {

  static final String ACQUIS_EXISTANT = "ACQUIS_EXISTANT";

  private final InscriptionAnnuelleRepository annuelles;
  private final InscriptionPedagogiqueRepository pedagogiques;
  private final NoteRepository notes;
  private final AcquisECRepository acquis;

  InscriptionServiceImpl(InscriptionAnnuelleRepository annuelles,
      InscriptionPedagogiqueRepository pedagogiques, NoteRepository notes,
      AcquisECRepository acquis) {
    this.annuelles = annuelles;
    this.pedagogiques = pedagogiques;
    this.notes = notes;
    this.acquis = acquis;
  }

  @Override
  public List<InscriptionAnnuelle> inscriptions(Long anneeId, Long niveauId) {
    return annuelles.population(Objects.requireNonNull(anneeId, "anneeId"),
        Objects.requireNonNull(niveauId, "niveauId"));
  }

  @Override
  public List<InscriptionPedagogique> pedagogiques(Collection<Long> inscriptionAnnuelleIds) {
    return inscriptionAnnuelleIds.isEmpty() ? List.of()
        : pedagogiques.deInscriptions(inscriptionAnnuelleIds);
  }

  @Override
  public List<Note> notesActives(Collection<Long> inscriptionPedagogiqueIds) {
    return inscriptionPedagogiqueIds.isEmpty() ? List.of()
        : notes.activesAvecEvaluation(inscriptionPedagogiqueIds);
  }

  @Override
  public List<AcquisEC> acquis(Collection<Long> etudiantIds) {
    return etudiantIds.isEmpty() ? List.of() : acquis.findByEtudiantIdIn(etudiantIds);
  }

  @Override
  @Transactional
  public void enregistrerAcquis(List<AcquisEC> nouveaux) {
    if (nouveaux.isEmpty()) {
      return;
    }
    Set<String> credites = new HashSet<>(acquis.couples(nouveaux.stream()
        .map(a -> a.getEtudiant().getId()).distinct().toList()));
    for (AcquisEC nouveau : nouveaux) {
      if (!credites.add(nouveau.getEtudiant().getId() + "|" + nouveau.getEc().getId())) {
        throw new ConflitException(ACQUIS_EXISTANT, "L'EC " + nouveau.getEc().getCodeEC()
            + " est déjà crédité à l'étudiant " + nouveau.getEtudiant().getMatricule() + ".");
      }
    }
    acquis.saveAll(nouveaux);
  }

  @Override
  public List<AcquisEC> acquisDeLaDeliberation(Long deliberationId) {
    return acquis.findByDeliberationId(deliberationId);
  }

  @Override
  @Transactional
  public void retirerAcquis(List<AcquisEC> retires) {
    for (AcquisEC a : retires) {
      if (a.getDeliberationId() == null) {
        throw new IllegalArgumentException("Seul un acquis accordé par une délibération se "
            + "retire (acquis " + a.getId() + ").");
      }
    }
    acquis.deleteAll(retires);
    acquis.flush();
  }
}
