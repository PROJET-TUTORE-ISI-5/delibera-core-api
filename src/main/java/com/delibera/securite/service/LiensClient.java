package com.delibera.securite.service;

import com.delibera.ecole.service.CodesEcole;
import com.delibera.securite.config.SecuriteProprietes;
import java.util.Optional;

/** Liens vers le client web, envoyés par courriel. */
final class LiensClient {

  private LiensClient() {}

  /**
   * Adresse générale du client ({@code DELIBERA_URL_CLIENT}), puis le préfixe de l'application
   * ({@code /app} par défaut), puis le chemin donné : {@code vers(p, "/activation?jeton=…")} donne
   * {@code https://…/app/activation?jeton=…}.
   */
  static String vers(SecuriteProprietes proprietes, String chemin) {
    return sansBarreFinale(proprietes.urlClient()) + proprietes.prefixeApplication() + chemin;
  }

  /**
   * Lien vers l'adresse de l'école ({@code DELIBERA_URL_CLIENT_ECOLE}, décision 0053) ; l'adresse
   * générale sans modèle d'adresse, sans école, ou pour un ancien code qui ne peut pas servir
   * d'adresse.
   */
  static String versEcole(SecuriteProprietes proprietes, Optional<String> code, String chemin) {
    return adresseEcole(proprietes, code)
        .map(adresse -> adresse + proprietes.prefixeApplication() + chemin)
        .orElseGet(() -> vers(proprietes, chemin));
  }

  /** Origine de la console de la plateforme (décision 0054), sans barre finale ; vide sinon. */
  static String origineConsole(SecuriteProprietes proprietes) {
    return sansBarreFinale(proprietes.urlConsole().trim());
  }

  /**
   * Lien pour un compte : vers la console pour un compte de la plateforme, si elle est configurée
   * (décision 0054) ; sinon vers l'adresse de son école, ou l'adresse générale.
   */
  static String pour(SecuriteProprietes proprietes, boolean comptePlateforme, Optional<String> code,
      String chemin) {
    String console = origineConsole(proprietes);
    if (comptePlateforme && !console.isEmpty()) {
      return console + proprietes.prefixeApplication() + chemin;
    }
    return code.isPresent() ? versEcole(proprietes, code, chemin) : vers(proprietes, chemin);
  }

  /** Adresse de l'espace web d'une école, sans préfixe ; vide si elle n'en a pas. */
  static Optional<String> adresseEcole(SecuriteProprietes proprietes, Optional<String> code) {
    String modele = proprietes.urlClientEcole();
    if (modele.isBlank()) {
      return Optional.empty();
    }
    return code.filter(CodesEcole::utilisableEnAdresse)
        .map(c -> sansBarreFinale(modele.replace("{code}", CodesEcole.sousDomaine(c))));
  }

  private static String sansBarreFinale(String adresse) {
    return adresse.endsWith("/") ? adresse.substring(0, adresse.length() - 1) : adresse;
  }
}
