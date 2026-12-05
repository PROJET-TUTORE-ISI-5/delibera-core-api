package com.delibera.securite.service;

import com.delibera.securite.config.SecuriteProprietes;

/** Liens vers le client web, envoyés par courriel. */
final class LiensClient {

  private LiensClient() {}

  /** Adresse du client ({@code DELIBERA_URL_CLIENT}) suivie du chemin donné. */
  static String vers(SecuriteProprietes proprietes, String chemin) {
    String base = proprietes.urlClient();
    return (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + chemin;
  }
}
