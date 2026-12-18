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
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.domaine.OrigineAcquis;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.importation.repository.AcquisECRepository;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.service.TraitementImport.LigneImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Acquis des années antérieures et équivalences : rattachement, contrôles, enregistrement. */
class TraitementAcquisTest {

  private final ReferentielFictif ref = new ReferentielFictif();
  /** L'année de l'import est 2026-2027 (51) ; 2025-2026 a la maquette de l'informatique. */
  private final AnneeAcademique annee2025 = annee("2025-2026", 2025, 52L);
  private final AnneeAcademique annee2024 = annee("2024-2025", 2024, 53L);
  private final AnneeAcademique annee2027 = annee("2027-2028", 2027, 54L);
  private final InscriptionAnnuelle alice = inscription(101L, 201L, "ETU-0001", ref.ing2, ref.tc);
  private final InscriptionAnnuelle bruno = inscription(102L, 202L, "ETU-0002", ref.ing3, ref.isi);
  private ReferentielService referentiel;
  private AcquisECRepository acquis;
  private ControleAccesService acces;
  private TraitementAcquis traitement;

  @BeforeEach
  void preparer() {
    referentiel = mock(ReferentielService.class);
    InscriptionAnnuelleRepository annuelles = mock(InscriptionAnnuelleRepository.class);
    acquis = mock(AcquisECRepository.class);
    acces = mock(ControleAccesService.class);
    when(referentiel.annees()).thenReturn(List.of(annee2024, annee2025, ref.annee, annee2027));
    when(referentiel.ecs()).thenReturn(List.of(ref.ecAlgo, ref.ecProg));
    when(referentiel.maquettes(annee2025.getId())).thenReturn(List.of(ref.maquetteInfo));
    when(annuelles.deMatricules(eq(ref.annee.getId()), anyCollection()))
        .thenReturn(List.of(alice, bruno));
    when(acquis.couples(anyCollection())).thenReturn(List.of());
    traitement = new TraitementAcquis(referentiel, annuelles, acquis, acces);
  }

  @Test
  void lesAcquisSontEnregistresAvecLeurAnneeEtLeurOrigine() {
    int importes = traitement.enregistrer(7L, ref.annee.getId(), List.of(
        ligne(2, "ETU-0001", "EC-ALGO1", "2025-2026", "4", "IMPORT_HISTORIQUE", "10/07/2026"),
        ligne(3, "ETU-0002", "ec-prog1", "2024-2025", "5", "equivalence", "")));

    assertThat(importes).isEqualTo(2);
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<AcquisEC>> captes = ArgumentCaptor.forClass(List.class);
    verify(acquis).saveAll(captes.capture());
    assertThat(captes.getValue())
        .extracting(a -> a.getEtudiant().getMatricule(), a -> a.getEc().getCodeEC(),
            a -> a.getAnneeAcademique().getCode(), AcquisEC::getCredits, AcquisEC::getOrigine,
            AcquisEC::getDateAcquisition, AcquisEC::getImportId)
        .containsExactly(
            tuple("ETU-0001", "EC-ALGO1", "2025-2026", 4, OrigineAcquis.IMPORT_HISTORIQUE,
                LocalDate.of(2026, 7, 10), 7L),
            // Sans date, l'acquis date de la fin de son année ; sans maquette, pas de contrôle
            // des crédits.
            tuple("ETU-0002", "EC-PROG1", "2024-2025", 5, OrigineAcquis.EQUIVALENCE,
                LocalDate.of(2025, 7, 31), 7L));
  }

  @Test
  void chaqueAnomalieEstSignaleeSurSaColonne() {
    when(acquis.couples(anyCollection())).thenReturn(List.of("202|72"));

    List<AnomalieVue> anomalies = traitement.controler(ref.annee.getId(), List.of(
        ligne(2, "ETU-0009", "EC-ALGO1", "2025-2026", "4", "IMPORT_HISTORIQUE", ""),
        ligne(3, "ETU-0001", "EC-XX", "2019-2020", "4", "IMPORT_HISTORIQUE", ""),
        ligne(4, "ETU-0001", "EC-ALGO1", "2027-2028", "deux", "DELIBERATION", "31/02/2026"),
        ligne(5, "ETU-0001", "EC-ALGO1", "2025-2026", "0", "AUTRE", ""),
        ligne(6, "ETU-0001", "EC-ALGO1", "2025-2026", "6", "IMPORT_HISTORIQUE", ""),
        ligne(7, "ETU-0001", "EC-PROG1", "2025-2026", "3", "EQUIVALENCE", ""),
        ligne(8, "ETU-0001", "EC-PROG1", "2024-2025", "2", "EQUIVALENCE", ""),
        ligne(9, "ETU-0002", "EC-PROG1", "2024-2025", "2", "EQUIVALENCE", ""),
        ligne(10, "", "EC-ALGO1", "2025-2026", "", "", ""),
        ligne(11, "ETU-0002", "EC-ALGO1", "2026-2027", "4", "IMPORT_HISTORIQUE", ""),
        ligne(12, "ETU-0002", "EC-ALGO1", "2026-2027", "4", "EQUIVALENCE", "")));

    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::colonne, AnomalieVue::code)
        .containsExactly(
            tuple(2, "matricule", CodesAnomalie.ETUDIANT_NON_INSCRIT),
            tuple(3, "code_ec", CodesAnomalie.EC_INCONNU),
            tuple(3, "annee", CodesAnomalie.ANNEE_INCONNUE),
            tuple(4, "annee", CodesAnomalie.ANNEE_POSTERIEURE),
            tuple(4, "credits", CodesAnomalie.NOMBRE_INVALIDE),
            tuple(4, "origine", CodesAnomalie.ORIGINE_ACQUIS_INVALIDE),
            tuple(4, "date_acquisition", CodesAnomalie.DATE_INVALIDE),
            tuple(5, "credits", CodesAnomalie.CREDITS_INVALIDES),
            tuple(5, "origine", CodesAnomalie.ORIGINE_ACQUIS_INVALIDE),
            tuple(6, "credits", CodesAnomalie.CREDITS_INCOHERENTS),
            tuple(8, "code_ec", CodesAnomalie.DOUBLON_FICHIER),
            tuple(9, "code_ec", CodesAnomalie.ACQUIS_EXISTANT),
            tuple(11, "annee", CodesAnomalie.ANNEE_NON_ANTERIEURE));
  }

  @Test
  void unEtudiantHorsDuPerimetreEstSignale() {
    doThrow(new AccesRefuseException("Hors périmètre")).when(acces)
        .verifier("DONNEES_IMPORTER", Cible.niveau(null, ref.cycle.getId(), ref.ing3.getId()));

    List<AnomalieVue> anomalies = traitement.controler(ref.annee.getId(), List.of(
        ligne(2, "ETU-0001", "EC-ALGO1", "2025-2026", "4", "IMPORT_HISTORIQUE", ""),
        ligne(3, "ETU-0002", "EC-ALGO1", "2025-2026", "4", "IMPORT_HISTORIQUE", "")));

    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::code)
        .containsExactly(tuple(3, CodesAnomalie.HORS_PERIMETRE));
  }

  @Test
  void unAcquisSansCreditsEstRefuse() {
    assertThatThrownBy(() -> new AcquisEC(alice.getEtudiant(), ref.ecAlgo, annee2025, 0,
        OrigineAcquis.EQUIVALENCE, LocalDate.of(2026, 7, 10), null))
        .isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo(AcquisEC.CREDITS_INVALIDES);
  }

  private InscriptionAnnuelle inscription(Long id, Long etudiantId, String matricule,
      Niveau niveau, Filiere filiere) {
    Etudiant etudiant = avecId(new Etudiant(matricule, "Test", "Fictif", null), etudiantId);
    return avecId(new InscriptionAnnuelle(etudiant, ref.annee,
        new Placement(niveau, filiere, null, null), StatutInscription.NOUVEAU, null, null), id);
  }

  private static AnneeAcademique annee(String code, int debut, Long id) {
    return avecId(new AnneeAcademique(code, LocalDate.of(debut, 10, 1),
        LocalDate.of(debut + 1, 7, 31)), id);
  }

  private static LigneImport ligne(int numero, String matricule, String codeEc, String annee,
      String credits, String origine, String date) {
    Map<String, String> valeurs = new HashMap<>();
    valeurs.put("matricule", matricule);
    valeurs.put("code_ec", codeEc);
    valeurs.put("annee", annee);
    valeurs.put("credits", credits);
    valeurs.put("origine", origine);
    valeurs.put("date_acquisition", date);
    return new LigneImport(numero, valeurs);
  }
}
