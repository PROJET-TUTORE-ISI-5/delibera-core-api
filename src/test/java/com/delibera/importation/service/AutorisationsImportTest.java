package com.delibera.importation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.repository.ImportFichierRepository;
import java.util.EnumSet;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;

/** Permission selon le type de données (SPEC M5, sections 3 et 9). */
class AutorisationsImportTest {

  private final ImportFichierRepository imports = mock(ImportFichierRepository.class);
  private final AutorisationsImport autorisations = new AutorisationsImport(imports);

  private static Authentication avec(String... permissions) {
    return new TestingAuthenticationToken("1", null, permissions);
  }

  @Test
  void rattrapageSaisirNeDonneQueLesNotesDeRattrapage() {
    assertThat(AutorisationsImport.typesAutorises(avec("RATTRAPAGE_SAISIR")))
        .containsExactly(TypeDonneesImport.NOTES_RATTRAPAGE);
    assertThat(AutorisationsImport.typesAutorises(avec("DONNEES_IMPORTER")))
        .doesNotContain(TypeDonneesImport.NOTES_RATTRAPAGE)
        .hasSize(TypeDonneesImport.values().length - 1);
    assertThat(AutorisationsImport.typesAutorises(avec("DONNEES_IMPORTER", "RATTRAPAGE_SAISIR")))
        .isEqualTo(EnumSet.allOf(TypeDonneesImport.class));
    assertThat(AutorisationsImport.typesAutorises(null)).isEmpty();
  }

  @Test
  void unImportSeTraiteAvecLaPermissionDeSonType() {
    // Étant donné un import de notes de rattrapage
    when(imports.typeDe(1L)).thenReturn(Optional.of(TypeDonneesImport.NOTES_RATTRAPAGE));

    assertThat(autorisations.peutTraiter(1L, avec("RATTRAPAGE_SAISIR"))).isTrue();
    assertThat(autorisations.peutTraiter(1L, avec("DONNEES_IMPORTER"))).isFalse();
  }

  @Test
  void unImportInconnuEstLaisseAuServiceSiLUtilisateurPeutImporter() {
    when(imports.typeDe(2L)).thenReturn(Optional.empty());

    assertThat(autorisations.peutTraiter(2L, avec("DONNEES_IMPORTER"))).isTrue();
    assertThat(autorisations.peutTraiter(2L, avec("AUDIT_CONSULTER"))).isFalse();
  }
}
