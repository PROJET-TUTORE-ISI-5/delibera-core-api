package com.delibera.importation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.domaine.ColonneModele;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.service.LectureFichier.LigneLue;
import com.delibera.importation.service.LectureFichier.Tableau;
import com.delibera.importation.service.TraitementImport.LigneImport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Correspondance des colonnes (CU03, étape 3). */
class CorrespondanceColonnesTest {

  private static final List<ColonneModele> ETUDIANTS =
      TypeDonneesImport.ETUDIANTS_INSCRIPTIONS.getColonnes();

  @Test
  void laCorrespondanceIgnoreCasseAccentsEspacesEtReconnaitLesAlias() {
    // Étant donné des en-têtes écrits autrement que le modèle
    List<String> entetes = List.of("Matricule Etudiant", "NOM", "Prénoms", "Code niveau",
        "Filière", "Statut", "Remarque");

    // Quand on propose la correspondance
    Map<String, String> correspondance = CorrespondanceColonnes.proposer(entetes, ETUDIANTS);

    // Alors chaque colonne trouve son en-tête, et l'en-tête inconnu reste libre
    assertThat(correspondance).containsEntry("matricule", "Matricule Etudiant")
        .containsEntry("nom", "NOM")
        .containsEntry("prenom", "Prénoms")
        .containsEntry("niveau", "Code niveau")
        .containsEntry("filiere", "Filière")
        .containsEntry("statut", "Statut")
        .doesNotContainValue("Remarque");
    assertThat(CorrespondanceColonnes.manquantes(correspondance, ETUDIANTS)).isEmpty();
  }

  @Test
  void lesColonnesObligatoiresSansEnTeteSontSignalees() {
    Map<String, String> correspondance =
        CorrespondanceColonnes.proposer(List.of("matricule", "nom"), ETUDIANTS);

    assertThat(CorrespondanceColonnes.manquantes(correspondance, ETUDIANTS))
        .containsExactly("prenom", "niveau", "filiere", "statut");
  }

  @Test
  void uneCorrespondanceChoisieEstVerifiee() {
    List<String> entetes = List.of("mat", "nom", "prenom", "niveau", "filiere", "statut");
    Map<String, String> complete = Map.of("matricule", "mat", "nom", "nom", "prenom", "prenom",
        "niveau", "niveau", "filiere", "filiere", "statut", "statut");

    // Une correspondance complète est acceptée
    CorrespondanceColonnes.verifier(complete, entetes, ETUDIANTS);

    // Colonne inconnue, en-tête absent, en-tête utilisé deux fois, obligatoire manquante
    assertThatThrownBy(() -> CorrespondanceColonnes.verifier(Map.of("age", "nom"), entetes,
        ETUDIANTS)).hasFieldOrPropertyWithValue("code", "CORRESPONDANCE_INVALIDE");
    assertThatThrownBy(() -> CorrespondanceColonnes.verifier(Map.of("nom", "inconnu"), entetes,
        ETUDIANTS)).hasFieldOrPropertyWithValue("code", "CORRESPONDANCE_INVALIDE");
    assertThatThrownBy(() -> CorrespondanceColonnes.verifier(Map.of("nom", "nom",
        "prenom", "nom"), entetes, ETUDIANTS))
        .hasFieldOrPropertyWithValue("code", "CORRESPONDANCE_INVALIDE");
    assertThatThrownBy(() -> CorrespondanceColonnes.verifier(Map.of("nom", "nom"), entetes,
        ETUDIANTS))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", "COLONNE_OBLIGATOIRE_ABSENTE");
  }

  @Test
  void lesLignesSontRangeesParColonneDuModele() {
    // Étant donné un tableau dont les colonnes sont dans un autre ordre que le modèle
    Tableau tableau = new Tableau(List.of("nom", "mat"),
        List.of(new LigneLue(2, List.of("Exemple", "ETU-0001"))));

    // Quand on applique la correspondance
    List<LigneImport> lignes = CorrespondanceColonnes.lignes(tableau,
        Map.of("matricule", "mat", "nom", "nom"));

    // Alors chaque valeur est sous sa colonne du modèle ; une colonne absente vaut ""
    assertThat(lignes).hasSize(1);
    assertThat(lignes.getFirst().numero()).isEqualTo(2);
    assertThat(lignes.getFirst().valeur("matricule")).isEqualTo("ETU-0001");
    assertThat(lignes.getFirst().valeur("nom")).isEqualTo("Exemple");
    assertThat(lignes.getFirst().valeur("classe")).isEmpty();
  }

  @Test
  void chaqueModeleADesNomsDeColonnesUniquesEtNormalises() {
    for (TypeDonneesImport type : TypeDonneesImport.values()) {
      List<String> noms = type.getColonnes().stream().map(ColonneModele::nom).toList();
      assertThat(noms).as(type.name()).doesNotHaveDuplicates()
          .allMatch(nom -> nom.matches("[a-z_]+"));
      assertThat(type.getColonnes()).as(type.name()).anyMatch(ColonneModele::obligatoire);
    }
  }
}
