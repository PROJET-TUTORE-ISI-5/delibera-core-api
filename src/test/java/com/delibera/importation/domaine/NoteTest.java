package com.delibera.importation.domaine;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Evaluation;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** Note : valeur selon le statut, évaluation de l'enseignement, remplacement sans écrasement. */
class NoteTest {

  private static final LocalDateTime SAISIE = LocalDateTime.of(2027, 1, 25, 10, 0);

  private final ReferentielFictif ref = new ReferentielFictif();
  private final Enseignement algo = ref.maquetteInfo.getEnseignements().get(0);
  private final Enseignement prog = ref.maquetteInfo.getEnseignements().get(1);
  private final InscriptionAnnuelle annuelle = avecId(new InscriptionAnnuelle(
      new Etudiant("ETU-0001", "Test", "Fictif", null), ref.annee,
      new Placement(ref.ing1, ref.tc, null, null), StatutInscription.NOUVEAU, null, null), 101L);
  private final InscriptionPedagogique inscription = avecId(new InscriptionPedagogique(
      annuelle, algo, MotifInscriptionEC.NORMAL, null), 201L);
  private final Evaluation snAlgo = avecId(new Evaluation(algo.getTypesEvaluation().get(1),
      ref.sessionNormale, "SN", null), 40L);

  @Test
  void laValeurDependDuStatut() {
    assertThat(Note.valeurInvalide(new BigDecimal("0"), StatutNote.PRESENT)).isEmpty();
    assertThat(Note.valeurInvalide(new BigDecimal("20.00"), StatutNote.PRESENT)).isEmpty();
    assertThat(Note.valeurInvalide(new BigDecimal("12.50"), StatutNote.PRESENT)).isEmpty();
    assertThat(Note.valeurInvalide(null, StatutNote.ABSENT_JUSTIFIE)).isEmpty();
    assertThat(Note.valeurInvalide(new BigDecimal("20.01"), StatutNote.PRESENT)).isPresent();
    assertThat(Note.valeurInvalide(new BigDecimal("-1"), StatutNote.PRESENT)).isPresent();
    assertThat(Note.valeurInvalide(new BigDecimal("12.125"), StatutNote.PRESENT)).isPresent();
    assertThat(Note.valeurInvalide(null, StatutNote.PRESENT)).isPresent();
    assertThat(Note.valeurInvalide(new BigDecimal("0"), StatutNote.FRAUDE)).isPresent();
  }

  @Test
  void unMemeResultatCompareLaValeurALEchellePresEtLeStatut() {
    Note note = new Note(inscription, snAlgo, new BigDecimal("12.50"), StatutNote.PRESENT,
        OrigineNote.IMPORT, SAISIE, null);
    Note absence = new Note(inscription, snAlgo, null, StatutNote.ABSENT, OrigineNote.IMPORT,
        SAISIE, null);

    assertThat(note.memeResultat(new BigDecimal("12.5"), StatutNote.PRESENT)).isTrue();
    assertThat(note.memeResultat(new BigDecimal("12.75"), StatutNote.PRESENT)).isFalse();
    assertThat(absence.memeResultat(null, StatutNote.ABSENT)).isTrue();
    assertThat(absence.memeResultat(null, StatutNote.ABSENT_JUSTIFIE)).isFalse();
  }

  @Test
  void uneNoteNePortePasSurUnAutreEnseignement() {
    Evaluation snProg = new Evaluation(prog.getTypesEvaluation().getFirst(), ref.sessionNormale,
        "SN", null);

    assertThatThrownBy(() -> new Note(inscription, snProg, new BigDecimal("10"),
        StatutNote.PRESENT, OrigineNote.IMPORT, SAISIE, null))
        .isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo(Note.NOTE_INCOHERENTE);
  }

  @Test
  void unRemplacementDesactiveLAncienneNoteSansLaModifier() {
    Note ancienne = new Note(inscription, snAlgo, new BigDecimal("8"), StatutNote.PRESENT,
        OrigineNote.IMPORT, SAISIE, 6L);
    Note nouvelle = new Note(inscription, snAlgo, null, StatutNote.ABSENT, OrigineNote.SAISIE,
        SAISIE.plusDays(1), null);

    ancienne.remplacerPar(nouvelle);

    assertThat(ancienne.isActive()).isFalse();
    assertThat(ancienne.getValeur()).isEqualByComparingTo("8");
    assertThat(ancienne.getStatut()).isEqualTo(StatutNote.PRESENT);
    assertThat(nouvelle.isActive()).isTrue();
    assertThat(nouvelle.getNoteRemplacee()).isSameAs(ancienne);
    // Une note inactive n'est pas remplacée une seconde fois
    Note troisieme = new Note(inscription, snAlgo, new BigDecimal("9"), StatutNote.PRESENT,
        OrigineNote.SAISIE, SAISIE.plusDays(2), null);
    assertThatThrownBy(() -> ancienne.remplacerPar(troisieme))
        .isInstanceOf(IllegalStateException.class);
  }
}
