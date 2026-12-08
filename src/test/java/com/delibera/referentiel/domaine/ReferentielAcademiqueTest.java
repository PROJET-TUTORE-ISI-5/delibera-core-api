package com.delibera.referentiel.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Années, filières et classes (SPEC de M3, sections 5, 6 et 11). */
class ReferentielAcademiqueTest {

  private static final LocalDate DEBUT = LocalDate.of(2026, 10, 1);
  private static final LocalDate FIN = LocalDate.of(2027, 7, 31);

  @Test
  void lAnneeSuitSonCycleDeVie() {
    AnneeAcademique annee = new AnneeAcademique("2026-2027", DEBUT, FIN);
    assertThat(annee.getStatut()).isEqualTo(StatutAnnee.EN_PREPARATION);

    assertThatThrownBy(annee::cloturer)
        .extracting("code").isEqualTo(AnneeAcademique.TRANSITION_ANNEE_INVALIDE);
    annee.ouvrir();
    annee.cloturer();
    annee.archiver();

    assertThat(annee.getStatut()).isEqualTo(StatutAnnee.ARCHIVEE);
    assertThat(annee.estModifiable()).isFalse();
    assertThatThrownBy(annee::ouvrir)
        .extracting("code").isEqualTo(AnneeAcademique.TRANSITION_ANNEE_INVALIDE);
  }

  @Test
  void lesDatesDeLAnneeSontOrdonnees() {
    assertThatThrownBy(() -> new AnneeAcademique("X", FIN, DEBUT))
        .extracting("code").isEqualTo(AnneeAcademique.DATES_INVALIDES);
  }

  @Test
  void uneFiliereNeCouvrePasUnNiveauDUnAutreCycle() {
    Cycle licence = new Cycle("LIC", "Licence");
    Cycle ingenieur = new Cycle("ING", "Ingénieur");
    Niveau l3 = new Niveau("L3", 3, "Licence 3", true, licence);

    assertThatThrownBy(() -> new Filiere("ISI", "ISI", ingenieur, List.of(l3)))
        .extracting("code").isEqualTo(Filiere.NIVEAU_HORS_CYCLE);
    assertThatThrownBy(() -> new Filiere("ISI", "ISI", ingenieur, List.of()))
        .extracting("code").isEqualTo(Filiere.NIVEAUX_OBLIGATOIRES);
  }

  @Test
  void uneClasseRespecteLaFiliereEtLaSpecialite() {
    Cycle ingenieur = new Cycle("ING", "Ingénieur");
    Niveau ing1 = new Niveau("ING1", 1, "Ing 1", false, ingenieur);
    Niveau ing3 = new Niveau("ING3", 3, "Ing 3", false, ingenieur);
    Filiere tc = new Filiere("TC", "Tronc commun", ingenieur, List.of(ing1));
    Filiere isi = new Filiere("ISI", "ISI", ingenieur, List.of(ing3));
    Specialite gl = new Specialite("ISI-GL", "Génie logiciel", isi);
    AnneeAcademique annee = new AnneeAcademique("2026-2027", DEBUT, FIN);

    assertThat(new Classe(annee, "Ing 3 GL", ing3, isi, gl).getSpecialite()).isSameAs(gl);
    assertThatThrownBy(() -> new Classe(annee, "Ing 1 ISI", ing1, isi, null))
        .extracting("code").isEqualTo(Classe.FILIERE_NE_COUVRE_PAS_NIVEAU);
    assertThatThrownBy(() -> new Classe(annee, "Ing 1 GL", ing1, tc, gl))
        .extracting("code").isEqualTo(Classe.SPECIALITE_HORS_FILIERE);
  }
}
