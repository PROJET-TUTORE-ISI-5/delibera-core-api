package com.delibera.securite.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class JetonUtilisateurTest {

  private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 5, 10, 0);
  private final Utilisateur paul = new Utilisateur("paul@sji.cm", "Paul", "Mbida", 7L);

  private JetonUtilisateur jeton() {
    return new JetonUtilisateur(paul, TypeJeton.REINITIALISATION, "a".repeat(64),
        T0.plus(TypeJeton.REINITIALISATION.validiteParDefaut()));
  }

  @Test
  void lesDureesParDefautSontCellesDeLaSpec() {
    assertThat(TypeJeton.ACTIVATION.validiteParDefaut()).isEqualTo(Duration.ofHours(72));
    assertThat(TypeJeton.REINITIALISATION.validiteParDefaut()).isEqualTo(Duration.ofMinutes(30));
    assertThat(TypeJeton.ETAPE_CONNEXION.validiteParDefaut()).isEqualTo(Duration.ofMinutes(5));
  }

  @Test
  void unJetonEstValideJusquASonExpiration() {
    JetonUtilisateur jeton = jeton();

    assertThat(jeton.estValide(T0.plusMinutes(29))).isTrue();
    assertThat(jeton.estValide(T0.plusMinutes(30))).isFalse();
  }

  @Test
  void unJetonNeSertQuUneFois() {
    JetonUtilisateur jeton = jeton();

    jeton.consommer();

    assertThat(jeton.estValide(T0)).isFalse();
    assertThatThrownBy(jeton::consommer).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void unJetonRevoqueNEstPlusValide() {
    JetonUtilisateur jeton = jeton();

    jeton.revoquer();

    assertThat(jeton.estValide(T0)).isFalse();
  }
}
