package com.delibera.ecole.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class EcoleTest {

  private static Ecole nouvelleEcole() {
    return new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1));
  }

  @Test
  void uneNouvelleEcoleEstActive() {
    Ecole ecole = nouvelleEcole();

    assertThat(ecole.getStatut()).isEqualTo(StatutEcole.ACTIVE);
    assertThat(ecole.estActive()).isTrue();
    assertThat(ecole.getCode()).isEqualTo("SJI");
    assertThat(ecole.getFuseauHoraire()).isEqualTo("Africa/Douala");
    assertThat(ecole.isDoubleAuthentification()).isFalse();
  }

  @Test
  void suspendreAvecUnMotifFermeLEcole() {
    Ecole ecole = nouvelleEcole();

    ecole.suspendre("Fin du contrat");

    assertThat(ecole.getStatut()).isEqualTo(StatutEcole.SUSPENDUE);
    assertThat(ecole.estActive()).isFalse();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   ", "\t"})
  void suspendreSansMotifEstRefuse(String motif) {
    Ecole ecole = nouvelleEcole();

    assertThatThrownBy(() -> ecole.suspendre(motif))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", "MOTIF_OBLIGATOIRE");
    assertThat(ecole.estActive()).isTrue();
  }

  @Test
  void activerRouvreUneEcoleSuspendue() {
    Ecole ecole = nouvelleEcole();
    ecole.suspendre("Impayé");

    ecole.activer();

    assertThat(ecole.estActive()).isTrue();
  }

  @Test
  void unFuseauHoraireInconnuEstRefuse() {
    assertThatThrownBy(() -> new Ecole("SJM", "Saint-Jean Management", "SJM", "Afrique/Douala",
        false, LocalDate.of(2026, 9, 1)))
        .isInstanceOfSatisfying(RegleMetierException.class,
            e -> assertThat(e.getCode()).isEqualTo("FUSEAU_HORAIRE_INVALIDE"));
  }
}
