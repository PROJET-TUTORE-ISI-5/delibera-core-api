package com.delibera.importation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.importation.repository.EtudiantRepository;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.service.TraitementImport.LigneImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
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

/** Étudiants et inscriptions annuelles : contrôles des lignes et enregistrement (lot 2). */
class TraitementEtudiantsTest {

  private static final Long ANNEE = 51L;

  private final ReferentielFictif ref = new ReferentielFictif();
  private EtudiantRepository etudiants;
  private InscriptionAnnuelleRepository inscriptions;
  private ControleAccesService acces;
  private TraitementEtudiants traitement;

  @BeforeEach
  void preparer() {
    ReferentielService referentiel = mock(ReferentielService.class);
    etudiants = mock(EtudiantRepository.class);
    inscriptions = mock(InscriptionAnnuelleRepository.class);
    acces = mock(ControleAccesService.class);
    when(referentiel.anneeParId(ANNEE)).thenReturn(ref.annee);
    when(referentiel.niveaux()).thenReturn(List.of(ref.ing1, ref.ing2, ref.ing3));
    when(referentiel.filieres()).thenReturn(List.of(ref.tc, ref.isi));
    when(referentiel.specialites()).thenReturn(List.of(ref.gl));
    when(referentiel.classes(ANNEE)).thenReturn(List.of(ref.ing1A));
    when(etudiants.findByMatriculeIn(anyCollection())).thenReturn(List.of());
    when(inscriptions.matriculesInscrits(eq(ANNEE), anyCollection())).thenReturn(List.of());
    when(etudiants.save(any(Etudiant.class))).thenAnswer(i -> i.getArgument(0));
    traitement = new TraitementEtudiants(referentiel, etudiants, inscriptions, acces);
  }

  @Test
  void desLignesCoherentesNeProduisentAucuneAnomalie() {
    List<AnomalieVue> anomalies = traitement.controler(ANNEE, List.of(
        ligne(2, "ETU-0001", "Exemple", "Alice", "ing1", " tc ", "", "ing1-a", "nouveau"),
        ligne(3, "ETU-0002", "Modele", "Bruno", "ING3", "ISI", "GL", "", "PASSANT")));

    assertThat(anomalies).isEmpty();
  }

  @Test
  void chaqueLigneFautiveEstSignaleeSurSaColonne() {
    List<AnomalieVue> anomalies = traitement.controler(ANNEE, List.of(
        ligne(2, "ETU-0001", "Exemple", "Alice", "ING9", "TC", "", "", "NOUVEAU"),
        ligne(3, "ETU-0002", "Modele", "Bruno", "ING1", "XX", "", "", "NOUVEAU"),
        ligne(4, "ETU-0003", "Essai", "Chloé", "ING3", "TC", "", "", "NOUVEAU"),
        ligne(5, "ETU-0004", "Test", "Denis", "ING1", "TC", "GL", "", "NOUVEAU"),
        ligne(6, "ETU-0005", "Test", "Emma", "ING2", "TC", "", "ING1-A", "NOUVEAU"),
        ligne(7, "ETU-0006", "Test", "Fanny", "ING1", "TC", "", "Z", "INSCRIT"),
        ligne(8, "ETU-0001", "Exemple", "Alice", "ING1", "TC", "", "", "NOUVEAU"),
        ligne(9, "E".repeat(31), "Test", "Gaël", "ING1", "TC", "", "", "NOUVEAU")));

    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::colonne,
            AnomalieVue::code)
        .containsExactly(
            tuple(2, "niveau", TraitementEtudiants.NIVEAU_INCONNU),
            tuple(3, "filiere", TraitementEtudiants.FILIERE_INCONNUE),
            tuple(4, "filiere", InscriptionAnnuelle.FILIERE_NE_COUVRE_PAS_NIVEAU),
            tuple(5, "specialite", InscriptionAnnuelle.SPECIALITE_HORS_FILIERE),
            tuple(6, "classe", InscriptionAnnuelle.CLASSE_INCOHERENTE),
            tuple(7, "statut", TraitementEtudiants.STATUT_INSCRIPTION_INCONNU),
            tuple(7, "classe", TraitementEtudiants.CLASSE_INCONNUE),
            tuple(8, "matricule", TraitementEtudiants.DOUBLON_FICHIER),
            tuple(9, "matricule", TraitementEtudiants.VALEUR_TROP_LONGUE));
  }

  @Test
  void unMatriculeConnuDoitDesignerLaMemePersonneEtNePasEtreDejaInscrit() {
    // Étant donné ETU-0001 (Alice Exemple) connu et déjà inscrit cette année, ETU-0002 connu
    when(etudiants.findByMatriculeIn(anyCollection())).thenReturn(List.of(
        new Etudiant("ETU-0001", "Exemple", "Alice", null),
        new Etudiant("ETU-0002", "Modèle", "Bruno", null)));
    when(inscriptions.matriculesInscrits(eq(ANNEE), anyCollection()))
        .thenReturn(List.of("ETU-0001"));

    List<AnomalieVue> anomalies = traitement.controler(ANNEE, List.of(
        ligne(2, "ETU-0001", "EXEMPLE", "alice", "ING1", "TC", "", "", "PASSANT"),
        ligne(3, "ETU-0002", "Modele", "Bruno", "ING2", "TC", "", "", "PASSANT"),
        ligne(4, "ETU-0002", "Autre", "Personne", "ING2", "TC", "", "", "PASSANT")));

    // Alors la casse et les accents ne comptent pas, et un autre nom est signalé
    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::code).containsExactly(
        tuple(2, TraitementEtudiants.INSCRIPTION_EXISTANTE),
        tuple(4, TraitementEtudiants.DOUBLON_FICHIER));
    List<AnomalieVue> autre = traitement.controler(ANNEE, List.of(
        ligne(2, "ETU-0002", "Autre", "Personne", "ING2", "TC", "", "", "PASSANT")));
    assertThat(autre).extracting(AnomalieVue::code)
        .containsExactly(TraitementEtudiants.ETUDIANT_DIFFERENT);
  }

  @Test
  void unNiveauHorsDuPerimetreEstSignaleSansInterrompreLeControle() {
    Cible ing3 = Cible.niveau(null, ref.cycle.getId(), ref.ing3.getId());
    doThrow(new AccesRefuseException("Hors périmètre")).when(acces)
        .verifier("DONNEES_IMPORTER", ing3);

    List<AnomalieVue> anomalies = traitement.controler(ANNEE, List.of(
        ligne(2, "ETU-0001", "Exemple", "Alice", "ING1", "TC", "", "", "NOUVEAU"),
        ligne(3, "ETU-0002", "Modele", "Bruno", "ING3", "ISI", "", "", "NOUVEAU"),
        ligne(4, "ETU-0003", "Essai", "Chloé", "ING3", "ISI", "", "", "NOUVEAU")));

    assertThat(anomalies).extracting(AnomalieVue::ligne, AnomalieVue::code).containsExactly(
        tuple(3, TraitementEtudiants.HORS_PERIMETRE),
        tuple(4, TraitementEtudiants.HORS_PERIMETRE));
    // Une seule vérification par niveau
    verify(acces, times(1)).verifier("DONNEES_IMPORTER", ing3);
  }

  @Test
  @SuppressWarnings("unchecked")
  void lEnregistrementCreeLesEtudiantsInconnusEtReprendLesAutres() {
    Etudiant connu = new Etudiant("ETU-0002", "Modele", "Bruno", null);
    when(etudiants.findByMatriculeIn(anyCollection())).thenReturn(List.of(connu));

    int enregistrees = traitement.enregistrer(1001L, ANNEE, List.of(
        ligne(2, "ETU-0001", "Exemple", "Alice", "ING1", "TC", "", "ING1-A", "NOUVEAU",
            "01/10/2026"),
        ligne(3, "ETU-0002", "Modele", "Bruno", "ING3", "ISI", "GL", "", "PASSANT", "")));

    assertThat(enregistrees).isEqualTo(2);
    ArgumentCaptor<Etudiant> cree = ArgumentCaptor.forClass(Etudiant.class);
    verify(etudiants, times(1)).save(cree.capture());
    assertThat(cree.getValue().getMatricule()).isEqualTo("ETU-0001");
    assertThat(cree.getValue().getImportId()).isEqualTo(1001L);
    ArgumentCaptor<List<InscriptionAnnuelle>> nouvelles = ArgumentCaptor.forClass(List.class);
    verify(inscriptions).saveAll(nouvelles.capture());
    assertThat(nouvelles.getValue())
        .extracting(i -> i.getEtudiant().getMatricule(), InscriptionAnnuelle::getStatut,
            InscriptionAnnuelle::getDateInscription, InscriptionAnnuelle::getImportId)
        .containsExactly(
            tuple("ETU-0001", StatutInscription.NOUVEAU, LocalDate.of(2026, 10, 1), 1001L),
            tuple("ETU-0002", StatutInscription.PASSANT, null, 1001L));
    assertThat(nouvelles.getValue().get(1).getEtudiant()).isSameAs(connu);
    assertThat(nouvelles.getValue().get(1).getSpecialite()).isSameAs(ref.gl);
  }

  @Test
  void lesDatesSontLuesEnIsoEnFrancaisOuCommeNumeroDeJourExcel() {
    assertThat(TraitementEtudiants.date("2026-10-01")).contains(LocalDate.of(2026, 10, 1));
    assertThat(TraitementEtudiants.date("01/10/2026")).contains(LocalDate.of(2026, 10, 1));
    assertThat(TraitementEtudiants.date("46296")).contains(LocalDate.of(2026, 10, 1));
    assertThat(TraitementEtudiants.date("46296.0")).contains(LocalDate.of(2026, 10, 1));
    assertThat(TraitementEtudiants.date("1er octobre")).isEmpty();
    assertThat(traitement.controler(ANNEE, List.of(
            ligne(2, "ETU-0001", "Exemple", "Alice", "ING1", "TC", "", "", "NOUVEAU",
                "31/02/2026"))))
        .extracting(AnomalieVue::code).containsExactly(TraitementEtudiants.DATE_INVALIDE);
  }

  private static LigneImport ligne(int numero, String matricule, String nom, String prenom,
      String niveau, String filiere, String specialite, String classe, String statut) {
    return ligne(numero, matricule, nom, prenom, niveau, filiere, specialite, classe, statut,
        "");
  }

  private static LigneImport ligne(int numero, String matricule, String nom, String prenom,
      String niveau, String filiere, String specialite, String classe, String statut,
      String date) {
    Map<String, String> valeurs = new HashMap<>();
    valeurs.put("matricule", matricule);
    valeurs.put("nom", nom);
    valeurs.put("prenom", prenom);
    valeurs.put("niveau", niveau);
    valeurs.put("filiere", filiere);
    valeurs.put("specialite", specialite);
    valeurs.put("classe", classe);
    valeurs.put("statut", statut);
    valeurs.put("date_inscription", date);
    return new LigneImport(numero, valeurs);
  }
}
