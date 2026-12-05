package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TotpTest {

  /** Secret des vecteurs de test de la RFC 6238 (annexe B), en base32. */
  private static final String SECRET_RFC =
      Totp.base32("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

  @Test
  void lesCodesSontCeuxDeLaRfc6238() {
    // Vecteurs SHA-1 de l'annexe B, réduits à 6 chiffres.
    assertThat(Totp.code(SECRET_RFC, Instant.ofEpochSecond(59))).isEqualTo("287082");
    assertThat(Totp.code(SECRET_RFC, Instant.ofEpochSecond(1111111109))).isEqualTo("081804");
    assertThat(Totp.code(SECRET_RFC, Instant.ofEpochSecond(1234567890))).isEqualTo("005924");
    assertThat(Totp.code(SECRET_RFC, Instant.ofEpochSecond(2000000000))).isEqualTo("279037");
  }

  @Test
  void unPasDeDecalageEstTolere() {
    Instant t = Instant.ofEpochSecond(1234567890);
    String code = Totp.code(SECRET_RFC, t);

    assertThat(Totp.verifier(SECRET_RFC, code, t)).isTrue();
    assertThat(Totp.verifier(SECRET_RFC, code, t.plusSeconds(30))).isTrue();
    assertThat(Totp.verifier(SECRET_RFC, code, t.minusSeconds(30))).isTrue();
    assertThat(Totp.verifier(SECRET_RFC, code, t.plusSeconds(90))).isFalse();
  }

  @Test
  void unCodeMalFormeEstRefuse() {
    Instant t = Instant.ofEpochSecond(59);

    assertThat(Totp.verifier(SECRET_RFC, null, t)).isFalse();
    assertThat(Totp.verifier(SECRET_RFC, "28708", t)).isFalse();
    assertThat(Totp.verifier(SECRET_RFC, "abcdef", t)).isFalse();
    assertThat(Totp.verifier(SECRET_RFC, " 287082 ", t)).isTrue();
  }

  @Test
  void leBase32VaEtVient() {
    String secret = Totp.nouveauSecret();

    assertThat(secret).hasSize(32).matches("[A-Z2-7]+");
    assertThat(Totp.base32(Totp.depuisBase32(secret))).isEqualTo(secret);
  }

  @Test
  void lUriEstCelleDesApplicationsDAuthentification() {
    assertThat(Totp.uri("Délibéra (SJI)", "paul@sji.cm", "ABC"))
        .isEqualTo("otpauth://totp/D%C3%A9lib%C3%A9ra%20%28SJI%29:paul%40sji.cm?secret=ABC"
            + "&issuer=D%C3%A9lib%C3%A9ra%20%28SJI%29&algorithm=SHA1&digits=6&period=30");
  }
}
