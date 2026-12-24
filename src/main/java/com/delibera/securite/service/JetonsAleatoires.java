package com.delibera.securite.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Jetons opaques (étape, renouvellement, activation, réinitialisation) : 256 bits d'aléa, et leur
 * empreinte SHA-256, seule stockée en base.
 */
public final class JetonsAleatoires {

  private static final SecureRandom ALEA = new SecureRandom();

  private JetonsAleatoires() {}

  /** Nouveau jeton de 256 bits, en base64 sans remplissage, utilisable dans une URL. */
  public static String nouveau() {
    byte[] octets = new byte[32];
    ALEA.nextBytes(octets);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
  }

  /** Code de connexion à 6 chiffres, zéros de tête compris (décision 0038). */
  public static String codeChiffres() {
    return String.format("%06d", ALEA.nextInt(1_000_000));
  }

  /** Empreinte SHA-256 du jeton, en hexadécimal minuscule (64 caractères). */
  public static String empreinte(String jeton) {
    try {
      byte[] condense = MessageDigest.getInstance("SHA-256")
          .digest(jeton.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(condense);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 indisponible", e);
    }
  }
}
