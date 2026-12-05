package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class JetonsAleatoiresTest {

  @Test
  void unJetonFait256BitsEtNeSeRepetePas() {
    String jeton = JetonsAleatoires.nouveau();

    assertThat(jeton).hasSize(43).matches("[A-Za-z0-9_-]+");
    assertThat(JetonsAleatoires.nouveau()).isNotEqualTo(jeton);
  }

  @Test
  void lEmpreinteEstLeSha256Hexadecimal() {
    assertThat(JetonsAleatoires.empreinte("abc"))
        .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
  }
}
