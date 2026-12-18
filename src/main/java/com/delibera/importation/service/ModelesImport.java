package com.delibera.importation.service;

import com.delibera.importation.domaine.ColonneModele;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.service.VuesImport.FichierModele;
import com.delibera.importation.service.VuesImport.FormatModele;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.springframework.stereotype.Component;

/**
 * Modèles téléchargeables de chaque type de données (CU03, étape 1 ; BNF11) : une ligne
 * d'en-tête et une ligne d'exemple fictive. Le classeur ajoute une feuille qui décrit chaque
 * colonne. Le CSV est en UTF-8 avec BOM et point-virgule, pour s'ouvrir tel quel dans Excel.
 */
@Component
class ModelesImport {

  static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
  static final String CSV = "text/csv";

  FichierModele modele(TypeDonneesImport type, FormatModele format) {
    String nom = "modele-" + type.name().toLowerCase(Locale.ROOT).replace('_', '-');
    return switch (format) {
      case XLSX -> new FichierModele(nom + ".xlsx", XLSX, classeur(type));
      case CSV -> new FichierModele(nom + ".csv", CSV, csv(type));
    };
  }

  private static byte[] classeur(TypeDonneesImport type) {
    List<ColonneModele> colonnes = type.getColonnes();
    ByteArrayOutputStream sortie = new ByteArrayOutputStream();
    try {
      Workbook classeur = new Workbook(sortie, "Delibera", "1.0");
      Worksheet modele = classeur.newWorksheet("Modèle");
      Worksheet aide = classeur.newWorksheet("Colonnes");
      aide.value(0, 0, "Colonne");
      aide.value(0, 1, "Obligatoire");
      aide.value(0, 2, "Contenu");
      aide.value(0, 3, "Exemple");
      for (int c = 0; c < colonnes.size(); c++) {
        ColonneModele colonne = colonnes.get(c);
        modele.value(0, c, colonne.nom());
        modele.value(1, c, colonne.exemple());
        aide.value(c + 1, 0, colonne.nom());
        aide.value(c + 1, 1, colonne.obligatoire() ? "oui" : "non");
        aide.value(c + 1, 2, colonne.description());
        aide.value(c + 1, 3, colonne.exemple());
      }
      classeur.finish();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return sortie.toByteArray();
  }

  private static byte[] csv(TypeDonneesImport type) {
    List<ColonneModele> colonnes = type.getColonnes();
    ByteArrayOutputStream sortie = new ByteArrayOutputStream();
    try (Writer ecrivain = new OutputStreamWriter(sortie, StandardCharsets.UTF_8);
        CSVPrinter imprimeur = new CSVPrinter(ecrivain,
            CSVFormat.DEFAULT.builder().setDelimiter(';').get())) {
      ecrivain.write('\uFEFF');
      imprimeur.printRecord(colonnes.stream().map(ColonneModele::nom).toList());
      imprimeur.printRecord(colonnes.stream().map(ColonneModele::exemple).toList());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return sortie.toByteArray();
  }
}
