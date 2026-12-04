package com.delibera.notification.domaine;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class CourrielTest {

  private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 4, 10, 0);
  private static final List<Duration> DELAIS =
      List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15));

  private static Courriel nouveau() {
    return new Courriel(TypeCourriel.ACTIVATION, "paul@sji.cm", "chiffre", 7L, T0);
  }

  @Test
  void unNouveauCourrielEstDuImmediatement() {
    Courriel courriel = nouveau();

    assertThat(courriel.getStatut()).isEqualTo(StatutCourriel.EN_ATTENTE);
    assertThat(courriel.getProchaineTentative()).isEqualTo(T0);
    assertThat(courriel.getNbTentatives()).isZero();
  }

  @Test
  void lEnvoiReussiEffaceLesVariables() {
    Courriel courriel = nouveau();

    courriel.marquerEnvoye(T0);

    assertThat(courriel.getStatut()).isEqualTo(StatutCourriel.ENVOYE);
    assertThat(courriel.getEnvoyeLe()).isEqualTo(T0);
    assertThat(courriel.getVariablesChiffrees()).isNull();
    assertThat(courriel.getProchaineTentative()).isNull();
    assertThat(courriel.getNbTentatives()).isEqualTo(1);
  }

  @Test
  void lesNouvellesTentativesSuiventLesDelaisPuisLeCourrielEstAbandonne() {
    Courriel courriel = nouveau();

    assertThat(courriel.enregistrerEchec(T0, "MailSendException", DELAIS)).isFalse();
    assertThat(courriel.getProchaineTentative()).isEqualTo(T0.plusMinutes(1));
    assertThat(courriel.enregistrerEchec(T0, "MailSendException", DELAIS)).isFalse();
    assertThat(courriel.getProchaineTentative()).isEqualTo(T0.plusMinutes(5));
    assertThat(courriel.enregistrerEchec(T0, "MailSendException", DELAIS)).isFalse();
    assertThat(courriel.getProchaineTentative()).isEqualTo(T0.plusMinutes(15));
    assertThat(courriel.getVariablesChiffrees()).isEqualTo("chiffre");

    assertThat(courriel.enregistrerEchec(T0, "MailSendException", DELAIS)).isTrue();

    assertThat(courriel.getStatut()).isEqualTo(StatutCourriel.ABANDONNE);
    assertThat(courriel.getNbTentatives()).isEqualTo(4);
    assertThat(courriel.getVariablesChiffrees()).isNull();
    assertThat(courriel.getProchaineTentative()).isNull();
    assertThat(courriel.getDerniereErreur()).isEqualTo("MailSendException");
  }
}
