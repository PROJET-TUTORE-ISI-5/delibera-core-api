package com.delibera.securite.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Origines du client web : exactes, ou motif des adresses des écoles (décision 0053). */
class OriginesAutoriseesTest {

  private static final List<String> MOTIFS =
      List.of("https://delibera.space", "https://*.delibera.space");

  @Test
  void laRacineEtLesAdressesDesEcolesSontAutorisees() {
    assertThat(OriginesAutorisees.autorisee(MOTIFS, "https://delibera.space")).isTrue();
    assertThat(OriginesAutorisees.autorisee(MOTIFS, "https://sji.delibera.space")).isTrue();
    assertThat(OriginesAutorisees.autorisee(MOTIFS, "https://sji-dla.delibera.space")).isTrue();
  }

  @Test
  void uneAutreOrigineOuLeHttpSontRefuses() {
    assertThat(OriginesAutorisees.autorisee(MOTIFS, "http://sji.delibera.space")).isFalse();
    assertThat(OriginesAutorisees.autorisee(MOTIFS, "https://delibera.space.evil.test"))
        .isFalse();
    assertThat(OriginesAutorisees.autorisee(MOTIFS, "https://evil-delibera.space")).isFalse();
    assertThat(OriginesAutorisees.autorisee(MOTIFS, null)).isFalse();
    assertThat(OriginesAutorisees.autorisee(List.of(), "https://delibera.space")).isFalse();
    // Une origine exacte reste exacte, comme avant
    assertThat(OriginesAutorisees.autorisee(List.of("http://15.188.107.127"),
        "http://15.188.107.127")).isTrue();
  }
}
