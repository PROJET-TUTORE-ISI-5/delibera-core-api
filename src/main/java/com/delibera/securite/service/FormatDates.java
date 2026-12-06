package com.delibera.securite.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Dates des courriels, comme sur les maquettes : « 4 décembre 2026 à 10 h 27 », « 1er décembre »,
 * « 10 h 42 ». Les dates en base sont en UTC ; elles s'affichent dans le fuseau de l'école.
 */
final class FormatDates {

  private static final Locale FRANCAIS = Locale.FRENCH;

  private FormatDates() {}

  /** Date et heure, par exemple « 4 décembre 2026 à 10 h 27 ». */
  static String dateHeure(LocalDateTime utc, ZoneId zone) {
    ZonedDateTime locale = enZone(utc, zone);
    int jour = locale.getDayOfMonth();
    return (jour == 1 ? "1er" : String.valueOf(jour)) + " "
        + locale.getMonth().getDisplayName(TextStyle.FULL, FRANCAIS) + " " + locale.getYear()
        + " à " + heure(utc, zone);
  }

  /** Heure seule, par exemple « 9 h 05 ». */
  static String heure(LocalDateTime utc, ZoneId zone) {
    ZonedDateTime locale = enZone(utc, zone);
    return locale.getHour() + " h " + String.format("%02d", locale.getMinute());
  }

  private static ZonedDateTime enZone(LocalDateTime utc, ZoneId zone) {
    return utc.atZone(ZoneOffset.UTC).withZoneSameInstant(zone);
  }
}
