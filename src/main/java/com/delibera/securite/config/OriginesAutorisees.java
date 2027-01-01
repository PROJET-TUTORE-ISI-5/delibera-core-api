package com.delibera.securite.config;

import java.util.List;
import org.springframework.web.cors.CorsConfiguration;

/**
 * Contrôle de l'en-tête {@code Origin} contre {@code DELIBERA_CORS_ORIGINES} : une origine exacte
 * ({@code https://delibera.space}) ou un motif ({@code https://*.delibera.space}, qui couvre les
 * adresses des écoles, décision 0053), comme le fait la configuration CORS.
 */
public final class OriginesAutorisees {

  private OriginesAutorisees() {}

  /** Vrai si l'origine correspond à l'une des origines ou à l'un des motifs autorisés. */
  public static boolean autorisee(List<String> motifs, String origine) {
    if (origine == null || origine.isBlank() || motifs.isEmpty()) {
      return false;
    }
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOriginPatterns(motifs);
    return configuration.checkOrigin(origine) != null;
  }
}
