package com.delibera.importation.service;

import static com.delibera.importation.fixtures.FichiersFictifs.ETUDIANTS_CSV;
import static com.delibera.importation.fixtures.FichiersFictifs.classeur;
import static com.delibera.importation.fixtures.FichiersFictifs.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.service.LectureFichier.LigneLue;
import com.delibera.importation.service.LectureFichier.Tableau;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Lecture des fichiers .xlsx et .csv (décision 0010 ; SPEC M5, CU03). */
class LectureFichierTest {

  private final LectureFichier lecture = new LectureFichier();

  @Test
  void unCsvAuPointVirguleSeLitAvecSesNumerosDeLigne() {
    // Étant donné un CSV fictif de trois étudiants
    // Quand on le lit
    Tableau tableau = lecture.lire("etudiants.csv", utf8(ETUDIANTS_CSV));

    // Alors les en-têtes et les lignes sont lus, numérotées comme dans le fichier
    assertThat(tableau.entetes())
        .containsExactly("matricule", "nom", "prenom", "niveau", "filiere", "statut");
    assertThat(tableau.lignes()).extracting(LigneLue::numero).containsExactly(2, 3, 4);
    assertThat(tableau.lignes().getFirst().valeurs())
        .containsExactly("ETU-0001", "Exemple", "Alice", "ING1", "TC", "NOUVEAU");
    assertThat(tableau.lignes().get(2).valeurs().get(2)).isEmpty();
  }

  @Test
  void unCsvAvecBomVirgulesGuillemetsEtLignesVidesSeLit() {
    // Étant donné un CSV avec BOM, séparé par des virgules, avec une ligne vide
    String texte = "\uFEFFmatricule,nom\r\n\"ETU-0001\",\"Exemple, Alice\"\r\n\r\n"
        + "ETU-0002,Modele\r\n";

    // Quand on le lit
    Tableau tableau = lecture.lire("liste.CSV", utf8(texte));

    // Alors le BOM est retiré, les guillemets respectés et la ligne vide sautée
    assertThat(tableau.entetes()).containsExactly("matricule", "nom");
    assertThat(tableau.lignes().getFirst().valeurs())
        .containsExactly("ETU-0001", "Exemple, Alice");
    assertThat(tableau.lignes()).extracting(LigneLue::numero).containsExactly(2, 4);
  }

  @Test
  void unClasseurSeLitSurSaPremiereFeuille() {
    // Étant donné un classeur dont une ligne est vide et une autre plus courte
    byte[] contenu = classeur(List.of(
        List.of("matricule", "nom", "prenom"),
        List.of("ETU-0001", "Exemple", "Alice"),
        List.of("", "", ""),
        List.of("ETU-0002", "Modele")));

    // Quand on le lit
    Tableau tableau = lecture.lire("etudiants.xlsx", contenu);

    // Alors les lignes ont la largeur des en-têtes et gardent leur numéro
    assertThat(tableau.entetes()).containsExactly("matricule", "nom", "prenom");
    assertThat(tableau.lignes()).extracting(LigneLue::numero).containsExactly(2, 4);
    assertThat(tableau.lignes().get(1).valeurs()).containsExactly("ETU-0002", "Modele", "");
  }

  @Test
  void unFormatInconnuEstRefuse() {
    assertThatThrownBy(() -> lecture.lire("notes.xls", utf8("matricule\nETU-0001\n")))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", LectureFichier.FORMAT_NON_RECONNU);
  }

  @Test
  void unCsvQuiNEstPasEnUtf8EstIllisible() {
    // Étant donné un CSV encodé en Latin-1 (« Prénom »)
    byte[] latin1 = "Prénom\nAlice\n".getBytes(StandardCharsets.ISO_8859_1);

    assertThatThrownBy(() -> lecture.lire("liste.csv", latin1))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", LectureFichier.FICHIER_ILLISIBLE);
  }

  @Test
  void unClasseurAbimeEstIllisible() {
    byte[] abime = {'P', 'K', 3, 4, 0, 0, 0};

    assertThatThrownBy(() -> lecture.lire("notes.xlsx", abime))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", LectureFichier.FICHIER_ILLISIBLE);
  }

  @Test
  void unFichierSansLigneDeDonneesEstVide() {
    assertThatThrownBy(() -> lecture.lire("vide.csv", utf8("matricule;nom\n")))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", LectureFichier.FICHIER_VIDE);
    assertThatThrownBy(() -> lecture.lire("vide.csv", new byte[0]))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", LectureFichier.FICHIER_VIDE);
  }

  @Test
  void desEnTetesVidesOuEnDoubleSontRefuses() {
    assertThatThrownBy(() -> lecture.lire("a.csv", utf8("matricule;;nom\nA;B;C\n")))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", LectureFichier.ENTETES_INVALIDES);
    assertThatThrownBy(() -> lecture.lire("a.csv", utf8("nom;Nom\nA;B\n")))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", LectureFichier.ENTETES_INVALIDES);
  }
}
