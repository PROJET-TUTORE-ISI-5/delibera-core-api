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
 * @param presumerCreditsAnterieurs crédits réputés acquis ajoutés au cumul : niveaux d'avant
 *     l'année précédente, et EC non repris d'un redoublant (décision 0040)
 * @param presumerTroncCommun au premier niveau de sa filière, tous les niveaux précédents du
 *     cycle sont réputés acquis, l'année précédente comprise (décision 0042)
 */
public record Reglages(int creditsAnnee, BigDecimal noteValidation, BigDecimal noteEliminatoire,
    boolean capitalisationEC, ModeRattrapage modeRattrapage, ModeMoyenne modeMoyenne,
    CombinaisonCC combinaisonCC, TraitementAbsence traitementAbsence, int delaiReclamationJours,
    int historiqueAnnees, boolean presumerCreditsAnterieurs, boolean presumerTroncCommun) {

  public static final String NOTE_ELIMINATOIRE_INVALIDE = "NOTE_ELIMINATOIRE_INVALIDE";

  /** Réglages sans présomption de crédits (décision 0040). */
  public Reglages(int creditsAnnee, BigDecimal noteValidation, BigDecimal noteEliminatoire,
      boolean capitalisationEC, ModeRattrapage modeRattrapage, ModeMoyenne modeMoyenne,
      CombinaisonCC combinaisonCC, TraitementAbsence traitementAbsence,
      int delaiReclamationJours, int historiqueAnnees) {
    this(creditsAnnee, noteValidation, noteEliminatoire, capitalisationEC, modeRattrapage,
        modeMoyenne, combinaisonCC, traitementAbsence, delaiReclamationJours, historiqueAnnees,
        false, false);
  }

  /** Réglages sans présomption à l'entrée d'une filière (décision 0042). */
  public Reglages(int creditsAnnee, BigDecimal noteValidation, BigDecimal noteEliminatoire,
      boolean capitalisationEC, ModeRattrapage modeRattrapage, ModeMoyenne modeMoyenne,
      CombinaisonCC combinaisonCC, TraitementAbsence traitementAbsence,
      int delaiReclamationJours, int historiqueAnnees, boolean presumerCreditsAnterieurs) {
    this(creditsAnnee, noteValidation, noteEliminatoire, capitalisationEC, modeRattrapage,
        modeMoyenne, combinaisonCC, traitementAbsence, delaiReclamationJours, historiqueAnnees,
        presumerCreditsAnterieurs, false);
  }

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
