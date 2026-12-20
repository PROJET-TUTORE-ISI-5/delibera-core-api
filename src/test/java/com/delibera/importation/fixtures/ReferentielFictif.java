package com.delibera.importation.fixtures;

import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Classe;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionEnseignement;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionTypeEvaluation;
import com.delibera.referentiel.domaine.NatureEvaluation;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Semestre;
import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.domaine.TypeSession;
import com.delibera.referentiel.domaine.UE;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Référentiel fictif en mémoire, avec identifiants, pour les tests unitaires de M5 : cycle ING,
 * niveaux ING1 à ING3, filière TC (ING1, ING2), filière ISI (ING3) et sa spécialité GL, année
 * 2026-2027 ouverte, classe ING1-A (ING1, TC), semestres S1 et S2, et une UE programmée.
 */
public final class ReferentielFictif {

  public final Cycle cycle = avecId(new Cycle("ING", "Cycle ingénieur"), 1L);
  public final Niveau ing1 = avecId(new Niveau("ING1", 1, "Ingénieur 1", false, cycle), 11L);
  public final Niveau ing2 = avecId(new Niveau("ING2", 2, "Ingénieur 2", false, cycle), 12L);
  public final Niveau ing3 = avecId(new Niveau("ING3", 3, "Ingénieur 3", false, cycle), 13L);
  public final Filiere tc =
      avecId(new Filiere("TC", "Tronc commun", cycle, List.of(ing1, ing2)), 21L);
  public final Filiere isi =
      avecId(new Filiere("ISI", "Systèmes d'information", cycle, List.of(ing3)), 22L);
  public final Specialite gl = avecId(new Specialite("GL", "Génie logiciel", isi), 23L);
  public final AnneeAcademique annee = annee();
  public final Classe ing1A = avecId(new Classe(annee, "ING1-A", ing1, tc, null), 31L);
  public final Semestre s1 = avecId(new Semestre(annee, "S1", 1), 41L);
  public final Semestre s2 = avecId(new Semestre(annee, "S2", 2), 42L);
  public final UE ueInfo = avecId(new UE("UE-INF1", "Informatique 1"), 61L);
  public final EC ecAlgo = avecId(new EC("EC-ALGO1", "Algorithmique"), 71L);
  public final EC ecProg = avecId(new EC("EC-PROG1", "Programmation"), 72L);

  /**
   * UE-INF1 programmée en ING1, S1, pour TC : EC-ALGO1 (CC 40, SN 60, types 93 et 94) et EC-PROG1
   * (SN 100 et rattrapage, types 95 et 96).
   */
  public final MaquetteUE maquetteInfo = maquetteInfo();
  public final SessionEvaluation sessionNormale = avecId(new SessionEvaluation(annee,
      TypeSession.NORMALE, LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 31)), 111L);
  public final SessionEvaluation sessionRattrapage = avecId(new SessionEvaluation(annee,
      TypeSession.RATTRAPAGE, LocalDate.of(2027, 2, 10), LocalDate.of(2027, 2, 20)), 112L);

  private MaquetteUE maquetteInfo() {
    MaquetteUE maquette = avecId(new MaquetteUE(ueInfo, ing1, s1, true, List.of(tc), List.of(),
        List.of(
            new DefinitionEnseignement(ecAlgo, 4, List.of(
                new DefinitionTypeEvaluation(NatureEvaluation.CC, "CC", new BigDecimal("40")),
                new DefinitionTypeEvaluation(NatureEvaluation.SN, "SN", new BigDecimal("60")))),
            new DefinitionEnseignement(ecProg, 3, List.of(
                new DefinitionTypeEvaluation(NatureEvaluation.SN, "SN", new BigDecimal("100")),
                new DefinitionTypeEvaluation(NatureEvaluation.RAT, "Rattrapage",
                    new BigDecimal("100")))))),
        81L);
    avecId(maquette.getEnseignements().get(0), 91L);
    avecId(maquette.getEnseignements().get(1), 92L);
    long id = 93L;
    for (var enseignement : maquette.getEnseignements()) {
      for (var type : enseignement.getTypesEvaluation()) {
        avecId(type, id++);
      }
    }
    return maquette;
  }

  private static AnneeAcademique annee() {
    AnneeAcademique annee = new AnneeAcademique("2026-2027", LocalDate.of(2026, 10, 1),
        LocalDate.of(2027, 7, 31));
    annee.ouvrir();
    return avecId(annee, 51L);
  }

  public static <T> T avecId(T entite, Long id) {
    ReflectionTestUtils.setField(entite, "id", id);
    return entite;
  }
}
