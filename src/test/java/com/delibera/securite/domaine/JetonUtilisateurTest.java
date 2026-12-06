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
  void unJetonDEtapePorteSonEtape() {
    JetonUtilisateur etape = JetonUtilisateur.etape(paul, EtapeConnexion.CODE_TOTP,
        "b".repeat(64), T0.plusMinutes(5));

    assertThat(etape.getType()).isEqualTo(TypeJeton.ETAPE_CONNEXION);
    assertThat(etape.getEtape()).isEqualTo(EtapeConnexion.CODE_TOTP);
    assertThat(jeton().getEtape()).isNull();
    assertThatThrownBy(() -> new JetonUtilisateur(paul, TypeJeton.ETAPE_CONNEXION,
        "c".repeat(64), T0)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void unJetonRevoqueNEstPlusValide() {
    JetonUtilisateur jeton = jeton();

    jeton.revoquer();

    assertThat(jeton.estValide(T0)).isFalse();
  }
}
