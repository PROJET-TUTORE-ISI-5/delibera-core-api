package com.delibera.documents.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Formats des modèles de documents : dates enregistrées en UTC, affichées dans le fuseau de
 * l'école ; notes à deux décimales avec une virgule.
 */
public final class FormatsDocument {

  private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final DateTimeFormatter HEURE =
      DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH'h'mm");

  private final ZoneId zone;

  FormatsDocument(ZoneId zone) {
    this.zone = zone;
  }

  public String heure(LocalDateTime utc) {
    return utc == null ? "—" : local(utc).format(HEURE);
  }

  public String jour(LocalDateTime utc) {
    return utc == null ? "—" : local(utc).format(JOUR);
  }

  public String date(LocalDate date) {
    return date == null ? "—" : date.format(JOUR);
  }

  public String note(BigDecimal valeur) {
    return valeur == null ? "—"
        : valeur.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
  }

  /** Empreinte abrégée : les 16 premiers caractères, par groupes de 4. */
  public String abrege(String empreinte) {
    String debut = empreinte.substring(0, Math.min(16, empreinte.length()));
    return String.join(" ", debut.split("(?<=\\G.{4})"));
  }

  private LocalDateTime local(LocalDateTime utc) {
    return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDateTime();
  }
}
