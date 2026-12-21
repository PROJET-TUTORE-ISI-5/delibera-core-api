package com.delibera.documents.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;

/**
 * Listes par décision en XLSX (décision 0026) : une feuille par liste ; titre et source en
 * lignes 1 et 2, en-têtes en ligne 4, figés ; crédits enregistrés comme nombres.
 */
final class ClasseurListes {

  static final List<String> COLONNES =
      List.of("N°", "Matricule", "Nom", "Prénom", "Crédits validés", "Observation");

  private static final int LIGNE_ENTETES = 3;
  private static final int[] LARGEURS = {6, 14, 24, 24, 15, 40};

  private ClasseurListes() {}

  /**
   * @param source ligne 2 : délibération, clôture et PV de référence
   */
  static byte[] ecrire(List<ListesParDecision.Liste> listes, String source) {
    ByteArrayOutputStream sortie = new ByteArrayOutputStream();
    try {
      Workbook classeur = new Workbook(sortie, "Delibera", "1.0");
      for (ListesParDecision.Liste liste : listes) {
        Worksheet feuille = classeur.newWorksheet(nomFeuille(liste.titre()));
        feuille.value(0, 0, liste.titre() + " (" + liste.lignes().size() + ")");
        feuille.style(0, 0).bold().fontSize(14).set();
        feuille.value(1, 0, source);
        for (int c = 0; c < COLONNES.size(); c++) {
          feuille.value(LIGNE_ENTETES, c, COLONNES.get(c));
          feuille.style(LIGNE_ENTETES, c).bold().fillColor("E8ECF1").set();
          feuille.width(c, LARGEURS[c]);
        }
        feuille.freezePane(0, LIGNE_ENTETES + 1);
        int ligne = LIGNE_ENTETES + 1;
        for (ListesParDecision.Ligne l : liste.lignes()) {
          feuille.value(ligne, 0, l.numero());
          feuille.value(ligne, 1, l.matricule());
          feuille.value(ligne, 2, l.nom());
          feuille.value(ligne, 3, l.prenom());
          feuille.value(ligne, 4, l.credits());
          if (!l.observation().isEmpty()) {
            feuille.value(ligne, 5, l.observation());
          }
          ligne++;
        }
      }
      classeur.finish();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return sortie.toByteArray();
  }

  /** Une feuille a un nom de 31 caractères au plus. */
  private static String nomFeuille(String titre) {
    String nom = titre.replaceFirst("^Liste des ", "");
    nom = Character.toUpperCase(nom.charAt(0)) + nom.substring(1);
    return nom.length() <= 31 ? nom : nom.substring(0, 31);
  }
}
