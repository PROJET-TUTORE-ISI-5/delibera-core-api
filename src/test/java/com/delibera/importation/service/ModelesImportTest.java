package com.delibera.importation.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.delibera.importation.domaine.ColonneModele;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.service.LectureFichier.Tableau;
import com.delibera.importation.service.VuesImport.FichierModele;
import com.delibera.importation.service.VuesImport.FormatModele;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Modèles téléchargeables (CU03, étape 1 ; BNF11) : relus tels quels par l'import. */
class ModelesImportTest {

  private final ModelesImport modeles = new ModelesImport();
  private final LectureFichier lecture = new LectureFichier();

  @ParameterizedTest
  @EnumSource(TypeDonneesImport.class)
  void chaqueModeleSeRelitAvecSesColonnesEtSonExemple(TypeDonneesImport type) {
    List<String> noms = type.getColonnes().stream().map(ColonneModele::nom).toList();
    List<String> exemples = type.getColonnes().stream().map(ColonneModele::exemple).toList();
    for (FormatModele format : FormatModele.values()) {
      // Quand on télécharge le modèle puis qu'on le relit comme un import
      FichierModele fichier = modeles.modele(type, format);
      Tableau tableau = lecture.lire(fichier.nom(), fichier.contenu());

      // Alors on retrouve les colonnes du modèle et la ligne d'exemple
      assertThat(tableau.entetes()).as(format.name()).containsExactlyElementsOf(noms);
      assertThat(tableau.lignes()).hasSize(1);
      assertThat(tableau.lignes().getFirst().valeurs()).containsExactlyElementsOf(exemples);
    }
  }

  @Test
  void leCsvEstEnUtf8AvecBomEtPointVirgulePourExcel() {
    FichierModele fichier = modeles.modele(TypeDonneesImport.NOTES, FormatModele.CSV);

    assertThat(fichier.nom()).isEqualTo("modele-notes.csv");
    assertThat(fichier.typeMime()).isEqualTo(ModelesImport.CSV);
    String texte = new String(fichier.contenu(), StandardCharsets.UTF_8);
    assertThat(texte).startsWith("\uFEFFmatricule;code_ec;type_evaluation;");
  }

  @Test
  void leClasseurPorteLeNomDuType() {
    FichierModele fichier = modeles.modele(TypeDonneesImport.NOTES_RATTRAPAGE,
        FormatModele.XLSX);

    assertThat(fichier.nom()).isEqualTo("modele-notes-rattrapage.xlsx");
    assertThat(fichier.typeMime()).isEqualTo(ModelesImport.XLSX);
  }
}
