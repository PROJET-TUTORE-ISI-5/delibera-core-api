package com.delibera.importation.fixtures;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;

/** Fichiers d'import fictifs (AGENT.md, section 8.2 : données de test fictives uniquement). */
public final class FichiersFictifs {

  /** Étudiants fictifs au format du modèle ETUDIANTS_INSCRIPTIONS, séparés par « ; ». */
  public static final String ETUDIANTS_CSV = """
      matricule;nom;prenom;niveau;filiere;statut
      ETU-0001;Exemple;Alice;ING1;TC;NOUVEAU
      ETU-0002;Modele;Bruno;ING1;TC;NOUVEAU
      ETU-0003;Essai;;ING1;TC;REDOUBLANT
      """;

  private FichiersFictifs() {}

  /** Texte en UTF-8. */
  public static byte[] utf8(String texte) {
    return texte.getBytes(StandardCharsets.UTF_8);
  }

  /** Classeur d'une feuille, une ligne par liste de valeurs (la première : en-têtes). */
  public static byte[] classeur(List<List<String>> lignes) {
    ByteArrayOutputStream sortie = new ByteArrayOutputStream();
    try {
      Workbook classeur = new Workbook(sortie, "Tests", "1.0");
      Worksheet feuille = classeur.newWorksheet("Feuille");
      for (int l = 0; l < lignes.size(); l++) {
        List<String> ligne = lignes.get(l);
        for (int c = 0; c < ligne.size(); c++) {
          feuille.value(l, c, ligne.get(c));
        }
      }
      classeur.finish();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return sortie.toByteArray();
  }
}
