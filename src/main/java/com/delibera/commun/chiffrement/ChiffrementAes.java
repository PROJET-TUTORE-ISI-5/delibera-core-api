package com.delibera.commun.chiffrement;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Chiffrement AES-256-GCM des données sensibles stockées en base : variables des courriels en
 * attente (M10), secrets TOTP (M1).
 *
 * <p>Format du texte chiffré : base64 de {@code IV (12 octets) || texte chiffré || étiquette (16
 * octets)}. Un IV aléatoire neuf est tiré à chaque chiffrement ; l'étiquette GCM détecte toute
 * altération.
 */
@Component
public class ChiffrementAes {

  private static final Logger LOG = LoggerFactory.getLogger(ChiffrementAes.class);
  private static final String TRANSFORMATION = "AES/GCM/NoPadding";
  private static final int TAILLE_CLE = 32;
  private static final int TAILLE_IV = 12;
  private static final int TAILLE_ETIQUETTE_BITS = 128;

  private final SecretKey cle;
  private final SecureRandom aleatoire = new SecureRandom();

  public ChiffrementAes(ChiffrementProprietes proprietes) {
    this.cle = lireCle(proprietes.cle());
    if (cle == null) {
      LOG.warn("DELIBERA_CLE_CHIFFREMENT absente : les courriels et les secrets TOTP ne pourront "
          + "pas être chiffrés.");
    }
  }

  /** Chiffre un texte UTF-8. */
  public String chiffrer(String texteClair) {
    try {
      byte[] iv = new byte[TAILLE_IV];
      aleatoire.nextBytes(iv);
      Cipher chiffre = Cipher.getInstance(TRANSFORMATION);
      chiffre.init(Cipher.ENCRYPT_MODE, cleObligatoire(), new GCMParameterSpec(TAILLE_ETIQUETTE_BITS, iv));
      byte[] chiffreOctets = chiffre.doFinal(texteClair.getBytes(StandardCharsets.UTF_8));
      return Base64.getEncoder().encodeToString(
          ByteBuffer.allocate(iv.length + chiffreOctets.length).put(iv).put(chiffreOctets).array());
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Chiffrement impossible", e);
    }
  }

  /**
   * Déchiffre un texte produit par {@link #chiffrer(String)}.
   *
   * @throws IllegalStateException si le texte est altéré ou a été chiffré avec une autre clé
   */
  public String dechiffrer(String texteChiffre) {
    try {
      byte[] octets = Base64.getDecoder().decode(texteChiffre);
      if (octets.length <= TAILLE_IV) {
        throw new IllegalStateException("Texte chiffré trop court");
      }
      Cipher chiffre = Cipher.getInstance(TRANSFORMATION);
      chiffre.init(Cipher.DECRYPT_MODE, cleObligatoire(),
          new GCMParameterSpec(TAILLE_ETIQUETTE_BITS, octets, 0, TAILLE_IV));
      byte[] clair = chiffre.doFinal(octets, TAILLE_IV, octets.length - TAILLE_IV);
      return new String(clair, StandardCharsets.UTF_8);
    } catch (GeneralSecurityException | IllegalArgumentException e) {
      throw new IllegalStateException("Déchiffrement impossible", e);
    }
  }

  private SecretKey cleObligatoire() {
    if (cle == null) {
      throw new IllegalStateException("DELIBERA_CLE_CHIFFREMENT n'est pas configurée");
    }
    return cle;
  }

  private static SecretKey lireCle(String cleBase64) {
    if (cleBase64 == null || cleBase64.isBlank()) {
      return null;
    }
    byte[] octets = Base64.getDecoder().decode(cleBase64.trim());
    if (octets.length != TAILLE_CLE) {
      throw new IllegalStateException(
          "DELIBERA_CLE_CHIFFREMENT doit contenir 32 octets en base64 (AES-256), pas "
              + octets.length);
    }
    return new SecretKeySpec(octets, "AES");
  }
}
