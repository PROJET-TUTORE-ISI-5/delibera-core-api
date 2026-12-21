package com.delibera.documents.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Paramètres des documents (M8), lus depuis {@code delibera.documents.*}.
 *
 * @param dossier dossier des PDF générés, hors de la base, sauvegardé avec elle (volume Docker,
 *     décision 0025) ; variable d'environnement {@code DELIBERA_DOSSIER_DOCUMENTS}
 */
@ConfigurationProperties(prefix = "delibera.documents")
public record DocumentsProprietes(Path dossier) {

  public DocumentsProprietes {
    if (dossier == null) {
      dossier = Path.of("donnees", "documents");
    }
  }
}
