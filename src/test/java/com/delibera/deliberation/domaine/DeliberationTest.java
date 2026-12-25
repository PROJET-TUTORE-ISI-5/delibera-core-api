package com.delibera.deliberation.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.regles.domaine.CombinaisonCC;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ModeMoyenne;
import com.delibera.regles.domaine.ModeRattrapage;
import com.delibera.regles.domaine.OperateurComparaison;
import com.delibera.regles.domaine.OperateurLogique;
import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.PorteeParametres;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.TraitementAbsence;
import com.delibera.regles.domaine.VariableRegle;
import com.delibera.securite.domaine.QualiteJury;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeliberationTest {

  private static final LocalDateTime MAINTENANT = LocalDateTime.of(2027, 2, 1, 9, 0);
  private static final LocalDate JOUR = LocalDate.of(2027, 1, 28);

  private final AnneeAcademique annee = new AnneeAcademique("2026-2027",
      LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 31));
  private final Niveau ing1 = new Niveau("ING1", 1, "Ingénieur 1", false,
      new Cycle("ING", "Cycle ingénieur"));
  private final ParametreDeliberation parametres = new ParametreDeliberation(annee,
      PorteeParametres.ECOLE, null, null, new Reglages(60, new BigDecimal("10"),
          new BigDecimal("7"), true, ModeRattrapage.REMPLACE_SN,
          ModeMoyenne.PONDEREE_PAR_CREDITS, CombinaisonCC.MOYENNE, TraitementAbsence.ZERO, 15,
          3));

  @Test
  void uneNouvelleDeliberationEstEnPreparationEtNonFigee() {
    Deliberation d = new Deliberation(annee, ing1);

    assertThat(d.getStatut()).isEqualTo(StatutDeliberation.EN_PREPARATION);
    assertThat(d.estModifiable()).isTrue();
    assertThat(d.estFigee()).isFalse();
    assertThat(d.regleApplicable(null, null)).isEmpty();
  }

  @Test
  void chaqueLancementReprendLesVersionsActivesJusquALaSeance() throws Exception {
    Deliberation d = new Deliberation(annee, ing1);
    ReglePassage v1 = avecId(regle("ING1-PASSAGE"), 1L);
    ReglePassage v2 = avecId(regle("ING1-PASSAGE"), 2L);
    avecId(parametres, 10L);

    assertThat(d.retenirVersions(parametres, List.of(v1))).isTrue();
    d.marquerPreDeliberee(MAINTENANT);
    assertThat(d.estFigee()).isFalse(); // décision 0041
    assertThat(d.retenirVersions(parametres, List.of(v1))).isFalse();
    assertThat(d.retenirVersions(parametres, List.of(v2))).isTrue();

    assertThat(d.getStatut()).isEqualTo(StatutDeliberation.PRE_DELIBEREE);
    assertThat(d.getDatePreDeliberation()).isEqualTo(MAINTENANT);
    assertThat(d.getRegles()).containsExactly(v2);
    assertThat(d.regleApplicable(null, null)).contains(v2);
  }

  @Test
  void laSeanceExigeUnePreDeliberationAvecLesVersionsActives() throws Exception {
    Deliberation d = new Deliberation(annee, ing1);
    ReglePassage v1 = avecId(regle("ING1-PASSAGE"), 1L);
    ReglePassage v2 = avecId(regle("ING1-PASSAGE"), 2L);
    avecId(parametres, 10L);
    d.retenirVersions(parametres, List.of(v1));

    d.exigerVersionsAJour(parametres, List.of(v1));
    assertThatThrownBy(() -> d.exigerVersionsAJour(parametres, List.of(v2)))
        .extracting("code").isEqualTo(Deliberation.PRE_DELIBERATION_A_RELANCER);
    // Jeu modifié sur place depuis le lancement : son verrou a changé
    Field verrou = com.delibera.commun.entite.EntiteBase.class.getDeclaredField("verrou");
    verrou.setAccessible(true);
    verrou.set(parametres, 1);
    assertThatThrownBy(() -> d.exigerVersionsAJour(parametres, List.of(v1)))
        .extracting("code").isEqualTo(Deliberation.PRE_DELIBERATION_A_RELANCER);
  }

  @Test
  void lesVersionsSontFigeesDesLOuvertureDeLaSeance() throws Exception {
    Deliberation d = avecStatut(StatutDeliberation.EN_SEANCE);
    Field champ = Deliberation.class.getDeclaredField("parametres");
    champ.setAccessible(true);
    champ.set(d, parametres);

    assertThat(d.estFigee()).isTrue();
    assertThatThrownBy(() -> d.retenirVersions(parametres, List.of()))
        .extracting("code").isEqualTo(Deliberation.TRANSITION_INTERDITE);
  }

  @Test
  void laPreDeliberationNeSeRelancePlusApresLOuvertureDeLaSeance() throws Exception {
    Deliberation enSeance = avecStatut(StatutDeliberation.EN_SEANCE);
    Deliberation cloturee = avecStatut(StatutDeliberation.CLOTUREE);

    assertThatThrownBy(() -> enSeance.marquerPreDeliberee(MAINTENANT))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", Deliberation.TRANSITION_INTERDITE);
    assertThatThrownBy(cloturee::exigerLancable)
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", Deliberation.DELIBERATION_NON_MODIFIABLE);
    assertThat(cloturee.estModifiable()).isFalse();
  }

  @Test
  void leJuryAUnPresidentEtAuMoinsUnMembreDesignesUneSeuleFois() {
    Deliberation d = new Deliberation(annee, ing1);

    assertThatThrownBy(() -> d.constituerJury(null, List.of(2L), JOUR))
        .hasFieldOrPropertyWithValue("code", Deliberation.JURY_INVALIDE);
    assertThatThrownBy(() -> d.constituerJury(1L, List.of(), JOUR))
        .hasFieldOrPropertyWithValue("code", Deliberation.JURY_INVALIDE);
    assertThatThrownBy(() -> d.constituerJury(1L, List.of(2L, 2L), JOUR))
        .hasFieldOrPropertyWithValue("code", Deliberation.JURY_INVALIDE);
    assertThatThrownBy(() -> d.constituerJury(1L, List.of(1L, 2L), JOUR))
        .hasFieldOrPropertyWithValue("code", Deliberation.JURY_INVALIDE);
    assertThat(d.getJury()).isEmpty();
    assertThat(d.estJuryConstitue()).isFalse();
  }

  @Test
  void uneNouvelleCompositionGardeLesDesignationsInchangees() {
    Deliberation d = new Deliberation(annee, ing1);
    assertThat(d.constituerJury(1L, List.of(2L, 3L), JOUR))
        .extracting(MembreJury::getUtilisateurId).containsExactly(1L, 2L, 3L);

    // Quand 3 est retiré, 2 devient président, 1 membre et 4 est ajouté
    LocalDate plusTard = JOUR.plusDays(3);
    assertThat(d.constituerJury(2L, List.of(1L, 4L), plusTard))
        .extracting(MembreJury::getUtilisateurId, MembreJury::getQualite)
        .containsExactly(tuple(2L, QualiteJury.PRESIDENT), tuple(1L, QualiteJury.MEMBRE),
            tuple(4L, QualiteJury.MEMBRE));
    // Puis la même composition : personne à prévenir
    assertThat(d.constituerJury(2L, List.of(1L, 4L), plusTard.plusDays(1))).isEmpty();

    assertThat(d.getJury()).extracting(MembreJury::getUtilisateurId,
            MembreJury::getQualite, MembreJury::getDateDesignation)
        .containsExactlyInAnyOrder(tuple(1L, QualiteJury.MEMBRE, plusTard),
            tuple(2L, QualiteJury.PRESIDENT, plusTard), tuple(4L, QualiteJury.MEMBRE, plusTard));
    assertThat(d.estJuryConstitue()).isTrue();
    assertThat(d.membre(3L)).isEmpty();
  }

  @Test
  void laSeanceSOuvreSurUneDeliberationPreDelibereeAvecSonJury() throws Exception {
    Deliberation d = new Deliberation(annee, ing1);
    assertThatThrownBy(() -> d.ouvrirSeance(MAINTENANT))
        .hasFieldOrPropertyWithValue("code", Deliberation.TRANSITION_INTERDITE);
    d.retenirVersions(parametres, List.of(regle("ING1-PASSAGE")));
    d.marquerPreDeliberee(MAINTENANT);
    assertThatThrownBy(() -> d.ouvrirSeance(MAINTENANT))
        .hasFieldOrPropertyWithValue("code", Deliberation.JURY_INVALIDE);

    d.constituerJury(1L, List.of(2L), JOUR);
    d.ouvrirSeance(MAINTENANT.plusHours(1));

    assertThat(d.getStatut()).isEqualTo(StatutDeliberation.EN_SEANCE);
    assertThat(d.getDateSeance()).isEqualTo(MAINTENANT.plusHours(1));
    assertThatThrownBy(() -> d.ouvrirSeance(MAINTENANT))
        .hasFieldOrPropertyWithValue("code", Deliberation.TRANSITION_INTERDITE);
    assertThatThrownBy(() -> avecStatut(StatutDeliberation.CLOTUREE)
            .constituerJury(1L, List.of(2L), JOUR))
        .hasFieldOrPropertyWithValue("code", Deliberation.DELIBERATION_NON_MODIFIABLE);
  }

  @Test
  void laClotureSuitLaSeanceEtLaPublicationSuitLaCloture() throws Exception {
    Deliberation d = new Deliberation(annee, ing1);
    d.retenirVersions(parametres, List.of(regle("ING1-PASSAGE")));
    d.marquerPreDeliberee(MAINTENANT);
    d.constituerJury(1L, List.of(2L), JOUR);
    assertThatThrownBy(() -> d.cloturer(MAINTENANT))
        .hasFieldOrPropertyWithValue("code", Deliberation.TRANSITION_INTERDITE);
    assertThatThrownBy(() -> d.publier(JOUR))
        .hasFieldOrPropertyWithValue("code", Deliberation.TRANSITION_INTERDITE);
    d.ouvrirSeance(MAINTENANT);

    d.cloturer(MAINTENANT.plusHours(3));
    d.publier(JOUR.plusDays(1));

    assertThat(d.getStatut()).isEqualTo(StatutDeliberation.CLOTUREE);
    assertThat(d.getDateCloture()).isEqualTo(MAINTENANT.plusHours(3));
    assertThat(d.getDatePublication()).isEqualTo(JOUR.plusDays(1));
    assertThat(d.estModifiable()).isFalse();
    assertThatThrownBy(() -> d.publier(JOUR.plusDays(2)))
        .hasFieldOrPropertyWithValue("code", Deliberation.TRANSITION_INTERDITE);
    assertThatThrownBy(() -> d.cloturer(MAINTENANT))
        .hasFieldOrPropertyWithValue("code", Deliberation.DELIBERATION_NON_MODIFIABLE);
  }

  @Test
  void seuleUneDeliberationClotureeEtPublieeSeRouvre() throws Exception {
    Deliberation d = new Deliberation(annee, ing1);
    d.retenirVersions(parametres, List.of(regle("ING1-PASSAGE")));
    d.marquerPreDeliberee(MAINTENANT);
    d.constituerJury(1L, List.of(2L), JOUR);
    d.ouvrirSeance(MAINTENANT);
    d.cloturer(MAINTENANT.plusHours(1));
    assertThatThrownBy(() -> d.rouvrir(MAINTENANT.plusDays(1)))
        .hasFieldOrPropertyWithValue("code", Deliberation.TRANSITION_INTERDITE);
    d.publier(JOUR.plusDays(1));

    d.rouvrir(MAINTENANT.plusDays(3));

    assertThat(d.getStatut()).isEqualTo(StatutDeliberation.ROUVERTE);
    assertThat(d.getDateReouverture()).isEqualTo(MAINTENANT.plusDays(3));
    assertThat(d.estModifiable()).isTrue();
    d.exigerEnSeance();
    assertThatThrownBy(() -> d.rouvrir(MAINTENANT.plusDays(4)))
        .hasFieldOrPropertyWithValue("code", Deliberation.TRANSITION_INTERDITE);
    // Une nouvelle clôture annule la publication : il faut publier de nouveau
    d.cloturer(MAINTENANT.plusDays(5));
    assertThat(d.estPubliee()).isFalse();
  }

  private ReglePassage regle(String code) {
    return new ReglePassage(code, "Passage", ing1, null, null, LocalDate.of(2026, 10, 1),
        OperateurLogique.ET, List.of(new ConditionRegle(1, VariableRegle.CREDITS_ANNUELS,
            OperateurComparaison.SUP_EGAL, BigDecimal.valueOf(60), false, null, null, null)));
  }

  private static <T> T avecId(T entite, Long id) throws Exception {
    Field champ = com.delibera.commun.entite.EntiteBase.class.getDeclaredField("id");
    champ.setAccessible(true);
    champ.set(entite, id);
    return entite;
  }

  /** Les transitions vers la séance et la clôture viennent avec les lots suivants. */
  private Deliberation avecStatut(StatutDeliberation statut) throws Exception {
    Deliberation d = new Deliberation(annee, ing1);
    Field champ = Deliberation.class.getDeclaredField("statut");
    champ.setAccessible(true);
    champ.set(d, statut);
    return d;
  }
}
