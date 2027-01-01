package com.delibera.ecole.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import org.junit.jupiter.api.Test;

/** Code d'une école, qui donne l'adresse de son espace web (décision 0053). */
class CodesEcoleTest {

  @Test
  void unCodeDeLettresChiffresEtTiretsSertDAdresseEnMinuscules() {
    assertThat(CodesEcole.utilisableEnAdresse("SJI")).isTrue();
    assertThat(CodesEcole.utilisableEnAdresse("SJI-DLA2")).isTrue();
    assertThat(CodesEcole.sousDomaine("SJI-DLA2")).isEqualTo("sji-dla2");
    assertThat(CodesEcole.normaliser("  sji-dla ")).isEqualTo("SJI-DLA");
  }

  @Test
  void unAncienCodeAvecSouligneTiretAuBordOuReserveNeSertPasDAdresse() {
    assertThat(CodesEcole.utilisableEnAdresse("SJI_DLA")).isFalse();
    assertThat(CodesEcole.utilisableEnAdresse("-SJI")).isFalse();
    assertThat(CodesEcole.utilisableEnAdresse("SJI-")).isFalse();
    assertThat(CodesEcole.utilisableEnAdresse("S")).isFalse();
    assertThat(CodesEcole.utilisableEnAdresse("A".repeat(21))).isFalse();
    assertThat(CodesEcole.utilisableEnAdresse("api")).isFalse();
    assertThat(CodesEcole.utilisableEnAdresse("WWW")).isFalse();
    assertThat(CodesEcole.utilisableEnAdresse(null)).isFalse();
  }

  @Test
  void unNouveauCodeInvalideOuReserveEstRefuse() {
    assertThatThrownBy(() -> CodesEcole.exigerUtilisable("SJI_DLA"))
        .isInstanceOf(RegleMetierException.class).hasFieldOrPropertyWithValue("code",
            "CODE_ECOLE_INVALIDE");
    assertThatThrownBy(() -> CodesEcole.exigerUtilisable("ADMIN"))
        .isInstanceOf(RegleMetierException.class).hasFieldOrPropertyWithValue("code",
            "CODE_ECOLE_RESERVE");
    CodesEcole.exigerUtilisable("SJI");
  }
}
