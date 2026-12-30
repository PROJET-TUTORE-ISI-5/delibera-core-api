package com.delibera.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

/** Web Push (décision 0051) : le navigateur relit le message, le service push vérifie VAPID. */
class ChiffrementWebPushTest {

  private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

  @Test
  void leNavigateurDechiffreLeMessage() throws Exception {
    // Étant donné l'abonnement d'un navigateur : sa paire P-256 et son secret
    KeyPair navigateur = paire();
    byte[] publique = ChiffrementWebPush.brute((ECPublicKey) navigateur.getPublic());
    byte[] secret = new byte[16];
    new java.security.SecureRandom().nextBytes(secret);

    // Quand l'API chiffre un message pour lui
    byte[] message = "{\"titre\":\"Séance ouverte\"}".getBytes(StandardCharsets.UTF_8);
    byte[] corps = ChiffrementWebPush.chiffrer(message, B64.encodeToString(publique),
        B64.encodeToString(secret));

    // Alors le navigateur le relit (RFC 8291, côté destinataire)
    assertThat(dechiffrer(corps, navigateur, publique, secret)).isEqualTo(message);
  }

  @Test
  void laSignatureVapidEstVerifiableAvecLaClePublique() throws Exception {
    KeyPair vapid = paire();
    String clePublique = B64.encodeToString(
        ChiffrementWebPush.brute((ECPublicKey) vapid.getPublic()));
    byte[] d = ((ECPrivateKey) vapid.getPrivate()).getS().toByteArray();
    String clePrivee = B64.encodeToString(d.length > 32
        ? Arrays.copyOfRange(d, d.length - 32, d.length) : d);

    String entete = ChiffrementWebPush.autorisation(
        "https://fcm.googleapis.com/fcm/send/abc", clePublique, clePrivee,
        "mailto:exploitation@delibera.test", Instant.parse("2026-12-30T10:00:00Z"));

    assertThat(entete).startsWith("vapid t=").endsWith(", k=" + clePublique);
    String[] jwt = entete.substring("vapid t=".length(), entete.indexOf(", k=")).split("\\.");
    String charge = new String(Base64.getUrlDecoder().decode(jwt[1]), StandardCharsets.UTF_8);
    assertThat(charge).contains("\"aud\":\"https://fcm.googleapis.com\"")
        .contains("\"sub\":\"mailto:exploitation@delibera.test\"");
    Signature es256 = Signature.getInstance("SHA256withECDSAinP1363Format");
    es256.initVerify(vapid.getPublic());
    es256.update((jwt[0] + "." + jwt[1]).getBytes(StandardCharsets.US_ASCII));
    assertThat(es256.verify(Base64.getUrlDecoder().decode(jwt[2]))).isTrue();
  }

  @Test
  void seulsLesServicesPushDesNavigateursSontAdmis() {
    assertThat(ServicesWebPush.admis("https://fcm.googleapis.com/fcm/send/abc")).isTrue();
    assertThat(ServicesWebPush.admis("https://updates.push.services.mozilla.com/wpush/v2/x"))
        .isTrue();
    assertThat(ServicesWebPush.admis("https://wns2-par02p.notify.windows.com/w/?token=x"))
        .isTrue();
    assertThat(ServicesWebPush.admis("https://web.push.apple.com/QGx")).isTrue();
    assertThat(ServicesWebPush.admis("http://fcm.googleapis.com/fcm/send/abc")).isFalse();
    assertThat(ServicesWebPush.admis("https://push.exemple.test/abc")).isFalse();
    assertThat(ServicesWebPush.admis("https://fcm.googleapis.com.exemple.test/x")).isFalse();
    assertThat(ServicesWebPush.admis("https://user@fcm.googleapis.com/x")).isFalse();
    assertThat(ServicesWebPush.admis("https://127.0.0.1/x")).isFalse();
  }

  private static KeyPair paire() throws Exception {
    KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
    g.initialize(new ECGenParameterSpec("secp256r1"));
    return g.generateKeyPair();
  }

  private static byte[] dechiffrer(byte[] corps, KeyPair navigateur, byte[] publiqueNavigateur,
      byte[] secret) throws Exception {
    byte[] sel = Arrays.copyOfRange(corps, 0, 16);
    assertThat(ByteBuffer.wrap(corps, 16, 4).getInt()).isEqualTo(4096);
    int lg = corps[20];
    byte[] publiqueServeur = Arrays.copyOfRange(corps, 21, 21 + lg);
    byte[] chiffre = Arrays.copyOfRange(corps, 21 + lg, corps.length);

    KeyAgreement accord = KeyAgreement.getInstance("ECDH");
    accord.init(navigateur.getPrivate());
    accord.doPhase(ChiffrementWebPush.publique(publiqueServeur), true);
    byte[] partage = accord.generateSecret();
    byte[] info = concat("WebPush: info\0".getBytes(StandardCharsets.US_ASCII),
        publiqueNavigateur, publiqueServeur);
    byte[] ikm = hkdf(secret, partage, info, 32);
    byte[] cek = hkdf(sel, ikm, "Content-Encoding: aes128gcm\0".getBytes(
        StandardCharsets.US_ASCII), 16);
    byte[] nonce = hkdf(sel, ikm, "Content-Encoding: nonce\0".getBytes(
        StandardCharsets.US_ASCII), 12);
    Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
    aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"),
        new GCMParameterSpec(128, nonce));
    byte[] clair = aes.doFinal(chiffre);
    assertThat(clair[clair.length - 1]).isEqualTo((byte) 2);
    return Arrays.copyOf(clair, clair.length - 1);
  }

  private static byte[] hkdf(byte[] sel, byte[] ikm, byte[] info, int n) throws Exception {
    Mac h = Mac.getInstance("HmacSHA256");
    h.init(new SecretKeySpec(sel, "HmacSHA256"));
    h.init(new SecretKeySpec(h.doFinal(ikm), "HmacSHA256"));
    return Arrays.copyOf(h.doFinal(concat(info, new byte[] {1})), n);
  }

  private static byte[] concat(byte[]... m) {
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
    for (byte[] x : m) {
      o.writeBytes(x);
    }
    return o.toByteArray();
  }
}
