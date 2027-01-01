package com.delibera.ecole.service;

/**
 * Logo d'une école (décision 0034), déjà contrôlé : PNG ou SVG nettoyé.
 *
 * @param type {@code image/png} ou {@code image/svg+xml}
 */
public record Logo(byte[] contenu, String type) {

  public static final String PNG = "image/png";
  public static final String SVG = "image/svg+xml";

  public Logo {
    contenu = contenu.clone();
  }

  @Override
  public byte[] contenu() {
    return contenu.clone();
  }

  /** Dimensions intrinsèques, pour placer le logo sans le déformer (décision 0052). */
  public TailleLogo taille() {
    return ControleLogo.taille(this);
  }

  /** Adresse {@code data:} du logo, pour l'incorporer à un document. */
  public String adresseData() {
    return "data:" + type + ";base64," + java.util.Base64.getEncoder().encodeToString(contenu);
  }
}
