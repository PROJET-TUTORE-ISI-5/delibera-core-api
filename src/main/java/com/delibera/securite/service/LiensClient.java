package com.delibera.securite.service;

import com.delibera.securite.config.SecuriteProprietes;

/** Liens vers le client web, envoyés par courriel. */
final class LiensClient {

  /** Préfixe des pages de l'application dans le client web. */
  static final String PREFIXE_APPLICATION = "/app";

  private LiensClient() {}

  /**
   * Adresse du client ({@code DELIBERA_URL_CLIENT}), puis {@code /app}, puis le chemin donné :
   * {@code vers(p, "/activation?jeton=…")} donne {@code https://…/app/activation?jeton=…}.
   */
  static String vers(SecuriteProprietes proprietes, String chemin) {
    String base = proprietes.urlClient();
    return (base.endsWith("/") ? base.substring(0, base.length() - 1) : base)
        + PREFIXE_APPLICATION + chemin;
  }
}
