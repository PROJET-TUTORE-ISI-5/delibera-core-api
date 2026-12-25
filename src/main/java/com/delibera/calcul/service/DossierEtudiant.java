package com.delibera.calcul.service;

import com.delibera.calcul.domaine.Dette;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.Note;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Données d'un étudiant, chargées par M7 par requêtes groupées (A1), sur lesquelles M6 calcule
 * sans accès à la base.
 *
 * @param pedagogiques inscriptions aux enseignements de l'année (motifs NORMAL et DETTE)
 * @param notesActives notes actives de ces inscriptions, sessions normale et de rattrapage
 * @param acquis EC déjà acquis (années antérieures, équivalences)
 * @param dettesAnterieures dettes ouvertes des années précédentes
 * @param notesRelevees notes relevées par le jury, par identifiant d'inscription pédagogique
 * @param reputes crédits réputés acquis, ajoutés au cumul (décision 0040)
 */
public record DossierEtudiant(InscriptionAnnuelle inscription,
    List<InscriptionPedagogique> pedagogiques, List<Note> notesActives, List<AcquisEC> acquis,
    List<Dette> dettesAnterieures, Map<Long, BigDecimal> notesRelevees,
    CreditsReputes reputes) {

  /** Dossier sans crédit réputé acquis. */
  public DossierEtudiant(InscriptionAnnuelle inscription,
      List<InscriptionPedagogique> pedagogiques, List<Note> notesActives, List<AcquisEC> acquis,
      List<Dette> dettesAnterieures, Map<Long, BigDecimal> notesRelevees) {
    this(inscription, pedagogiques, notesActives, acquis, dettesAnterieures, notesRelevees,
        CreditsReputes.AUCUN);
  }

  public DossierEtudiant {
    Objects.requireNonNull(inscription, "inscription");
    pedagogiques = List.copyOf(pedagogiques);
    notesActives = List.copyOf(notesActives);
    acquis = List.copyOf(acquis);
    dettesAnterieures = List.copyOf(dettesAnterieures);
    notesRelevees = notesRelevees == null ? Map.of() : Map.copyOf(notesRelevees);
    reputes = reputes == null ? CreditsReputes.AUCUN : reputes;
  }

  /** Copie du dossier avec des crédits réputés acquis (décision 0040). */
  public DossierEtudiant avecReputes(CreditsReputes credits) {
    return new DossierEtudiant(inscription, pedagogiques, notesActives, acquis,
        dettesAnterieures, notesRelevees, credits);
  }

  /** Copie du dossier où le jury relève la note d'une inscription pédagogique (A6). */
  public DossierEtudiant avecNoteRelevee(Long inscriptionPedagogiqueId, BigDecimal note) {
    Map<Long, BigDecimal> relevees = new HashMap<>(notesRelevees);
    relevees.put(inscriptionPedagogiqueId, note);
    return new DossierEtudiant(inscription, pedagogiques, notesActives, acquis,
        dettesAnterieures, relevees, reputes);
  }

  /** Identifiants des EC déjà acquis. */
  public Set<Long> ecsAcquis() {
    return acquis.stream().map(a -> a.getEc().getId()).collect(Collectors.toSet());
  }

  /** Notes actives d'une inscription pédagogique. */
  public List<Note> notesDe(InscriptionPedagogique ip) {
    return notesActives.stream()
        .filter(n -> Objects.equals(n.getInscriptionPedagogique().getId(), ip.getId()))
        .toList();
  }
}
