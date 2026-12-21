package com.delibera.importation.service;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.MotifInscriptionEC;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.repository.InscriptionPedagogiqueRepository;
import com.delibera.importation.service.TraitementImport.LigneImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionEnseignement;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionTypeEvaluation;
import com.delibera.referentiel.domaine.NatureEvaluation;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.UE;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Inscriptions aux enseignements : rattachement, contrôles, enregistrement (lot 3). */
class TraitementInscriptionsPedagogiquesTest {

  private static final Long ANNEE = 51L;

  private final ReferentielFictif ref = new ReferentielFictif();
  /** ETU-0001 en ING1 TC, ETU-0002 en ING2 TC, ETU-0003 en ING3 ISI. */
  private final InscriptionAnnuelle alice = inscription(101L, "ETU-0001", ref.ing1, ref.tc);
  private final InscriptionAnnuelle bruno = inscription(102L, "ETU-0002", ref.ing2, ref.tc);
  private final InscriptionAnnuelle chloe = inscription(103L, "ETU-0003", ref.ing3, ref.isi);
  private final List<MaquetteUE> maquettes = new ArrayList<>(List.of(ref.maquetteInfo));
  private InscriptionPedagogiqueRepository inscriptions;
  private ControleAccesService acces;
  private DettesOuvertes dettes;
  private TraitementInscriptionsPedagogiques traitement;

  @BeforeEach
  void preparer() {
    ReferentielService referentiel = mock(ReferentielService.class);
    InscriptionAnnuelleRepository annuelles = mock(InscriptionAnnuelleRepository.class);
    inscriptions = mock(InscriptionPedagogiqueRepository.class);
    acces = mock(ControleAccesService.class);
    dettes = mock(DettesOuvertes.class);
    when(referentiel.maquettes(ANNEE)).thenReturn(maquettes);
    when(annuelles.deMatricules(eq(ANNEE), anyCollection()))
        .thenReturn(List.of(alice, bruno, chloe));
    when(inscriptions.couples(anyCollection())).thenReturn(List.of());
    traitement = new TraitementInscriptionsPedagogiques(referentiel, annuelles, inscriptions,
        acces, dettes);
  }

  @Test
  void lesInscriptionsNormalesEtLesDettesSontRattacheesASonEnseignement() {
    List<LigneImport> lignes = List.of(
        ligne(2, "ETU-0001", "EC-ALGO1", "NORMAL"),
        ligne(3, "ETU-0001", "ec-prog1", "normal"),
        ligne(4, "ETU-0002", "EC-ALGO1", "DETTE"),
        ligne(5, "ETU-0003", "EC-PROG1", "DETTE"));

    assertThat(traitement.controler(ANNEE, lignes)).isEmpty();
    assertThat(traitement.enregistrer(7L, ANNEE, lignes)).isEqualTo(4);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<InscriptionPedagogique>> enregistrees =
        ArgumentCaptor.forClass(List.class);
    verify(inscriptions).saveAll(enregistrees.capture());
    assertThat(enregistrees.getValue())
        .extracting(i -> i.getInscriptionAnnuelle().getId(), i -> i.getEnseignement().getId(),
            InscriptionPedagogique::getMotif, InscriptionPedagogique::getImportId)
        .containsExactly(
            tuple(101L, 91L, MotifInscriptionEC.NORMAL, 7L),
            tuple(101L, 92L, MotifInscriptionEC.NORMAL, 7L),
            tuple(102L, 91L, MotifInscriptionEC.DETTE, 7L),
            tuple(103L, 92L, MotifInscriptionEC.DETTE, 7L));
    // Sans historique dans Delibera : reprises acceptées sans lien (décision 0017)
    assertThat(enregistrees.getValue()).extracting(InscriptionPedagogique::getDetteId)
        .containsOnlyNulls();
  }

  @Test
  void uneRepriseEstRattacheeASaDetteEtRefuseeSiLHistoriqueNeLaConnaitPas() {
    // Bruno doit EC-ALGO1 (dette 900) ; Chloé a un historique sans dette sur EC-PROG1
    when(dettes.ouvertes(eq(ref.annee.getDateDebut()), anyCollection())).thenReturn(Map.of(
        202L, new DettesOuvertes.DettesEtudiant(Map.of(ref.ecAlgo.getId(), 900L)),
        203L, new DettesOuvertes.DettesEtudiant(Map.of())));

    assertThat(traitement.controler(ANNEE, List.of(
            ligne(2, "ETU-0002", "EC-ALGO1", "DETTE"),
            ligne(3, "ETU-0003", "EC-PROG1", "DETTE"))))
        .extracting(AnomalieVue::ligne, AnomalieVue::colonne, AnomalieVue::code)
        .containsExactly(tuple(3, "code_ec", CodesAnomalie.DETTE_INCONNUE));

    traitement.enregistrer(7L, ANNEE, List.of(ligne(2, "ETU-0002", "EC-ALGO1", "DETTE")));
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<InscriptionPedagogique>> enregistrees =
        ArgumentCaptor.forClass(List.class);
    verify(inscriptions).saveAll(enregistrees.capture());
    assertThat(enregistrees.getValue()).extracting(InscriptionPedagogique::getDetteId)
        .containsExactly(900L);
  }

  @Test
  void chaqueLigneFautiveEstSignaleeSurSaColonne() {
    when(inscriptions.couples(anyCollection())).thenReturn(List.of("101|92"));

    List<AnomalieVue> anomalies = traitement.controler(ANNEE, List.of(
        ligne(2, "ETU-0009", "EC-ALGO1", "NORMAL"),
        ligne(3, "ETU-0001", "EC-XX", "NORMAL"),
        ligne(4, "ETU-0001", "EC-ALGO1", "RATTRAPAGE"),
        ligne(5, "ETU-0003", "EC-ALGO1", "NORMAL"),
        ligne(6, "ETU-0001", "EC-ALGO1", "NORMAL"),
        ligne(7, "ETU-0001", "EC-ALGO1", "NORMAL"),
        ligne(8, "ETU-0001", "EC-PROG1", "NORMAL"),
        ligne(9, "ETU-0001", "EC-PROG1", "DETTE")));

    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::colonne,
            AnomalieVue::code)
        .containsExactly(
            tuple(2, "matricule", CodesAnomalie.ETUDIANT_NON_INSCRIT),
            tuple(3, "code_ec", CodesAnomalie.EC_INCONNU),
            tuple(4, "motif", CodesAnomalie.MOTIF_INCONNU),
            tuple(5, "code_ec", CodesAnomalie.ENSEIGNEMENT_INTROUVABLE),
            tuple(7, "code_ec", CodesAnomalie.DOUBLON_FICHIER),
            tuple(8, "code_ec", CodesAnomalie.INSCRIPTION_PEDAGOGIQUE_EXISTANTE),
            tuple(9, "code_ec", CodesAnomalie.ENSEIGNEMENT_INTROUVABLE));
  }

  @Test
  void unEcProgrammeDeuxFoisHorsDuNiveauRendLaDetteAmbigue() {
    maquettes.add(avecId(new MaquetteUE(avecId(new UE("UE-ALG2", "Algorithmique 2"), 62L),
        ref.ing1, ref.s2, true, List.of(ref.tc), List.of(),
        List.of(new DefinitionEnseignement(ref.ecAlgo, 2, List.of(
            new DefinitionTypeEvaluation(NatureEvaluation.SN, "SN", new BigDecimal("100")))))),
        82L));

    List<AnomalieVue> anomalies = traitement.controler(ANNEE, List.of(
        ligne(2, "ETU-0002", "EC-ALGO1", "DETTE")));

    assertThat(anomalies).extracting(AnomalieVue::code)
        .containsExactly(CodesAnomalie.ENSEIGNEMENT_AMBIGU);
  }

  @Test
  void unEtudiantHorsDuPerimetreEstSignale() {
    doThrow(new AccesRefuseException("Hors périmètre")).when(acces)
        .verifier("DONNEES_IMPORTER", Cible.niveau(null, ref.cycle.getId(), ref.ing1.getId()));

    List<AnomalieVue> anomalies = traitement.controler(ANNEE, List.of(
        ligne(2, "ETU-0001", "EC-ALGO1", "NORMAL"),
        ligne(3, "ETU-0002", "EC-ALGO1", "DETTE")));

    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::code)
        .containsExactly(tuple(2, CodesAnomalie.HORS_PERIMETRE));
  }

  @Test
  void uneInscriptionHorsDuNiveauAttenduEstRefusee() {
    // NORMAL hors du niveau de l'étudiant ; DETTE dans son propre niveau
    assertThatThrownBy(() -> new InscriptionPedagogique(bruno,
        ref.maquetteInfo.getEnseignements().getFirst(), MotifInscriptionEC.NORMAL, null))
        .isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo(InscriptionPedagogique.ENSEIGNEMENT_INCOHERENT);
    assertThatThrownBy(() -> new InscriptionPedagogique(alice,
        ref.maquetteInfo.getEnseignements().getFirst(), MotifInscriptionEC.DETTE, null))
        .isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo(InscriptionPedagogique.ENSEIGNEMENT_INCOHERENT);
  }

  private InscriptionAnnuelle inscription(Long id, String matricule, Niveau niveau,
      Filiere filiere) {
    Etudiant etudiant = avecId(new Etudiant(matricule, "Test", "Fictif", null), id + 100);
    return avecId(new InscriptionAnnuelle(etudiant, ref.annee,
        new Placement(niveau, filiere, null, null), StatutInscription.NOUVEAU, null, null), id);
  }

  private static LigneImport ligne(int numero, String matricule, String codeEc, String motif) {
    return new LigneImport(numero, Map.of("matricule", matricule, "code_ec", codeEc, "motif",
        motif));
  }
}
