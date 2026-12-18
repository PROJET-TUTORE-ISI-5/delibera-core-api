package com.delibera.importation.service;

import com.delibera.commun.erreur.RegleMetierException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.dhatim.fastexcel.reader.Sheet;
import org.springframework.stereotype.Component;

/**
 * Lecture d'un fichier téléversé en tableau de textes (décision 0010) : {@code .xlsx} par
 * fastexcel-reader (première feuille, en flux), {@code .csv} UTF-8 par Apache Commons CSV
 * (séparateur {@code ;} ou {@code ,} détecté, BOM toléré).
 *
 * <p>La première ligne non vide donne les en-têtes ; les lignes vides sont ignorées. Chaque
 * ligne garde son numéro dans le fichier (1 : en-tête), pour que le gestionnaire la retrouve.
 */
@Component
class LectureFichier {

  static final String FORMAT_NON_RECONNU = "FORMAT_NON_RECONNU";
  static final String FICHIER_ILLISIBLE = "FICHIER_ILLISIBLE";
  static final String FICHIER_VIDE = "FICHIER_VIDE";
  static final String ENTETES_INVALIDES = "ENTETES_INVALIDES";

  /** Début de toute archive ZIP, donc de tout classeur {@code .xlsx}. */
  private static final byte[] SIGNATURE_ZIP = {'P', 'K', 3, 4};
  private static final char BOM = '\uFEFF';

  /** Tableau lu : en-têtes, puis lignes de données de même largeur. */
  record Tableau(List<String> entetes, List<LigneLue> lignes) {

    Tableau {
      entetes = List.copyOf(entetes);
      lignes = List.copyOf(lignes);
    }
  }

  /** Ligne de données, avec son numéro dans le fichier. */
  record LigneLue(int numero, List<String> valeurs) {

    LigneLue {
      valeurs = List.copyOf(valeurs);
    }
  }

  /**
   * Lit le fichier.
   *
   * @throws RegleMetierException {@code FORMAT_NON_RECONNU}, {@code FICHIER_ILLISIBLE},
   *     {@code FICHIER_VIDE}, {@code ENTETES_INVALIDES}
   */
  Tableau lire(String nomFichier, byte[] contenu) {
    List<List<String>> lignes;
    List<Integer> numeros = new ArrayList<>();
    if (estClasseur(contenu)) {
      lignes = lireClasseur(contenu, numeros);
    } else if (nomFichier.toLowerCase(Locale.ROOT).endsWith(".csv")) {
      lignes = lireCsv(contenu, numeros);
    } else {
      throw new RegleMetierException(FORMAT_NON_RECONNU, "Format non reconnu : importez un "
          + "classeur .xlsx ou un fichier .csv (UTF-8), à partir du modèle téléchargeable.");
    }
    if (lignes.isEmpty()) {
      throw vide();
    }
    List<String> entetes = entetes(lignes.getFirst());
    List<LigneLue> donnees = new ArrayList<>();
    for (int i = 1; i < lignes.size(); i++) {
      donnees.add(new LigneLue(numeros.get(i), ajuster(lignes.get(i), entetes.size())));
    }
    if (donnees.isEmpty()) {
      throw vide();
    }
    return new Tableau(entetes, donnees);
  }

  private static boolean estClasseur(byte[] contenu) {
    if (contenu.length < SIGNATURE_ZIP.length) {
      return false;
    }
    for (int i = 0; i < SIGNATURE_ZIP.length; i++) {
      if (contenu[i] != SIGNATURE_ZIP[i]) {
        return false;
      }
    }
    return true;
  }

  private static List<List<String>> lireClasseur(byte[] contenu, List<Integer> numeros) {
    List<List<String>> lignes = new ArrayList<>();
    try (ReadableWorkbook classeur = new ReadableWorkbook(new ByteArrayInputStream(contenu));
        Stream<Row> rangees = premiereFeuille(classeur).openStream()) {
      rangees.forEach(rangee -> {
        List<String> valeurs = new ArrayList<>();
        for (int c = 0; c < rangee.getCellCount(); c++) {
          valeurs.add(texte(rangee.getCell(c)));
        }
        if (!estVide(valeurs)) {
          lignes.add(valeurs);
          numeros.add(rangee.getRowNum());
        }
      });
    } catch (IOException | RuntimeException e) {
      throw illisible("Classeur illisible : enregistrez-le au format .xlsx et réessayez.");
    }
    return lignes;
  }

  private static Sheet premiereFeuille(ReadableWorkbook classeur) {
    return classeur.getFirstSheet();
  }

  private static String texte(Cell cellule) {
    if (cellule == null) {
      return "";
    }
    String texte = cellule.getText();
    return texte == null ? "" : texte.strip();
  }

  private static List<List<String>> lireCsv(byte[] contenu, List<Integer> numeros) {
    String texte = decoderUtf8(contenu);
    if (!texte.isEmpty() && texte.charAt(0) == BOM) {
      texte = texte.substring(1);
    }
    CSVFormat format = CSVFormat.DEFAULT.builder()
        .setDelimiter(separateur(texte))
        .setIgnoreEmptyLines(true)
        .setTrim(true)
        .get();
    List<List<String>> lignes = new ArrayList<>();
    try (Reader lecteur = new StringReader(texte);
        CSVParser analyseur = CSVParser.parse(lecteur, format)) {
      for (CSVRecord enregistrement : analyseur) {
        List<String> valeurs = enregistrement.toList().stream().map(String::strip).toList();
        if (!estVide(valeurs)) {
          lignes.add(valeurs);
          numeros.add((int) analyseur.getCurrentLineNumber());
        }
      }
    } catch (IOException | RuntimeException e) {
      throw illisible("Fichier CSV illisible : vérifiez les guillemets et le séparateur "
          + "(point-virgule ou virgule).");
    }
    return lignes;
  }

  private static String decoderUtf8(byte[] contenu) {
    try {
      return StandardCharsets.UTF_8.newDecoder()
          .onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT)
          .decode(ByteBuffer.wrap(contenu)).toString();
    } catch (CharacterCodingException e) {
      throw illisible("Le fichier CSV doit être encodé en UTF-8.");
    }
  }

  /** Point-virgule (Excel en français) ou virgule, d'après la première ligne. */
  private static char separateur(String texte) {
    int fin = texte.indexOf('\n');
    String premiere = fin < 0 ? texte : texte.substring(0, fin);
    long pointsVirgules = premiere.chars().filter(c -> c == ';').count();
    long virgules = premiere.chars().filter(c -> c == ',').count();
    return virgules > pointsVirgules ? ',' : ';';
  }

  private static List<String> entetes(List<String> ligne) {
    List<String> entetes = new ArrayList<>(ligne);
    while (!entetes.isEmpty() && entetes.getLast().isBlank()) {
      entetes.removeLast();
    }
    Set<String> vus = new HashSet<>();
    for (String entete : entetes) {
      if (entete.isBlank()) {
        throw new RegleMetierException(ENTETES_INVALIDES, "La première ligne doit nommer "
            + "chaque colonne : un en-tête est vide.");
      }
      if (!vus.add(entete.toLowerCase(Locale.ROOT))) {
        throw new RegleMetierException(ENTETES_INVALIDES, "L'en-tête « " + entete
            + " » apparaît deux fois.");
      }
    }
    return entetes;
  }

  /** Complète ou coupe une ligne à la largeur des en-têtes. */
  private static List<String> ajuster(List<String> valeurs, int largeur) {
    List<String> ajustee = new ArrayList<>(valeurs.subList(0, Math.min(largeur, valeurs.size())));
    while (ajustee.size() < largeur) {
      ajustee.add("");
    }
    return ajustee;
  }

  private static boolean estVide(List<String> valeurs) {
    return valeurs.stream().allMatch(String::isBlank);
  }

  private static RegleMetierException vide() {
    return new RegleMetierException(FICHIER_VIDE, "Le fichier ne contient aucune ligne de "
        + "données après la ligne d'en-tête.");
  }

  private static RegleMetierException illisible(String message) {
    return new RegleMetierException(FICHIER_ILLISIBLE, message);
  }
}
