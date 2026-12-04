package com.delibera.commun.chiffrement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class ChiffrementAesTest {

  private static final String CLE =
      Base64.getEncoder().encodeToString("cle-aes-256-reservee-aux-tests!!".getBytes());
  private static final String AUTRE_CLE =
      Base64.getEncoder().encodeToString("une-autre-cle-aes-256-de-test!!!".getBytes());

  private final ChiffrementAes chiffrement = new ChiffrementAes(new ChiffrementProprietes(CLE));

  @Test
  void dechiffrerRendLeTexteDOrigine() {
    String chiffre = chiffrement.chiffrer("{\"lien\":\"https://delibera/activation?jeton=abc\"}");

    assertThat(chiffre).doesNotContain("jeton").doesNotContain("abc");
    assertThat(chiffrement.dechiffrer(chiffre))
        .isEqualTo("{\"lien\":\"https://delibera/activation?jeton=abc\"}");
  }

  @Test
  void deuxChiffrementsDuMemeTexteDifferent() {
    assertThat(chiffrement.chiffrer("Éloïse")).isNotEqualTo(chiffrement.chiffrer("Éloïse"));
  }

  @Test
  void unTexteAltereEstRefuse() {
    byte[] octets = Base64.getDecoder().decode(chiffrement.chiffrer("secret"));
    octets[octets.length - 1] ^= 1;

    assertThatThrownBy(() -> chiffrement.dechiffrer(Base64.getEncoder().encodeToString(octets)))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void uneAutreCleNeDechiffrePas() {
    String chiffre = chiffrement.chiffrer("secret");
    ChiffrementAes autre = new ChiffrementAes(new ChiffrementProprietes(AUTRE_CLE));

    assertThatThrownBy(() -> autre.dechiffrer(chiffre)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void sansCleLeChiffrementEchoue() {
    ChiffrementAes sansCle = new ChiffrementAes(new ChiffrementProprietes(""));

    assertThatThrownBy(() -> sansCle.chiffrer("secret"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("DELIBERA_CLE_CHIFFREMENT");
  }

  @Test
  void uneCleDeMauvaiseTailleEstRefuseeAuDemarrage() {
    String cleCourte = Base64.getEncoder().encodeToString(new byte[16]);

    assertThatThrownBy(() -> new ChiffrementAes(new ChiffrementProprietes(cleCourte)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("32 octets");
  }
}
