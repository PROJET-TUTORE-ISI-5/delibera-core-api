package com.delibera.importation.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.fixtures.ReferentielFictif;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Invariants de l'inscription annuelle (SPEC M5, section 7). */
class InscriptionAnnuelleTest {

  private final ReferentielFictif ref = new ReferentielFictif();
  private final Etudiant etudiant = new Etudiant(" ETU-0001 ", "Exemple", "Alice", 1001L);

  @Test
  void uneInscriptionCoherenteGardeSaPlaceEtSaProvenance() {
    InscriptionAnnuelle inscription = new InscriptionAnnuelle(etudiant, ref.annee,
        new Placement(ref.ing1, ref.tc, null, ref.ing1A), StatutInscription.NOUVEAU,
        LocalDate.of(2026, 10, 1), 1001L);

    assertThat(inscription.getNiveau()).isSameAs(ref.ing1);
    assertThat(inscription.getClasse()).isSameAs(ref.ing1A);
    assertThat(inscription.getImportId()).isEqualTo(1001L);
    assertThat(etudiant.getMatricule()).isEqualTo("ETU-0001");
    assertThat(etudiant.getNomComplet()).isEqualTo("Alice Exemple");
  }

  @Test
  void laFiliereDoitCouvrirLeNiveau() {
    assertThatThrownBy(() -> InscriptionAnnuelle.verifier(ref.annee,
        new Placement(ref.ing3, ref.tc, null, null)))
        .isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo(InscriptionAnnuelle.FILIERE_NE_COUVRE_PAS_NIVEAU);
  }

  @Test
  void laSpecialiteDoitAppartenirALaFiliere() {
    assertThatThrownBy(() -> InscriptionAnnuelle.verifier(ref.annee,
        new Placement(ref.ing1, ref.tc, ref.gl, null)))
        .extracting("code").isEqualTo(InscriptionAnnuelle.SPECIALITE_HORS_FILIERE);
    InscriptionAnnuelle.verifier(ref.annee, new Placement(ref.ing3, ref.isi, ref.gl, null));
  }

  @Test
  void laClasseDoitCorrespondreAuNiveauALaFiliereEtALaSpecialite() {
    // ING1-A est une classe de ING1, TC, sans spécialité
    assertThatThrownBy(() -> InscriptionAnnuelle.verifier(ref.annee,
        new Placement(ref.ing2, ref.tc, null, ref.ing1A)))
        .extracting("code").isEqualTo(InscriptionAnnuelle.CLASSE_INCOHERENTE);
  }
}
