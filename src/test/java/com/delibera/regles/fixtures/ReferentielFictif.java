package com.delibera.regles.fixtures;

import com.delibera.commun.entite.EntiteBase;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.domaine.UE;
import com.delibera.regles.domaine.CombinaisonCC;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ModeMoyenne;
import com.delibera.regles.domaine.ModeRattrapage;
import com.delibera.regles.domaine.OperateurComparaison;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.TraitementAbsence;
import com.delibera.regles.domaine.VariableRegle;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Référentiel fictif, sur le modèle du cycle Ingénieur : Ing 1 à Ing 5, Tronc commun (Ing 1 et
 * Ing 2), ISI (Ing 3 à Ing 5) et sa spécialité GL, une UE, une année. Identifiants fixés, sans
 * base de données.
 */
public final class ReferentielFictif {

  public final Cycle ing = avecId(new Cycle("ING", "Cycle Ingénieur"), 1L);
  public final Cycle licence = avecId(new Cycle("LIC", "Licence"), 2L);
  public final Niveau ing1 = niveau(1);
  public final Niveau ing2 = niveau(2);
  public final Niveau ing3 = niveau(3);
  public final Niveau ing4 = niveau(4);
  public final Niveau ing5 = niveau(5);
  public final Niveau l1 = avecId(new Niveau("L1", 1, "L1", false, licence), 21L);
  public final Filiere troncCommun =
      avecId(new Filiere("TC", "Tronc commun", ing, List.of(ing1, ing2)), 41L);
  public final Filiere isi =
      avecId(new Filiere("ISI", "Systèmes d'information", ing, List.of(ing3, ing4, ing5)), 42L);
  public final Specialite gl = avecId(new Specialite("GL", "Génie logiciel", isi), 51L);
  public final UE ue = avecId(new UE("ISI3101", "Génie logiciel"), 71L);
  public final AnneeAcademique annee = avecId(new AnneeAcademique("2026-2027",
      LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 31)), 2L);

  public ReferentielFictif() {
    ing1.definirNiveauSuivant(ing2);
    ing2.definirNiveauSuivant(ing3);
    ing3.definirNiveauSuivant(ing4);
    ing4.definirNiveauSuivant(ing5);
  }

  private Niveau niveau(int n) {
    return avecId(new Niveau("ING" + n, n, "Ing " + n, n == 5, ing), 10L + n);
  }

  /** Donne un identifiant à une entité non enregistrée. */
  public static <T extends EntiteBase> T avecId(T entite, Long id) {
    ReflectionTestUtils.setField(entite, "id", id);
    return entite;
  }

  /** Condition de crédits annuels, éventuellement dérogeable avec un seuil limite. */
  public static ConditionRegle credits(int ordre, OperateurComparaison op, int valeur,
      boolean derogeable, Integer seuil) {
    return new ConditionRegle(ordre, VariableRegle.CREDITS_ANNUELS, op, BigDecimal.valueOf(valeur),
        derogeable, seuil == null ? null : BigDecimal.valueOf(seuil), null, null);
  }

  /** Aucune dette sur le niveau. */
  public static ConditionRegle sansDette(int ordre, Niveau niveau) {
    return new ConditionRegle(ordre, VariableRegle.DETTE_NIVEAU, OperateurComparaison.EGAL,
        BigDecimal.ZERO, false, null, niveau, null);
  }

  /** Réglages complets, avec les notes données. */
  public static Reglages reglages(String noteValidation, String noteEliminatoire) {
    return new Reglages(60, new BigDecimal(noteValidation), new BigDecimal(noteEliminatoire), true,
        ModeRattrapage.REMPLACE_SN, ModeMoyenne.PONDEREE_PAR_CREDITS, CombinaisonCC.MOYENNE,
        TraitementAbsence.ZERO, 7, 3);
  }
}
