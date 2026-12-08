package com.delibera.regles.domaine;

import com.delibera.commun.erreur.RegleMetierException;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Réglages d'un jeu de paramètres de délibération (CU13, BF17) : ce qui dit comment on calcule.
 * Aucune valeur par défaut (BNF02).
 *
 * @param noteEliminatoire appliquée à chaque EC ; inférieure à la note de validation
 * @param delaiReclamationJours délai après la publication des résultats
 * @param historiqueAnnees profondeur des acquis importés
 */
public record Reglages(int creditsAnnee, BigDecimal noteValidation, BigDecimal noteEliminatoire,
    boolean capitalisationEC, ModeRattrapage modeRattrapage, ModeMoyenne modeMoyenne,
    CombinaisonCC combinaisonCC, TraitementAbsence traitementAbsence, int delaiReclamationJours,
    int historiqueAnnees) {

  public static final String NOTE_ELIMINATOIRE_INVALIDE = "NOTE_ELIMINATOIRE_INVALIDE";

  /** @throws RegleMetierException {@code NOTE_ELIMINATOIRE_INVALIDE} (CU13, étape 3) */
  public Reglages {
    Objects.requireNonNull(noteValidation, "noteValidation");
    Objects.requireNonNull(noteEliminatoire, "noteEliminatoire");
    Objects.requireNonNull(modeRattrapage, "modeRattrapage");
    Objects.requireNonNull(modeMoyenne, "modeMoyenne");
    Objects.requireNonNull(combinaisonCC, "combinaisonCC");
    Objects.requireNonNull(traitementAbsence, "traitementAbsence");
    if (noteEliminatoire.compareTo(noteValidation) >= 0) {
      throw new RegleMetierException(NOTE_ELIMINATOIRE_INVALIDE, "La note éliminatoire ("
          + noteEliminatoire.toPlainString() + ") doit être inférieure à la note de validation ("
          + noteValidation.toPlainString() + ").");
    }
  }
}
