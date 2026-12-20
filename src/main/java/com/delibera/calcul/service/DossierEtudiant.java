package com.delibera.calcul.service;

import com.delibera.calcul.domaine.Dette;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.Note;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Données d'un étudiant, chargées par M7 par requêtes groupées (A1), sur lesquelles M6 calcule
 * sans accès à la base.
 *
 * @param pedagogiques inscriptions aux enseignements de l'année (motifs NORMAL et DETTE)
 * @param notesActives notes actives de ces inscriptions, sessions normale et de rattrapage
 * @param acquis EC déjà acquis (années antérieures, équivalences)
 * @param dettesAnterieures dettes ouvertes des années précédentes
 * @param notesRelevees notes relevées par le jury, par identifiant d'inscription pédagogique
 */
public record DossierEtudiant(InscriptionAnnuelle inscription,
    List<InscriptionPedagogique> pedagogiques, List<Note> notesActives, List<AcquisEC> acquis,
    List<Dette> dettesAnterieures, Map<Long, BigDecimal> notesRelevees) {

  public DossierEtudiant {
    Objects.requireNonNull(inscription, "inscription");
    pedagogiques = List.copyOf(pedagogiques);
    notesActives = List.copyOf(notesActives);
    acquis = List.copyOf(acquis);
    dettesAnterieures = List.copyOf(dettesAnterieures);
    notesRelevees = notesRelevees == null ? Map.of() : Map.copyOf(notesRelevees);
  }

  /** Notes actives d'une inscription pédagogique. */
  public List<Note> notesDe(InscriptionPedagogique ip) {
    return notesActives.stream()
        .filter(n -> Objects.equals(n.getInscriptionPedagogique().getId(), ip.getId()))
        .toList();
  }
}
