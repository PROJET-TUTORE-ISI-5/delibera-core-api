package com.delibera.documents.service;

import com.delibera.documents.config.DocumentsProprietes;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.stereotype.Component;

/**
 * Fichiers des documents, dans le dossier configuré (décision 0025). Les chemins enregistrés en
 * base sont relatifs à ce dossier ; un fichier écrit ne se remplace jamais.
 */
@Component
class StockageDocuments {

  private final Path racine;

  StockageDocuments(DocumentsProprietes proprietes) {
    this.racine = proprietes.dossier().toAbsolutePath().normalize();
  }

  /**
   * Écrit le fichier (d'abord sous un nom temporaire, puis renommé).
   *
   * @throws IllegalStateException si le fichier existe déjà
   */
  void ecrire(String chemin, byte[] contenu) {
    Path cible = resoudre(chemin);
    try {
      Files.createDirectories(cible.getParent());
      if (Files.exists(cible)) {
        throw new IllegalStateException("Le document " + chemin + " existe déjà.");
      }
      Path temporaire = Files.createTempFile(cible.getParent(), ".pv-", ".tmp");
      Files.write(temporaire, contenu);
      Files.move(temporaire, cible, StandardCopyOption.ATOMIC_MOVE);
    } catch (IOException e) {
      throw new UncheckedIOException("Écriture du document " + chemin + " impossible.", e);
    }
  }

  byte[] lire(String chemin) {
    try {
      return Files.readAllBytes(resoudre(chemin));
    } catch (IOException e) {
      throw new UncheckedIOException("Lecture du document " + chemin + " impossible.", e);
    }
  }

  private Path resoudre(String chemin) {
    Path cible = racine.resolve(chemin).normalize();
    if (!cible.startsWith(racine)) {
      throw new IllegalArgumentException("Chemin de document invalide : " + chemin);
    }
    return cible;
  }
}
