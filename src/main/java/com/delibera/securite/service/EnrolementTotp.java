package com.delibera.securite.service;

/**
 * Nouvelle application d'authentification à enregistrer : le client dessine le QR code de
 * {@code uri}, et affiche {@code secret} pour la saisie manuelle.
 *
 * @param secret secret en base32
 * @param uri URI {@code otpauth://totp/…}
 */
public record EnrolementTotp(String secret, String uri) {

  @Override
  public String toString() {
    return "EnrolementTotp[…]";
  }
}
