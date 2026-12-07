package com.delibera.securite.service;

import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.securite.config.SecuriteProprietes;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Fuseau d'un compte : celui de son école, ou celui de la plateforme pour un compte sans école.
 * Les affectations de rôle se comparent au jour de ce fuseau.
 */
final class FuseauEcole {

  private FuseauEcole() {}

  static ZoneId zone(EcoleService ecoles, SecuriteProprietes proprietes, Long ecoleId) {
    return ZoneId.of(ecoles.infos(ecoleId).map(InfosEcole::fuseauHoraire)
        .orElse(proprietes.fuseauHorairePlateforme()));
  }

  static LocalDate jour(EcoleService ecoles, SecuriteProprietes proprietes, Long ecoleId,
      Instant instant) {
    return LocalDate.ofInstant(instant, zone(ecoles, proprietes, ecoleId));
  }
}
