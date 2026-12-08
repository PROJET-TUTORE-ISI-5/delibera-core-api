package com.delibera.referentiel.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionEnseignement;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionTypeEvaluation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Règles de la maquette (SPEC de M3, sections 6 et 11), sur l'exemple de SJI. */
class MaquetteUETest {

  private Niveau ing1;
  private Niveau ing3;
  private Filiere troncCommun;
  private Filiere isi;
  private Specialite genieLogiciel;
  private AnneeAcademique annee;
  private Semestre semestre;
  private UE ue;
  private EC algo;
  private EC bd;

  @BeforeEach
  void preparer() {
    Cycle ingenieur = new Cycle("ING", "Ingénieur");
    ing1 = new Niveau("ING1", 1, "Ing 1", false, ingenieur);
    Niveau ing2 = new Niveau("ING2", 2, "Ing 2", false, ingenieur);
    ing3 = new Niveau("ING3", 3, "Ing 3", false, ingenieur);
    troncCommun = new Filiere("TC", "Tronc commun", ingenieur, List.of(ing1, ing2));
    isi = new Filiere("ISI", "Systèmes d'information", ingenieur, List.of(ing3));
    genieLogiciel = new Specialite("ISI-GL", "Génie logiciel", isi);
    annee = new AnneeAcademique("2026-2027", LocalDate.of(2026, 10, 1),
        LocalDate.of(2027, 7, 31));
    semestre = new Semestre(annee, "Semestre 5", 1);
    ue = new UE("ISI3101", "Génie logiciel");
    algo = new EC("ALGO", "Algorithmique");
    bd = new EC("BD", "Bases de données");
  }

  @Test
  void lesCreditsSontLaSommeDesEnseignements() {
    MaquetteUE maquette = maquette(ing3, List.of(isi),
        List.of(enseignement(algo, 3, 40, 60), enseignement(bd, 2, 30, 70)));

    assertThat(maquette.getCredits()).isEqualTo(5);
  }

  @Test
  void uneMaquetteDIng1OuverteAIsiEstRefusee() {
    assertThatThrownBy(() -> maquette(ing1, List.of(isi), List.of(enseignement(algo, 3, 40, 60))))
        .isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo(Classe.FILIERE_NE_COUVRE_PAS_NIVEAU);
  }

  @Test
  void lesPourcentagesHorsRattrapageTotalisentCent() {
    DefinitionEnseignement quatreVingtDix = new DefinitionEnseignement(algo, 3, List.of(
        type(NatureEvaluation.CC, "CC", 40), type(NatureEvaluation.SN, "Examen", 50),
        type(NatureEvaluation.RAT, "Rattrapage", 10)));

    assertThatThrownBy(() -> maquette(ing3, List.of(isi), List.of(quatreVingtDix)))
        .extracting("code").isEqualTo(Enseignement.POURCENTAGES_INVALIDES);
  }

  @Test
  void leRattrapageNeComptePasDansLesCent() {
    DefinitionEnseignement avecRattrapage = new DefinitionEnseignement(algo, 3, List.of(
        type(NatureEvaluation.CC, "CC", 40), type(NatureEvaluation.SN, "Examen", 60),
        type(NatureEvaluation.RAT, "Rattrapage", 100)));

    MaquetteUE maquette = maquette(ing3, List.of(isi), List.of(avecRattrapage));

    assertThat(maquette.getEnseignements().get(0).getTypesEvaluation())
        .filteredOn(TypeEvaluation::estRattrapage).hasSize(1);
  }

  @Test
  void leMemeEcNeFigurePasDeuxFois() {
    assertThatThrownBy(() -> maquette(ing3, List.of(isi),
        List.of(enseignement(algo, 3, 40, 60), enseignement(algo, 2, 50, 50))))
        .extracting("code").isEqualTo(MaquetteUE.EC_EN_DOUBLE);
  }

  @Test
  void uneSpecialiteHorsDesFilieresEstRefusee() {
    assertThatThrownBy(() -> new MaquetteUE(ue, ing1, semestre, true, List.of(troncCommun),
        List.of(genieLogiciel), List.of(enseignement(algo, 3, 40, 60))))
        .extracting("code").isEqualTo(Classe.SPECIALITE_HORS_FILIERE);
  }

  @Test
  void ouvertureSelonLaFiliereEtLaSpecialite() {
    MaquetteUE limitee = new MaquetteUE(ue, ing3, semestre, false, List.of(isi),
        List.of(genieLogiciel), List.of(enseignement(algo, 3, 40, 60)));

    assertThat(limitee.estOuverteA(isi, genieLogiciel)).isTrue();
    assertThat(limitee.estOuverteA(isi, null)).isFalse();
    assertThat(limitee.estOuverteA(troncCommun, null)).isFalse();
    assertThat(maquette(ing3, List.of(isi), List.of(enseignement(algo, 3, 40, 60)))
        .estOuverteA(isi, null)).isTrue();
  }

  @Test
  void redefinirGardeLEnseignementDuMemeEcEtSonType() {
    MaquetteUE maquette = maquette(ing3, List.of(isi), List.of(enseignement(algo, 3, 40, 60)));
    Enseignement avant = maquette.getEnseignements().get(0);
    TypeEvaluation ccAvant = avant.getTypesEvaluation().get(0);

    maquette.definir(ue, ing3, semestre, true, List.of(isi), List.of(),
        List.of(enseignement(algo, 4, 30, 70), enseignement(bd, 2, 50, 50)));

    assertThat(maquette.getEnseignements()).hasSize(2).first().isSameAs(avant);
    assertThat(avant.getCredits()).isEqualTo(4);
    assertThat(avant.getTypesEvaluation().get(0)).isSameAs(ccAvant);
    assertThat(ccAvant.getPourcentage()).isEqualByComparingTo("30");
    assertThat(maquette.getCredits()).isEqualTo(6);
  }

  @Test
  void uneAnneeClotureeNeChangePlus() {
    MaquetteUE maquette = maquette(ing3, List.of(isi), List.of(enseignement(algo, 3, 40, 60)));
    annee.ouvrir();
    annee.cloturer();

    assertThatThrownBy(() -> maquette.definir(ue, ing3, semestre, true, List.of(isi), List.of(),
        List.of(enseignement(algo, 6, 40, 60))))
        .extracting("code").isEqualTo(AnneeAcademique.ANNEE_NON_MODIFIABLE);
  }

  private MaquetteUE maquette(Niveau niveau, List<Filiere> filieres,
      List<DefinitionEnseignement> enseignements) {
    return new MaquetteUE(ue, niveau, semestre, true, filieres, List.of(), enseignements);
  }

  private static DefinitionEnseignement enseignement(EC ec, int credits, int cc, int sn) {
    return new DefinitionEnseignement(ec, credits, List.of(
        type(NatureEvaluation.CC, "Contrôle continu", cc),
        type(NatureEvaluation.SN, "Examen", sn)));
  }

  private static DefinitionTypeEvaluation type(NatureEvaluation nature, String libelle, int pct) {
    return new DefinitionTypeEvaluation(nature, libelle, BigDecimal.valueOf(pct));
  }
}
