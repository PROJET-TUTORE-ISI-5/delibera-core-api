package com.delibera.notification.service;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Web Push sans bibliothèque tierce (décision 0051) : chiffrement du message pour le navigateur
 * (RFC 8291, « aes128gcm », RFC 8188) et signature VAPID du service push (RFC 8292, ES256), avec
 * la cryptographie du JDK.
 */
final class ChiffrementWebPush {

  private static final Base64.Decoder B64 = Base64.getUrlDecoder();
  private static final Base64.Encoder B64_SANS_REMPLISSAGE = Base64.getUrlEncoder()
      .withoutPadding();
  private static final int TAILLE_ENREGISTREMENT = 4096;
  private static final SecureRandom ALEA = new SecureRandom();
  private static final ECParameterSpec P256 = p256();

  private ChiffrementWebPush() {}

  /** Corps chiffré à poster au service push : en-tête RFC 8188 puis un seul enregistrement. */
  static byte[] chiffrer(byte[] message, String cleP256dh, String cleAuth)
      throws GeneralSecurityException {
    byte[] publiqueNavigateur = B64.decode(cleP256dh);
    byte[] secret = B64.decode(cleAuth);
    KeyPairGenerator generateur = KeyPairGenerator.getInstance("EC");
    generateur.initialize(P256, ALEA);
    KeyPair ephemere = generateur.generateKeyPair();
    byte[] publiqueServeur = brute((ECPublicKey) ephemere.getPublic());

    KeyAgreement accord = KeyAgreement.getInstance("ECDH");
    accord.init(ephemere.getPrivate());
    accord.doPhase(publique(publiqueNavigateur), true);
    byte[] partage = accord.generateSecret();

    byte[] infoCle = concat("WebPush: info\0".getBytes(StandardCharsets.US_ASCII),
        publiqueNavigateur, publiqueServeur);
    byte[] ikm = hkdf(secret, partage, infoCle, 32);
    byte[] sel = new byte[16];
    ALEA.nextBytes(sel);
    byte[] cek = hkdf(sel, ikm, "Content-Encoding: aes128gcm\0".getBytes(
        StandardCharsets.US_ASCII), 16);
    byte[] nonce = hkdf(sel, ikm, "Content-Encoding: nonce\0".getBytes(
        StandardCharsets.US_ASCII), 12);

    Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
    aes.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"),
        new GCMParameterSpec(128, nonce));
    // Délimiteur du dernier enregistrement (0x02), sans autre remplissage.
    byte[] chiffre = aes.doFinal(concat(message, new byte[] {2}));

    return concat(sel, ByteBuffer.allocate(4).putInt(TAILLE_ENREGISTREMENT).array(),
        new byte[] {(byte) publiqueServeur.length}, publiqueServeur, chiffre);
  }

  /**
   * En-tête {@code Authorization} VAPID pour ce service push : jeton ES256 valable 12 heures,
   * audience = origine de l'adresse d'abonnement.
   */
  static String autorisation(String adresse, String clePublique, String clePrivee, String sujet,
      Instant maintenant) throws GeneralSecurityException {
    URI uri = URI.create(adresse);
    String audience = uri.getScheme() + "://" + uri.getHost()
        + (uri.getPort() > 0 ? ":" + uri.getPort() : "");
    String entete = b64("{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8));
    String charge = b64(("{\"aud\":\"" + audience + "\",\"exp\":"
        + maintenant.plusSeconds(12 * 3600).getEpochSecond() + ",\"sub\":\"" + sujet + "\"}")
        .getBytes(StandardCharsets.UTF_8));
    Signature es256 = Signature.getInstance("SHA256withECDSAinP1363Format");
    es256.initSign(KeyFactory.getInstance("EC").generatePrivate(
        new ECPrivateKeySpec(new BigInteger(1, B64.decode(clePrivee)), P256)));
    es256.update((entete + "." + charge).getBytes(StandardCharsets.US_ASCII));
    return "vapid t=" + entete + "." + charge + "." + b64(es256.sign()) + ", k=" + clePublique;
  }

  /** Clé publique au format brut non compressé (65 octets), comme l'attend le navigateur. */
  static byte[] brute(ECPublicKey cle) {
    return concat(new byte[] {4}, fixe(cle.getW().getAffineX()),
        fixe(cle.getW().getAffineY()));
  }

  static java.security.PublicKey publique(byte[] brute) throws GeneralSecurityException {
    if (brute.length != 65 || brute[0] != 4) {
      throw new GeneralSecurityException("Clé publique P-256 attendue.");
    }
    ECPoint point = new ECPoint(new BigInteger(1, Arrays.copyOfRange(brute, 1, 33)),
        new BigInteger(1, Arrays.copyOfRange(brute, 33, 65)));
    return KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(point, P256));
  }

  /** HKDF-SHA256 (RFC 5869), une seule itération : longueur de 32 octets au plus. */
  private static byte[] hkdf(byte[] sel, byte[] ikm, byte[] info, int longueur)
      throws GeneralSecurityException {
    Mac hmac = Mac.getInstance("HmacSHA256");
    hmac.init(new SecretKeySpec(sel, "HmacSHA256"));
    byte[] prk = hmac.doFinal(ikm);
    hmac.init(new SecretKeySpec(prk, "HmacSHA256"));
    return Arrays.copyOf(hmac.doFinal(concat(info, new byte[] {1})), longueur);
  }

  private static byte[] fixe(BigInteger valeur) {
    byte[] octets = valeur.toByteArray();
    byte[] resultat = new byte[32];
    int n = Math.min(octets.length, 32);
    System.arraycopy(octets, octets.length - n, resultat, 32 - n, n);
    return resultat;
  }

  private static byte[] concat(byte[]... morceaux) {
    ByteArrayOutputStream sortie = new ByteArrayOutputStream();
    for (byte[] m : morceaux) {
      sortie.writeBytes(m);
    }
    return sortie.toByteArray();
  }

  private static String b64(byte[] octets) {
    return B64_SANS_REMPLISSAGE.encodeToString(octets);
  }

  private static ECParameterSpec p256() {
    try {
      AlgorithmParameters parametres = AlgorithmParameters.getInstance("EC");
      parametres.init(new ECGenParameterSpec("secp256r1"));
      return parametres.getParameterSpec(ECParameterSpec.class);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Courbe P-256 indisponible.", e);
    }
  }
}
