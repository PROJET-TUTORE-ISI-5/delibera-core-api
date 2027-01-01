package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.delibera.securite.config.SecuriteProprietes;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Liens des courriels : adresse générale, ou adresse de l'école (décision 0053). */
class LiensClientTest {

  private static SecuriteProprietes proprietes(String urlClient, String modele, String prefixe) {
    return proprietes(urlClient, modele, "", prefixe);
  }

  private static SecuriteProprietes proprietes(String urlClient, String modele, String console,
      String prefixe) {
    return new SecuriteProprietes("secret-reserve-aux-tests-automatises-0123456789",
        Duration.ofMinutes(15), Duration.ofMinutes(30), Duration.ofHours(12),
        Duration.ofSeconds(10), Duration.ofMinutes(5), 5, Duration.ofMinutes(15), List.of(),
        urlClient, modele, console, prefixe, "Africa/Douala",
        new SecuriteProprietes.MotDePasse(10, 64, true, true, true));
  }

  @Test
  void sansModeleDAdresseTousLesLiensVontVersLAdresseGenerale() {
    SecuriteProprietes p = proprietes("http://15.188.107.127/", "", "/app");
    assertThat(LiensClient.vers(p, "/activation?jeton=x"))
        .isEqualTo("http://15.188.107.127/app/activation?jeton=x");
    assertThat(LiensClient.versEcole(p, Optional.of("SJI"), "/invitation?jeton=y"))
        .isEqualTo("http://15.188.107.127/app/invitation?jeton=y");
    assertThat(LiensClient.adresseEcole(p, Optional.of("SJI"))).isEmpty();
  }

  @Test
  void avecUnModeleLeLienVaVersLAdresseDeLEcoleEnMinuscules() {
    SecuriteProprietes p = proprietes("https://delibera.space", "https://{code}.delibera.space/",
        "");
    assertThat(LiensClient.versEcole(p, Optional.of("SJI-DLA"), "/deliberations/4"))
        .isEqualTo("https://sji-dla.delibera.space/deliberations/4");
    assertThat(LiensClient.adresseEcole(p, Optional.of("SJI")))
        .contains("https://sji.delibera.space");
    // Sans école, ou pour un ancien code à corriger : l'adresse générale
    assertThat(LiensClient.versEcole(p, Optional.empty(), "/mot-de-passe-oublie"))
        .isEqualTo("https://delibera.space/mot-de-passe-oublie");
    assertThat(LiensClient.versEcole(p, Optional.of("SJI_DLA"), "/activation?jeton=z"))
        .isEqualTo("https://delibera.space/activation?jeton=z");
    assertThat(LiensClient.adresseEcole(p, Optional.of("SJI_DLA"))).isEmpty();
  }

  @Test
  void lesLiensDUnCompteDeLaPlateformeVontVersLaConsole() {
    SecuriteProprietes p = proprietes("https://delibera.space", "https://{code}.delibera.space",
        "https://admin.delibera.space/", "/app");
    assertThat(LiensClient.pour(p, true, Optional.empty(), "/reinitialisation?jeton=a"))
        .isEqualTo("https://admin.delibera.space/app/reinitialisation?jeton=a");
    assertThat(LiensClient.pour(p, false, Optional.of("SJI"), "/activation?jeton=b"))
        .isEqualTo("https://sji.delibera.space/app/activation?jeton=b");
    assertThat(LiensClient.pour(p, false, Optional.empty(), "/mot-de-passe-oublie"))
        .isEqualTo("https://delibera.space/app/mot-de-passe-oublie");
    // Sans console configurée : l'adresse générale
    SecuriteProprietes sans = proprietes("https://delibera.space", "", "/app");
    assertThat(LiensClient.pour(sans, true, Optional.empty(), "/mot-de-passe-oublie"))
        .isEqualTo("https://delibera.space/app/mot-de-passe-oublie");
  }
}
