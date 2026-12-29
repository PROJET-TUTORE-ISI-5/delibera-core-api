package com.delibera.portail.service;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * Codes d'activation : 8 caractères sans ambiguïté de lecture (ni 0/O, ni 1/I/L), affichés
 * {@code ABCD-EFGH}. La saisie ignore la casse, les espaces et les tirets.
 */
final class CodesAcces {

  private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
  private static final int LONGUEUR = 8;
  private static final SecureRandom ALEA = new SecureRandom();

  private CodesAcces() {}

  static String nouveau() {
    StringBuilder code = new StringBuilder(LONGUEUR + 1);
    for (int i = 0; i < LONGUEUR; i++) {
      if (i == LONGUEUR / 2) {
        code.append('-');
      }
      code.append(ALPHABET.charAt(ALEA.nextInt(ALPHABET.length())));
    }
    return code.toString();
  }

  /** Forme comparée : majuscules, sans séparateur. */
  static String normaliser(String saisi) {
    return saisi == null ? "" : saisi.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
  }
}
