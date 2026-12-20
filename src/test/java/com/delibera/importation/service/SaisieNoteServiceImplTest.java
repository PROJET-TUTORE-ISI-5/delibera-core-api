package com.delibera.importation.service;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.MotifInscriptionEC;
import com.delibera.importation.domaine.Note;
import com.delibera.importation.domaine.OrigineNote;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.importation.domaine.StatutNote;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.importation.repository.InscriptionPedagogiqueRepository;
import com.delibera.importation.repository.NoteRepository;
import com.delibera.importation.service.SaisieNoteService.NoteSaisie;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Evaluation;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

/** Saisie manuelle d'une note : première note, correction, note identique, refus. */
class SaisieNoteServiceImplTest {

  private static final Long ECOLE = 3L;
  private static final Instant MAINTENANT = Instant.parse("2027-01-25T10:00:00Z");

  private final ReferentielFictif ref = new ReferentielFictif();
  private final Enseignement algo = ref.maquetteInfo.getEnseignements().get(0);
  private final Enseignement prog = ref.maquetteInfo.getEnseignements().get(1);
  private final InscriptionPedagogique aliceAlgo = ecole(avecId(new InscriptionPedagogique(
      avecId(new InscriptionAnnuelle(new Etudiant("ETU-0001", "Test", "Fictif", null), ref.annee,
          new Placement(ref.ing1, ref.tc, null, null), StatutInscription.NOUVEAU, null, null),
          101L), algo, MotifInscriptionEC.NORMAL, null), 201L));
  private final Evaluation snAlgo = ecole(avecId(new Evaluation(type(algo, "SN"),
      ref.sessionNormale, "SN", null), 41L));
  private final Evaluation ratProg = ecole(avecId(new Evaluation(type(prog, "Rattrapage"),
      ref.sessionRattrapage, "Rattrapage", null), 42L));

  private InscriptionPedagogiqueRepository pedagogiques;
  private NoteRepository notes;
  private ReferentielService referentiel;
  private ControleAccesService acces;
  private AuditService audit;
  private SaisieNoteServiceImpl service;

  @BeforeEach
  void preparer() {
    pedagogiques = mock(InscriptionPedagogiqueRepository.class);
    notes = mock(NoteRepository.class);
    referentiel = mock(ReferentielService.class);
    acces = mock(ControleAccesService.class);
    audit = mock(AuditService.class);
    when(pedagogiques.findById(201L)).thenReturn(Optional.of(aliceAlgo));
    when(referentiel.evaluationParId(41L)).thenReturn(snAlgo);
    when(referentiel.evaluationParId(42L)).thenReturn(ratProg);
    when(notes.actives(anyCollection())).thenReturn(List.of());
    when(notes.save(any())).thenAnswer(i -> avecId(i.getArgument(0), 600L));
    ContexteEcole.definir(ECOLE);
    service = new SaisieNoteServiceImpl(pedagogiques, notes, referentiel, acces, audit,
        Clock.fixed(MAINTENANT, ZoneOffset.UTC));
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  @Test
  void unePremiereNoteEstSaisieEtJournalisee() {
    NoteSaisie note = service.saisir(201L, 41L, new BigDecimal("13.5"), StatutNote.PRESENT);

    assertThat(note.creee()).isTrue();
    assertThat(note.origine()).isEqualTo(OrigineNote.SAISIE);
    assertThat(note.dateSaisie()).isEqualTo(LocalDateTime.of(2027, 1, 25, 10, 0));
    assertThat(note.noteRemplaceeId()).isNull();
    verify(acces).verifier("NOTE_SAISIR",
        Cible.niveau(null, ref.cycle.getId(), ref.ing1.getId()));
    verify(audit).journaliser(eq("NOTE_SAISIE"), eq("Note"), eq(600L), isNull(), any());
  }

  @Test
  void uneCorrectionRemplaceLaNoteActiveSansLaModifier() {
    Note active = avecId(new Note(aliceAlgo, snAlgo, new BigDecimal("8"), StatutNote.PRESENT,
        OrigineNote.IMPORT, LocalDateTime.of(2027, 1, 22, 9, 0), 6L), 500L);
    when(notes.actives(anyCollection())).thenReturn(List.of(active));

    NoteSaisie note = service.saisir(201L, 41L, new BigDecimal("12"), StatutNote.PRESENT);

    assertThat(note.creee()).isTrue();
    assertThat(note.noteRemplaceeId()).isEqualTo(500L);
    assertThat(active.isActive()).isFalse();
    assertThat(active.getValeur()).isEqualByComparingTo("8");
    InOrder ordre = inOrder(notes);
    ordre.verify(notes).flush();
    ordre.verify(notes).save(any());
    verify(audit).journaliser(eq("NOTE_REMPLACEE"), eq("Note"), eq(500L), any(), any());
  }

  @Test
  void uneNoteIdentiqueNeCreeRien() {
    Note active = avecId(new Note(aliceAlgo, snAlgo, null, StatutNote.ABSENT,
        OrigineNote.IMPORT, LocalDateTime.of(2027, 1, 22, 9, 0), 6L), 500L);
    when(notes.actives(anyCollection())).thenReturn(List.of(active));

    NoteSaisie note = service.saisir(201L, 41L, null, StatutNote.ABSENT);

    assertThat(note.creee()).isFalse();
    assertThat(note.id()).isEqualTo(500L);
    verify(notes, never()).save(any());
    verify(audit, never()).journaliser(any(), any(), any(), any(), any());
  }

  @Test
  void uneNoteDeRattrapageExigeRattrapageSaisir() {
    doThrow(new AccesRefuseException("Permission absente")).when(acces)
        .verifier(eq("RATTRAPAGE_SAISIR"), any());

    assertThatThrownBy(() -> service.saisir(201L, 42L, new BigDecimal("11"),
        StatutNote.PRESENT)).isInstanceOf(AccesRefuseException.class);
    verify(notes, never()).save(any());
  }

  @Test
  void lesRefusSontSignales() {
    // Évaluation d'un autre enseignement (le rattrapage de EC-PROG1)
    assertThatThrownBy(() -> service.saisir(201L, 42L, new BigDecimal("11"),
        StatutNote.PRESENT)).isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo(Note.NOTE_INCOHERENTE);
    // Valeur hors de 0 à 20
    assertThatThrownBy(() -> service.saisir(201L, 41L, new BigDecimal("21"),
        StatutNote.PRESENT)).isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo(Note.NOTE_INVALIDE);
    // Inscription d'une autre école
    ReflectionTestUtils.setField(aliceAlgo, "ecoleId", 4L);
    assertThatThrownBy(() -> service.saisir(201L, 41L, new BigDecimal("12"),
        StatutNote.PRESENT)).isInstanceOf(RessourceIntrouvableException.class);
    // Année clôturée
    ReflectionTestUtils.setField(aliceAlgo, "ecoleId", ECOLE);
    ref.annee.cloturer();
    assertThatThrownBy(() -> service.saisir(201L, 41L, new BigDecimal("12"),
        StatutNote.PRESENT)).isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo(ImportServiceImpl.ANNEE_NON_OUVERTE);
  }

  private static TypeEvaluation type(Enseignement enseignement, String libelle) {
    return enseignement.getTypesEvaluation().stream()
        .filter(t -> t.getLibelle().equals(libelle)).findFirst().orElseThrow();
  }

  private static <T> T ecole(T entite) {
    ReflectionTestUtils.setField(entite, "ecoleId", ECOLE);
    return entite;
  }
}
