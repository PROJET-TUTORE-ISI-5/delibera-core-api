package com.delibera.securite.service;

import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Codes à usage unique selon la RFC 6238 (TOTP) : HMAC-SHA1, pas de 30 s, 6 chiffres. C'est le
 * réglage que lisent toutes les applications d'authentification courantes.
 *
 * <p>Un décalage d'un pas avant ou après est toléré, pour les horloges de téléphone imprécises.
 */
public final class Totp {

  private static final int PAS_SECONDES = 30;
  private static final int CHIFFRES = 6;
  private static final int MODULO = 1_000_000;
  private static final int TOLERANCE_PAS = 1;
  private static final String ALPHABET_BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  private static final SecureRandom ALEA = new SecureRandom();

  private Totp() {}

  /** Nouveau secret de 160 bits, en base32 (32 caractères), à chiffrer avant d'être stocké. */
  public static String nouveauSecret() {
    byte[] octets = new byte[20];
    ALEA.nextBytes(octets);
    return base32(octets);
  }

  /** Vérifie un code, avec un pas de tolérance de part et d'autre. */
  public static boolean verifier(String secretBase32, String code, Instant maintenant) {
    if (code == null || !code.strip().matches("\\d{" + CHIFFRES + "}")) {
      return false;
    }
    byte[] cle = depuisBase32(secretBase32);
    long pas = maintenant.getEpochSecond() / PAS_SECONDES;
    byte[] attendu = code.strip().getBytes(StandardCharsets.US_ASCII);
    boolean valide = false;
    for (long ecart = -TOLERANCE_PAS; ecart <= TOLERANCE_PAS; ecart++) {
      byte[] calcule = formater(calculer(cle, pas + ecart)).getBytes(StandardCharsets.US_ASCII);
      // Comparaison en temps constant, sans sortir de la boucle au premier code juste.
      valide |= MessageDigest.isEqual(attendu, calcule);
    }
    return valide;
  }

  /** Code attendu à l'instant donné (pour les tests). */
  static String code(String secretBase32, Instant instant) {
    return formater(calculer(depuisBase32(secretBase32), instant.getEpochSecond() / PAS_SECONDES));
  }

  /**
   * URI {@code otpauth://} que le client transforme en QR code.
   *
   * @param emetteur nom affiché dans l'application, par exemple « Délibéra »
   * @param compte adresse e-mail du compte
   */
  public static String uri(String emetteur, String compte, String secretBase32) {
    String libelle = encoder(emetteur) + ":" + encoder(compte);
    return "otpauth://totp/" + libelle + "?secret=" + secretBase32 + "&issuer="
        + encoder(emetteur) + "&algorithm=SHA1&digits=" + CHIFFRES + "&period=" + PAS_SECONDES;
  }

  /** Calcul HOTP (RFC 4226) pour un compteur donné. */
  static int calculer(byte[] cle, long compteur) {
    try {
      Mac mac = Mac.getInstance("HmacSHA1");
      mac.init(new SecretKeySpec(cle, "HmacSHA1"));
      byte[] hmac = mac.doFinal(ByteBuffer.allocate(8).putLong(compteur).array());
      int decalage = hmac[hmac.length - 1] & 0x0f;
      int binaire = ((hmac[decalage] & 0x7f) << 24)
          | ((hmac[decalage + 1] & 0xff) << 16)
          | ((hmac[decalage + 2] & 0xff) << 8)
          | (hmac[decalage + 3] & 0xff);
      return binaire % MODULO;
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("HmacSHA1 indisponible", e);
    }
  }

  private static String formater(int code) {
    return String.format("%0" + CHIFFRES + "d", code);
  }

  private static String encoder(String texte) {
    return URLEncoder.encode(texte, StandardCharsets.UTF_8).replace("+", "%20");
  }

  static String base32(byte[] octets) {
    StringBuilder resultat = new StringBuilder();
    int tampon = 0;
    int bits = 0;
    for (byte octet : octets) {
      tampon = (tampon << 8) | (octet & 0xff);
      bits += 8;
      while (bits >= 5) {
        resultat.append(ALPHABET_BASE32.charAt((tampon >> (bits - 5)) & 0x1f));
        bits -= 5;
      }
    }
    if (bits > 0) {
      resultat.append(ALPHABET_BASE32.charAt((tampon << (5 - bits)) & 0x1f));
    }
    return resultat.toString();
  }

  static byte[] depuisBase32(String texte) {
    String nettoye = texte.replace("=", "").replace(" ", "").toUpperCase();
    ByteBuffer resultat = ByteBuffer.allocate(nettoye.length() * 5 / 8);
    int tampon = 0;
    int bits = 0;
    for (char caractere : nettoye.toCharArray()) {
      int valeur = ALPHABET_BASE32.indexOf(caractere);
      if (valeur < 0) {
        throw new IllegalArgumentException("Caractère base32 invalide");
      }
      tampon = (tampon << 5) | valeur;
      bits += 5;
      if (bits >= 8) {
        resultat.put((byte) (tampon >> (bits - 8)));
        bits -= 8;
      }
    }
    return resultat.array();
  }
}
