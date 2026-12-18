package com.delibera.importation.service;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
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
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.repository.InscriptionPedagogiqueRepository;
import com.delibera.importation.repository.NoteRepository;
import com.delibera.importation.service.TraitementImport.LigneImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Evaluation;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

/** Notes de la session normale et du rattrapage : contrôles, enregistrement, remplacement. */
class TraitementNotesTest {

  private static final Long ANNEE = 51L;
  private static final Instant MAINTENANT = Instant.parse("2027-01-25T10:00:00Z");

  private final ReferentielFictif ref = new ReferentielFictif();
  private final Enseignement algo = ref.maquetteInfo.getEnseignements().get(0);
  private final Enseignement prog = ref.maquetteInfo.getEnseignements().get(1);
  /** ETU-0001 (ING1) inscrit à EC-ALGO1 et EC-PROG1 ; ETU-0002 (ING2) à EC-ALGO1 en dette. */
  private final InscriptionAnnuelle alice = annuelle(101L, "ETU-0001", ref.ing1, ref.tc);
  private final InscriptionAnnuelle bruno = annuelle(102L, "ETU-0002", ref.ing2, ref.tc);
  private final InscriptionPedagogique aliceAlgo = pedagogique(201L, alice, algo,
      MotifInscriptionEC.NORMAL);
  private final InscriptionPedagogique aliceProg = pedagogique(202L, alice, prog,
      MotifInscriptionEC.NORMAL);
  private final InscriptionPedagogique brunoAlgo = pedagogique(203L, bruno, algo,
      MotifInscriptionEC.DETTE);
  private final AtomicLong identifiants = new AtomicLong(300L);

  private ReferentielService referentiel;
  private NoteRepository notes;
  private ControleAccesService acces;
  private AuditService audit;
  private TraitementNotes.Dependances dependances;

  @BeforeEach
  void preparer() {
    referentiel = mock(ReferentielService.class);
    InscriptionAnnuelleRepository annuelles = mock(InscriptionAnnuelleRepository.class);
    InscriptionPedagogiqueRepository pedagogiques = mock(InscriptionPedagogiqueRepository.class);
    notes = mock(NoteRepository.class);
    acces = mock(ControleAccesService.class);
    audit = mock(AuditService.class);
    when(referentiel.sessions(ANNEE)).thenReturn(List.of(ref.sessionNormale,
        ref.sessionRattrapage));
    when(referentiel.ecs()).thenReturn(List.of(ref.ecAlgo, ref.ecProg));
    when(referentiel.evaluation(any(), any(), any(), any())).thenAnswer(i -> avecId(
        new Evaluation(i.getArgument(0), i.getArgument(1), i.getArgument(2), i.getArgument(3)),
        identifiants.incrementAndGet()));
    when(annuelles.deMatricules(eq(ANNEE), anyCollection())).thenReturn(List.of(alice, bruno));
    when(pedagogiques.deInscriptions(anyCollection()))
        .thenReturn(List.of(aliceAlgo, aliceProg, brunoAlgo));
    when(notes.actives(anyCollection())).thenReturn(List.of());
    dependances = new TraitementNotes.Dependances(referentiel, annuelles, pedagogiques, notes,
        acces, audit, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
  }

  private List<LigneImport> notesValides() {
    return List.of(
        ligne(2, "ETU-0001", "ec-algo1", "cc", "", "", "12.5", "present"),
        ligne(3, "ETU-0001", "EC-ALGO1", "SN", "", "", "", "ABSENT"),
        ligne(4, "ETU-0001", "EC-PROG1", "SN", "Examen S1", "20/01/2027", "14", "PRESENT"),
        ligne(5, "ETU-0002", "EC-ALGO1", "SN", "", "", "9,75", "PRESENT"));
  }

  @Test
  void desNotesCoherentesSontEnregistreesAvecLeurEvaluation() {
    TraitementNotes traitement = new TraitementNotes.Normale(dependances);

    assertThat(traitement.controler(ANNEE, notesValides())).isEmpty();
    assertThat(traitement.enregistrer(7L, ANNEE, notesValides())).isEqualTo(4);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<Note>> enregistrees = ArgumentCaptor.forClass(List.class);
    verify(notes).saveAll(enregistrees.capture());
    assertThat(enregistrees.getValue())
        .extracting(n -> n.getInscriptionPedagogique().getId(),
            n -> n.getEvaluation().getLibelle(), Note::getValeur, Note::getStatut,
            Note::getOrigine, Note::getImportId, Note::isActive)
        .containsExactly(
            tuple(201L, "CC", new BigDecimal("12.5"), StatutNote.PRESENT, OrigineNote.IMPORT,
                7L, true),
            tuple(201L, "SN", null, StatutNote.ABSENT, OrigineNote.IMPORT, 7L, true),
            tuple(202L, "Examen S1", new BigDecimal("14"), StatutNote.PRESENT,
                OrigineNote.IMPORT, 7L, true),
            tuple(203L, "SN", new BigDecimal("9.75"), StatutNote.PRESENT, OrigineNote.IMPORT,
                7L, true));
    assertThat(enregistrees.getValue().getFirst().getDateSaisie())
        .isEqualTo(LocalDateTime.of(2027, 1, 25, 10, 0));
    // Une évaluation par type et libellé : le SN d'EC-ALGO1 sert aux deux étudiants
    verify(referentiel, times(3)).evaluation(any(), eq(ref.sessionNormale), any(), any());
    verify(referentiel).evaluation(type(prog, "SN"), ref.sessionNormale, "Examen S1",
        LocalDate.of(2027, 1, 20));
  }

  @Test
  void chaqueLigneFautiveEstSignaleeSurSaColonne() {
    List<AnomalieVue> anomalies = new TraitementNotes.Normale(dependances).controler(ANNEE,
        List.of(
            ligne(2, "ETU-0009", "EC-ALGO1", "SN", "", "", "10", "PRESENT"),
            ligne(3, "ETU-0001", "EC-XX", "SN", "", "", "10", "PRESENT"),
            ligne(4, "ETU-0002", "EC-PROG1", "SN", "", "", "10", "PRESENT"),
            ligne(5, "ETU-0001", "EC-ALGO1", "EXAM", "", "", "10", "PRESENT"),
            ligne(6, "ETU-0001", "EC-ALGO1", "RAT", "", "", "10", "PRESENT"),
            ligne(7, "ETU-0001", "EC-ALGO1", "TP", "", "", "10", "PRESENT"),
            ligne(8, "ETU-0001", "EC-ALGO1", "SN", "", "", "21", "PRESENT"),
            ligne(9, "ETU-0001", "EC-ALGO1", "SN", "", "", "dix", "PRESENT"),
            ligne(10, "ETU-0001", "EC-ALGO1", "SN", "", "", "10", "ABSENT"),
            ligne(11, "ETU-0001", "EC-ALGO1", "SN", "", "", "", "PRESENT"),
            ligne(12, "ETU-0001", "EC-ALGO1", "SN", "", "", "12.125", "PRESENT"),
            ligne(13, "ETU-0001", "EC-ALGO1", "SN", "", "", "", "MALADE"),
            ligne(14, "ETU-0001", "EC-ALGO1", "SN", "", "32/01/2027", "10", "PRESENT"),
            ligne(15, "ETU-0001", "EC-ALGO1", "SN", "", "", "10", "PRESENT"),
            ligne(16, "ETU-0001", "EC-ALGO1", "sn", "", "", "11", "PRESENT"),
            ligne(17, "ETU-0001", "EC-PROG1", "SN", "Examen", "2027-01-20", "11", "PRESENT"),
            ligne(18, "ETU-0002", "EC-ALGO1", "SN", "", "", "11", "PRESENT"),
            ligne(19, "ETU-0001", "EC-ALGO1", "CC", "", "2027-01-21", "11", "PRESENT"),
            ligne(20, "ETU-0002", "EC-ALGO1", "CC", "", "2027-01-22", "11", "PRESENT")));

    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::colonne,
            AnomalieVue::code)
        .containsExactly(
            tuple(2, "matricule", CodesAnomalie.ETUDIANT_NON_INSCRIT),
            tuple(3, "code_ec", CodesAnomalie.EC_INCONNU),
            tuple(4, "code_ec", CodesAnomalie.NON_INSCRIT_ENSEIGNEMENT),
            tuple(5, "type_evaluation", CodesAnomalie.TYPE_EVALUATION_INCONNU),
            tuple(6, "type_evaluation", CodesAnomalie.RAT_HORS_RATTRAPAGE),
            tuple(7, "type_evaluation", CodesAnomalie.TYPE_EVALUATION_ABSENT),
            tuple(8, "note", Note.NOTE_INVALIDE),
            tuple(9, "note", CodesAnomalie.NOMBRE_INVALIDE),
            tuple(10, "note", Note.NOTE_INVALIDE),
            tuple(11, "note", Note.NOTE_INVALIDE),
            tuple(12, "note", Note.NOTE_INVALIDE),
            tuple(13, "statut", CodesAnomalie.STATUT_NOTE_INCONNU),
            tuple(14, "date_evaluation", CodesAnomalie.DATE_INVALIDE),
            tuple(16, "evaluation", CodesAnomalie.DOUBLON_FICHIER),
            tuple(20, "date_evaluation", CodesAnomalie.DATE_EVALUATION_INCOHERENTE));
  }

  @Test
  void uneNoteActiveDeLaMemeEvaluationEstRemplaceeSansEtreEcrasee() {
    Evaluation sn = avecId(new Evaluation(type(algo, "SN"), ref.sessionNormale, "SN", null),
        40L);
    when(referentiel.evaluation(type(algo, "SN"), ref.sessionNormale, "SN", null))
        .thenReturn(sn);
    Note ancienne = avecId(new Note(aliceAlgo, sn, new BigDecimal("8"), StatutNote.PRESENT,
        OrigineNote.IMPORT, LocalDateTime.of(2027, 1, 22, 9, 0), 6L), 50L);
    when(notes.actives(anyCollection())).thenReturn(List.of(ancienne));

    new TraitementNotes.Normale(dependances).enregistrer(7L, ANNEE, List.of(
        ligne(2, "ETU-0001", "EC-ALGO1", "SN", "", "", "11", "PRESENT")));

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<Note>> enregistrees = ArgumentCaptor.forClass(List.class);
    InOrder ordre = inOrder(notes, audit);
    ordre.verify(notes).flush();
    ordre.verify(notes).saveAll(enregistrees.capture());
    ordre.verify(audit).journaliser(eq("NOTE_REMPLACEE"), eq("Note"), eq(50L), any(), any());
    Note nouvelle = enregistrees.getValue().getFirst();
    assertThat(ancienne.isActive()).isFalse();
    assertThat(ancienne.getValeur()).isEqualByComparingTo("8");
    assertThat(nouvelle.getNoteRemplacee()).isSameAs(ancienne);
    assertThat(nouvelle.isActive()).isTrue();
  }

  @Test
  void uneNoteIdentiqueALaNoteActiveEstIgnoree() {
    Evaluation sn = avecId(new Evaluation(type(algo, "SN"), ref.sessionNormale, "SN", null),
        40L);
    when(referentiel.evaluation(type(algo, "SN"), ref.sessionNormale, "SN", null))
        .thenReturn(sn);
    Note active = avecId(new Note(aliceAlgo, sn, new BigDecimal("11.00"), StatutNote.PRESENT,
        OrigineNote.IMPORT, LocalDateTime.of(2027, 1, 22, 9, 0), 6L), 50L);
    when(notes.actives(anyCollection())).thenReturn(List.of(active));

    int importees = new TraitementNotes.Normale(dependances).enregistrer(7L, ANNEE, List.of(
        ligne(2, "ETU-0001", "EC-ALGO1", "SN", "", "", "11", "PRESENT")));

    assertThat(importees).isEqualTo(1);
    assertThat(active.isActive()).isTrue();
    verify(notes).saveAll(List.of());
    verify(audit, never()).journaliser(any(), any(), any(), any(), any());
  }

  @Test
  void laDateDUneEvaluationEstLaPremiereDonneeDansLeFichier() {
    new TraitementNotes.Normale(dependances).enregistrer(7L, ANNEE, List.of(
        ligne(2, "ETU-0001", "EC-ALGO1", "SN", "", "", "11", "PRESENT"),
        ligne(3, "ETU-0002", "EC-ALGO1", "SN", "", "2027-01-20", "12", "PRESENT")));

    verify(referentiel).evaluation(type(algo, "SN"), ref.sessionNormale, "SN",
        LocalDate.of(2027, 1, 20));
  }

  @Test
  void leRattrapageNeConcerneQueLesEvaluationsRat() {
    TraitementNotes rattrapage = new TraitementNotes.Rattrapage(dependances);

    List<AnomalieVue> anomalies = rattrapage.controler(ANNEE, List.of(
        ligne(2, "ETU-0001", "EC-PROG1", "", "", "", "11", "PRESENT"),
        ligne(3, "ETU-0001", "EC-ALGO1", "", "", "", "11", "PRESENT")));

    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::colonne,
            AnomalieVue::code)
        .containsExactly(tuple(3, "code_ec", CodesAnomalie.TYPE_EVALUATION_ABSENT));
    rattrapage.enregistrer(8L, ANNEE, List.of(
        ligne(2, "ETU-0001", "EC-PROG1", "", "", "", "11", "PRESENT")));
    verify(referentiel).evaluation(type(prog, "Rattrapage"), ref.sessionRattrapage,
        "Rattrapage", null);
  }

  @Test
  void unRattrapageHorsDuPerimetreDeRattrapageSaisirEstSignale() {
    doThrow(new AccesRefuseException("Hors périmètre")).when(acces)
        .verifier("RATTRAPAGE_SAISIR", Cible.niveau(null, ref.cycle.getId(), ref.ing1.getId()));

    List<AnomalieVue> anomalies = new TraitementNotes.Rattrapage(dependances).controler(ANNEE,
        List.of(ligne(2, "ETU-0001", "EC-PROG1", "", "", "", "11", "PRESENT")));

    assertThat(anomalies).extracting(AnomalieVue::code)
        .containsExactly(CodesAnomalie.HORS_PERIMETRE);
  }

  @Test
  void sansSessionDefinieChaqueLigneEstSignalee() {
    when(referentiel.sessions(ANNEE)).thenReturn(List.of(ref.sessionNormale));

    List<AnomalieVue> anomalies = new TraitementNotes.Rattrapage(dependances).controler(ANNEE,
        List.of(ligne(2, "ETU-0001", "EC-PROG1", "", "", "", "11", "PRESENT")));

    assertThat(anomalies).extracting(AnomalieVue::colonne, AnomalieVue::code)
        .containsExactly(tuple(null, CodesAnomalie.SESSION_ABSENTE));
  }

  private static TypeEvaluation type(Enseignement enseignement, String libelle) {
    return enseignement.getTypesEvaluation().stream()
        .filter(t -> t.getLibelle().equals(libelle)).findFirst().orElseThrow();
  }

  private InscriptionAnnuelle annuelle(Long id, String matricule, Niveau niveau,
      Filiere filiere) {
    return avecId(new InscriptionAnnuelle(new Etudiant(matricule, "Test", "Fictif", null),
        ref.annee, new Placement(niveau, filiere, null, null), StatutInscription.NOUVEAU, null,
        null), id);
  }

  private static InscriptionPedagogique pedagogique(Long id, InscriptionAnnuelle annuelle,
      Enseignement enseignement, MotifInscriptionEC motif) {
    return avecId(new InscriptionPedagogique(annuelle, enseignement, motif, null), id);
  }

  private static LigneImport ligne(int numero, String matricule, String codeEc, String type,
      String evaluation, String date, String note, String statut) {
    Map<String, String> valeurs = new HashMap<>();
    valeurs.put("matricule", matricule);
    valeurs.put("code_ec", codeEc);
    valeurs.put("type_evaluation", type);
    valeurs.put("evaluation", evaluation);
    valeurs.put("date_evaluation", date);
    valeurs.put("note", note);
    valeurs.put("statut", statut);
    return new LigneImport(numero, valeurs);
  }
}
