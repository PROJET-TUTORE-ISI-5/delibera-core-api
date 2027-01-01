package com.delibera.securite.service;

import com.delibera.securite.config.SecuriteProprietes;
import java.time.Duration;
import java.util.List;

/** Réglages de la SPEC, pour les tests unitaires du module. */
final class ProprietesDeTest {

  static final SecuriteProprietes SECURITE = new SecuriteProprietes(
      "secret-reserve-aux-tests-automatises-0123456789", Duration.ofMinutes(15),
      Duration.ofMinutes(30), Duration.ofHours(12), Duration.ofSeconds(10),
      Duration.ofMinutes(5), 5, Duration.ofMinutes(15), List.of("http://localhost:5173"),
      "http://localhost:5173/", "", "", "/app", "Africa/Douala",
      new SecuriteProprietes.MotDePasse(10, 64, true, true, true));

  /** Les mêmes réglages, avec la console de la plateforme à cette adresse (décision 0054). */
  static SecuriteProprietes avecConsole(String urlConsole) {
    SecuriteProprietes p = SECURITE;
    return new SecuriteProprietes(p.jwtSecret(), p.dureeJetonAcces(), p.inactiviteMax(),
        p.dureeMaxSession(), p.delaiRenouvellementConcurrent(), p.dureeJetonEtape(),
        p.maxEchecs(), p.dureeVerrouillage(), p.originesAutorisees(), p.urlClient(),
        p.urlClientEcole(), urlConsole, p.prefixeApplication(), p.fuseauHorairePlateforme(),
        p.motDePasse());
  }

  private ProprietesDeTest() {}
}
