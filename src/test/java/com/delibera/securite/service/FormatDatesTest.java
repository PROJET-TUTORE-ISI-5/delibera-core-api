package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class FormatDatesTest {

  private static final ZoneId DOUALA = ZoneId.of("Africa/Douala");

  @Test
  void lesDatesSontCellesDesMaquettesDansLeFuseauDeLEcole() {
    // 9 h 27 UTC = 10 h 27 à Douala.
    LocalDateTime utc = LocalDateTime.of(2026, 12, 4, 9, 27);

    assertThat(FormatDates.dateHeure(utc, DOUALA)).isEqualTo("4 décembre 2026 à 10 h 27");
    assertThat(FormatDates.heure(utc.plusMinutes(15), DOUALA)).isEqualTo("10 h 42");
  }

  @Test
  void lePremierDuMoisSEcrit1er() {
    assertThat(FormatDates.dateHeure(LocalDateTime.of(2026, 12, 1, 8, 5), DOUALA))
        .isEqualTo("1er décembre 2026 à 9 h 05");
  }
}
