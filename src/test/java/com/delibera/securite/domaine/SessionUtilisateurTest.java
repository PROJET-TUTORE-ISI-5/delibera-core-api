package com.delibera.securite.domaine;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class SessionUtilisateurTest {

  private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 5, 8, 0);
  private static final Duration INACTIVITE = Duration.ofMinutes(30);
  private static final Duration DUREE_MAX = Duration.ofHours(12);
  private final Utilisateur paul = new Utilisateur("paul@sji.cm", "Paul", "Mbida", 7L);

  private SessionUtilisateur session() {
    return new SessionUtilisateur(paul, "a".repeat(64), T0, "41.202.1.1", "Firefox · Windows");
  }

  @Test
  void laSessionSeFermeApresTrenteMinutesDInactivite() {
    SessionUtilisateur session = session();

    assertThat(session.estActive(T0.plusMinutes(29), INACTIVITE, DUREE_MAX)).isTrue();
    assertThat(session.estActive(T0.plusMinutes(30), INACTIVITE, DUREE_MAX)).isFalse();

    session.enregistrerActivite(T0.plusMinutes(20));
    assertThat(session.estActive(T0.plusMinutes(49), INACTIVITE, DUREE_MAX)).isTrue();
  }

  @Test
  void laSessionNeDurePasPlusDeDouzeHeures() {
    SessionUtilisateur session = session();

    session.enregistrerActivite(T0.plusHours(11).plusMinutes(50));

    assertThat(session.estActive(T0.plusHours(11).plusMinutes(59), INACTIVITE, DUREE_MAX))
        .isTrue();
    assertThat(session.estActive(T0.plusHours(12), INACTIVITE, DUREE_MAX)).isFalse();
    assertThat(session.finAuPlusTard(DUREE_MAX)).isEqualTo(T0.plusHours(12));
  }

  @Test
  void uneSessionRevoqueeNEstPlusActive() {
    SessionUtilisateur session = session();

    session.revoquer();

    assertThat(session.estActive(T0, INACTIVITE, DUREE_MAX)).isFalse();
  }

  @Test
  void leRenouvellementGardeLEmpreintePrecedente() {
    SessionUtilisateur session = session();

    session.renouveler("b".repeat(64), T0.plusMinutes(10));

    assertThat(session.getEmpreinteJetonRenouvellement()).isEqualTo("b".repeat(64));
    assertThat(session.getEmpreinteJetonPrecedent()).isEqualTo("a".repeat(64));
    assertThat(session.getRenouveleeLe()).isEqualTo(T0.plusMinutes(10));
    assertThat(session.getDerniereActivite()).isEqualTo(T0.plusMinutes(10));
  }

  @Test
  void leJetonPrecedentPresenteApresDixSecondesEstUnReemploi() {
    SessionUtilisateur session = session();
    session.renouveler("b".repeat(64), T0);
    Duration delai = Duration.ofSeconds(10);

    assertThat(session.estReemploiTardif("a".repeat(64), T0.plusSeconds(9), delai)).isFalse();
    assertThat(session.estReemploiTardif("a".repeat(64), T0.plusSeconds(10), delai)).isTrue();
    assertThat(session.estReemploiTardif("c".repeat(64), T0.plusMinutes(1), delai)).isFalse();
  }

  @Test
  void lAppareilEstTronqueA255Caracteres() {
    SessionUtilisateur session =
        new SessionUtilisateur(paul, "a".repeat(64), T0, null, "x".repeat(400));

    assertThat(session.getAppareil()).hasSize(255);
  }
}
