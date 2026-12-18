package com.delibera.importation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.importation.service.TraitementImport.LigneImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.referentiel.domaine.UE;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Maquette : contrôles des lignes, regroupement en UE programmées, enregistrement (lot 3). */
class TraitementMaquetteTest {

  private static final Long ANNEE = 51L;

  private final ReferentielFictif ref = new ReferentielFictif();
  private ReferentielService referentiel;
  private ControleAccesService acces;
  private TraitementMaquette traitement;

  @BeforeEach
  void preparer() {
    referentiel = mock(ReferentielService.class);
    acces = mock(ControleAccesService.class);
    when(referentiel.semestres(ANNEE)).thenReturn(List.of(ref.s1, ref.s2));
    when(referentiel.niveaux()).thenReturn(List.of(ref.ing1, ref.ing2, ref.ing3));
    when(referentiel.filieres()).thenReturn(List.of(ref.tc, ref.isi));
    when(referentiel.specialites()).thenReturn(List.of(ref.gl));
    when(referentiel.ues()).thenReturn(List.of(ref.ueInfo));
    when(referentiel.ecs()).thenReturn(List.of(ref.ecAlgo, ref.ecProg));
    when(referentiel.maquettes(ANNEE)).thenReturn(List.of(ref.maquetteInfo));
    when(referentiel.ajouter(any(UE.class))).thenAnswer(i -> i.getArgument(0));
    when(referentiel.ajouter(any(EC.class))).thenAnswer(i -> i.getArgument(0));
    traitement = new TraitementMaquette(referentiel, acces);
  }

  /** UE-MAT1 en ING1 au S2 (rang) : EC-ANA1 en CC/SN, EC-ALGO1 (connu) en SN. */
  private static List<LigneImport> ueMathematiques() {
    return List.of(
        ligne(2, "2", "ing1", "tc", "", "ue-mat1", "Mathématiques 1", "EC-ANA1", "Analyse", "4",
            "cc", "30"),
        ligne(3, "S2", "ING1", "TC", "", "UE-MAT1", "Mathématiques 1", "EC-ANA1", "Analyse", "4",
            "SN", "70"),
        ligne(4, "S2", "ING1", "TC", "", "UE-MAT1", "Mathématiques 1", "EC-ALGO1",
            "Algorithmique", "2", "SN", "100,0"));
  }

  @Test
  void desLignesCoherentesNeProduisentAucuneAnomalie() {
    assertThat(traitement.controler(ANNEE, ueMathematiques())).isEmpty();
  }

  @Test
  void lesLignesDUneUeFormentUneMaquetteEnregistreeAvecLesNouveauxCodes() {
    int enregistrees = traitement.enregistrer(7L, ANNEE, ueMathematiques());

    assertThat(enregistrees).isEqualTo(3);
    ArgumentCaptor<UE> ue = ArgumentCaptor.forClass(UE.class);
    verify(referentiel).ajouter(ue.capture());
    assertThat(ue.getValue().getCodeUE()).isEqualTo("ue-mat1");
    ArgumentCaptor<EC> ec = ArgumentCaptor.forClass(EC.class);
    verify(referentiel).ajouter(ec.capture());
    assertThat(ec.getValue().getCodeEC()).isEqualTo("EC-ANA1");
    ArgumentCaptor<MaquetteUE> maquette = ArgumentCaptor.forClass(MaquetteUE.class);
    verify(referentiel).programmer(maquette.capture());
    MaquetteUE programmee = maquette.getValue();
    assertThat(programmee.getSemestre()).isSameAs(ref.s2);
    assertThat(programmee.getNiveau()).isSameAs(ref.ing1);
    assertThat(programmee.getFilieres()).containsExactly(ref.tc);
    assertThat(programmee.getEnseignements())
        .extracting(e -> e.getEc().getCodeEC(), Enseignement::getCredits)
        .containsExactly(tuple("EC-ANA1", 4), tuple("EC-ALGO1", 2));
    assertThat(programmee.getEnseignements().getFirst().getTypesEvaluation())
        .extracting(TypeEvaluation::getLibelle, TypeEvaluation::getPourcentage)
        .containsExactly(tuple("CC", new BigDecimal("30")), tuple("SN", new BigDecimal("70")));
    assertThat(programmee.getEnseignements().get(1).getEc()).isSameAs(ref.ecAlgo);
  }

  @Test
  void chaqueLigneFautiveEstSignaleeEtEcarteLesAutresLignesDeSonUe() {
    List<AnomalieVue> anomalies = traitement.controler(ANNEE, List.of(
        ligne(2, "S9", "ING1", "TC", "", "UE-A", "A", "EC-A", "A", "4", "SN", "100"),
        ligne(3, "S1", "ING1", "TC", "", "UE-B", "B", "EC-B1", "B", "quatre", "SN", "100"),
        ligne(4, "S1", "ING1", "TC", "", "UE-B", "B", "EC-B2", "B", "2", "SN", "100"),
        ligne(5, "S1", "ING1", "TC", "", "UE-C", "C", "EC-C", "C", "4", "EXAM", "100"),
        ligne(6, "S1", "ING1", "TC", "", "UE-D", "D", "EC-D", "D", "4", "SN", "100%")));

    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::colonne,
            AnomalieVue::code)
        .containsExactly(
            tuple(2, "semestre", CodesAnomalie.SEMESTRE_INCONNU),
            tuple(3, "credits", CodesAnomalie.NOMBRE_INVALIDE),
            tuple(4, "code_ue", CodesAnomalie.UE_INCOMPLETE),
            tuple(5, "type_evaluation", CodesAnomalie.TYPE_EVALUATION_INCONNU),
            tuple(6, "pourcentage", CodesAnomalie.NOMBRE_INVALIDE));
  }

  @Test
  void lesReglesDeLaMaquetteSontSignaleesSurToutesLesLignesDeLUe() {
    List<AnomalieVue> anomalies = traitement.controler(ANNEE, List.of(
        // Pourcentages : 30 + 60 ≠ 100
        ligne(2, "S1", "ING1", "TC", "", "UE-P", "P", "EC-P", "P", "4", "CC", "30"),
        ligne(3, "S1", "ING1", "TC", "", "UE-P", "P", "EC-P", "P", "4", "SN", "60"),
        // Crédits différents pour un même EC
        ligne(4, "S1", "ING1", "TC", "", "UE-Q", "Q", "EC-Q", "Q", "4", "CC", "40"),
        ligne(5, "S1", "ING1", "TC", "", "UE-Q", "Q", "EC-Q", "Q", "3", "SN", "60"),
        // Filière qui ne couvre pas le niveau
        ligne(6, "S1", "ING1", "ISI", "", "UE-R", "R", "EC-R", "R", "4", "SN", "100"),
        // UE déjà programmée à ce niveau et à ce semestre
        ligne(7, "S1", "ING1", "TC", "", "UE-INF1", "Info", "EC-ALGO1", "A", "4", "SN", "100")));

    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::code)
        .containsExactly(
            tuple(2, "POURCENTAGES_INVALIDES"),
            tuple(3, "POURCENTAGES_INVALIDES"),
            tuple(4, CodesAnomalie.CREDITS_INCOHERENTS),
            tuple(5, CodesAnomalie.CREDITS_INCOHERENTS),
            tuple(6, "FILIERE_NE_COUVRE_PAS_NIVEAU"),
            tuple(7, CodesAnomalie.MAQUETTE_EXISTANTE));
  }

  @Test
  void uneUePeutEtreDeclareeOptionnelleDeFaconCoherente() {
    List<LigneImport> optionnelle = List.of(
        avec(ligne(2, "S2", "ING1", "TC", "", "UE-OPT", "Option", "EC-O", "O", "2", "SN", "100"),
            "obligatoire", "non"));
    traitement.enregistrer(7L, ANNEE, optionnelle);
    ArgumentCaptor<MaquetteUE> maquette = ArgumentCaptor.forClass(MaquetteUE.class);
    verify(referentiel).programmer(maquette.capture());
    assertThat(maquette.getValue().isObligatoire()).isFalse();

    List<AnomalieVue> anomalies = traitement.controler(ANNEE, List.of(
        avec(ligne(2, "S2", "ING1", "TC", "", "UE-X", "X", "EC-X", "X", "2", "SN", "100"),
            "obligatoire", "peut-être"),
        avec(ligne(3, "S2", "ING1", "TC", "", "UE-Y", "Y", "EC-Y1", "Y", "2", "SN", "100"),
            "obligatoire", "OUI"),
        avec(ligne(4, "S2", "ING1", "TC", "", "UE-Y", "Y", "EC-Y2", "Y", "2", "SN", "100"),
            "obligatoire", "NON")));
    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::colonne,
            AnomalieVue::code)
        .containsExactly(
            tuple(2, "obligatoire", CodesAnomalie.OUI_NON_INVALIDE),
            tuple(3, "obligatoire", CodesAnomalie.OBLIGATOIRE_INCOHERENT),
            tuple(4, "obligatoire", CodesAnomalie.OBLIGATOIRE_INCOHERENT));
  }

  @Test
  void unNiveauHorsDuPerimetreEstSignaleSurChaqueLigne() {
    doThrow(new AccesRefuseException("Hors périmètre")).when(acces)
        .verifier(eq("DONNEES_IMPORTER"), eq(Cible.niveau(null, ref.cycle.getId(),
            ref.ing1.getId())));

    List<AnomalieVue> anomalies = traitement.controler(ANNEE, ueMathematiques());

    assertThat(anomalies).extracting(AnomalieVue::code).containsExactly(
        CodesAnomalie.HORS_PERIMETRE, CodesAnomalie.HORS_PERIMETRE,
        CodesAnomalie.HORS_PERIMETRE);
    verify(referentiel, never()).programmer(any());
  }

  private static LigneImport avec(LigneImport ligne, String colonne, String valeur) {
    Map<String, String> valeurs = new HashMap<>(ligne.valeurs());
    valeurs.put(colonne, valeur);
    return new LigneImport(ligne.numero(), valeurs);
  }

  private static LigneImport ligne(int numero, String semestre, String niveau, String filiere,
      String specialite, String codeUe, String libelleUe, String codeEc, String libelleEc,
      String credits, String type, String pourcentage) {
    Map<String, String> valeurs = new HashMap<>();
    valeurs.put("semestre", semestre);
    valeurs.put("niveau", niveau);
    valeurs.put("filiere", filiere);
    valeurs.put("specialite", specialite);
    valeurs.put("code_ue", codeUe);
    valeurs.put("libelle_ue", libelleUe);
    valeurs.put("code_ec", codeEc);
    valeurs.put("libelle_ec", libelleEc);
    valeurs.put("credits", credits);
    valeurs.put("type_evaluation", type);
    valeurs.put("pourcentage", pourcentage);
    return new LigneImport(numero, valeurs);
  }
}
