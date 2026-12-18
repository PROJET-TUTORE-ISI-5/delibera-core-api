package com.delibera.importation.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** Cycle de vie d'un import : attente de 24 heures, puis validation (décision 0009). */
class ImportFichierTest {

  private static final LocalDateTime TELEVERSE = LocalDateTime.of(2026, 12, 18, 10, 0);

  private ImportFichier enAttente() {
    return new ImportFichier(51L, TypeDonneesImport.NOTES, "notes.csv", "a".repeat(64),
        new byte[] {1, 2, 3}, 120, 2, TELEVERSE);
  }

  @Test
  void unImportEnAttenteExpireAuBoutDeVingtQuatreHeures() {
    // Étant donné un aperçu téléversé à 10 h
    ImportFichier fichier = enAttente();

    // Alors il se valide jusqu'à son expiration, plus après
    assertThat(fichier.expireLe()).isEqualTo(TELEVERSE.plusHours(24));
    fichier.verifierValidable(TELEVERSE.plusHours(23).plusMinutes(59));
    assertThatThrownBy(() -> fichier.verifierValidable(TELEVERSE.plusHours(24)))
        .isInstanceOf(RessourceIntrouvableException.class);
  }

  @Test
  void laValidationEffaceLeContenuEtNeSeRefaitPas() {
    // Étant donné un aperçu en attente
    ImportFichier fichier = enAttente();
    assertThat(fichier.getContenu()).containsExactly(1, 2, 3);

    // Quand on le valide
    fichier.valider(117, 1, 2, TELEVERSE.plusMinutes(5));

    // Alors le contenu est effacé, les compteurs enregistrés, et une seconde validation refusée
    assertThat(fichier.getStatut()).isEqualTo(StatutImport.VALIDE);
    assertThat(fichier.getContenu()).isNull();
    assertThat(fichier.expireLe()).isNull();
    assertThat(fichier.getNbImportees()).isEqualTo(117);
    assertThat(fichier.getNbExclues()).isEqualTo(1);
    assertThat(fichier.getNbAnomalies()).isEqualTo(2);
    assertThat(fichier.getDateValidation()).isEqualTo(TELEVERSE.plusMinutes(5));
    assertThatThrownBy(() -> fichier.verifierValidable(TELEVERSE.plusMinutes(6)))
        .isInstanceOf(ConflitException.class)
        .hasFieldOrPropertyWithValue("code", ImportFichier.IMPORT_DEJA_VALIDE);
  }

  @Test
  void leContenuNeSeModifiePasDeLExterieur() {
    byte[] contenu = {1, 2, 3};
    ImportFichier fichier = new ImportFichier(51L, TypeDonneesImport.NOTES, "notes.csv",
        "a".repeat(64), contenu, 1, 0, TELEVERSE);

    contenu[0] = 9;
    fichier.getContenu()[1] = 9;

    assertThat(fichier.getContenu()).containsExactly(1, 2, 3);
  }
}
