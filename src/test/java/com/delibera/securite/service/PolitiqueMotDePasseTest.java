package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.securite.domaine.Utilisateur;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class PolitiqueMotDePasseTest {

  private final BCryptPasswordEncoder encodeur = new BCryptPasswordEncoder(4);
  private final PolitiqueMotDePasse politique =
      new PolitiqueMotDePasse(ProprietesDeTest.SECURITE, encodeur);
  private final Utilisateur paul = new Utilisateur("p.mbida@sji.test", "Paul", "Mbida", 7L);

  @Test
  void dixCaracteresAvecMajusculeMinusculeEtChiffreSontAcceptes() {
    assertThat(politique.verifier("Kilimandj4", paul)).isEmpty();
  }

  @Test
  void chaqueRegleNonRespecteeEstListee() {
    assertThat(politique.verifier("kilimandj", paul))
        .containsExactly("LONGUEUR_MIN", "MAJUSCULE", "CHIFFRE");
    assertThat(politique.verifier("KILIMANDJARO", paul))
        .containsExactly("MINUSCULE", "CHIFFRE");
  }

  @Test
  void auDelaDe64CaracteresOuDe72OctetsCEstTropLong() {
    assertThat(politique.verifier("Aa1" + "x".repeat(62), paul)).containsExactly("LONGUEUR_MAX");
    // 40 « é » font 80 octets en UTF-8, pour 43 caractères.
    assertThat(politique.verifier("Aa1" + "é".repeat(40), paul)).containsExactly("LONGUEUR_MAX");
  }

  @Test
  void leMotDePasseActuelEstInterdit() {
    paul.changerMotDePasse(encodeur.encode("Kilimandj4"), LocalDateTime.now());

    assertThat(politique.verifier("Kilimandj4", paul)).containsExactly("IDENTIQUE_ACTUEL");
  }

  @Test
  void leNomLePrenomEtLesMorceauxDeLEmailSontInterdits() {
    assertThat(politique.verifier("Mbida2026Xy", paul)).containsExactly("CONTIENT_IDENTITE");
    assertThat(politique.verifier("Pmbida2026A", paul)).containsExactly("CONTIENT_IDENTITE");
    assertThat(politique.verifier("XyPAUL2026z", paul)).containsExactly("CONTIENT_IDENTITE");
    // « p » et « sji » ne comptent pas : moins de 3 caractères, ou hors de la partie locale.
    assertThat(politique.verifier("Psji2026Kil", paul)).isEmpty();
  }

  @Test
  void lesAccentsEtLaCasseNeProtegentPas() {
    Utilisateur eloise = new Utilisateur("e.ndongo@sji.test", "Éloïse", "Ndongo", 7L);

    assertThat(politique.verifier("ELOISE2026x", eloise)).containsExactly("CONTIENT_IDENTITE");
  }

  @Test
  void exigerConformeLeveLaListeDesRegles() {
    assertThatThrownBy(() -> politique.exigerConforme("court", paul))
        .isInstanceOf(MotDePasseNonConformeException.class)
        .satisfies(e -> assertThat(((MotDePasseNonConformeException) e).getProprietes())
            .containsKey("reglesNonRespectees"));
  }
}
