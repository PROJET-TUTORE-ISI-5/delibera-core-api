package com.delibera.calcul.service;

import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import java.util.Objects;

/** Situation calculée et sa proposition (options et UE prioritaires comprises), à enregistrer. */
public record SituationCalculee(SituationAcademique situation, PropositionDecision proposition) {

  public SituationCalculee {
    Objects.requireNonNull(situation, "situation");
    Objects.requireNonNull(proposition, "proposition");
  }
}
