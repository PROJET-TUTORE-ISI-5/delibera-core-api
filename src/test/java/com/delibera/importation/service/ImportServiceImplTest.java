package com.delibera.importation.service;

import static com.delibera.importation.fixtures.FichiersFictifs.ETUDIANTS_CSV;
import static com.delibera.importation.fixtures.FichiersFictifs.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.importation.domaine.ImportFichier;
import com.delibera.importation.domaine.StatutImport;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.repository.CorrectionImportRepository;
import com.delibera.importation.repository.ImportFichierRepository;
import com.delibera.importation.service.TraitementImport.LigneImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.importation.service.VuesImport.ApercuImport;
import com.delibera.importation.service.VuesImport.DonneesValidation;
import com.delibera.importation.service.VuesImport.ImportVue;
import com.delibera.importation.service.VuesImport.RapportImport;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.service.ReferentielService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

/** Socle de l'import : aperçu, validation, rapport (CU03 ; décision 0009). */
class ImportServiceImplTest {

  private static final Instant MAINTENANT = Instant.parse("2026-12-18T10:00:00Z");
  private static final Long ECOLE = 3L;
  private static final LocalDateTime A_10H = LocalDateTime.ofInstant(MAINTENANT, ZoneOffset.UTC);

  private ImportFichierRepository imports;
  private ReferentielService referentiel;
  private JournalImport journal;
  private AnneeAcademique annee;

  @BeforeEach
  void preparer() {
    imports = mock(ImportFichierRepository.class);
    referentiel = mock(ReferentielService.class);
    journal = mock(JournalImport.class);
    annee = new AnneeAcademique("2026-2027", LocalDate.of(2026, 10, 1),
        LocalDate.of(2027, 7, 31));
    annee.ouvrir();
    ReflectionTestUtils.setField(annee, "ecoleId", ECOLE);
    ContexteEcole.definir(ECOLE);
    when(referentiel.anneeParId(51L)).thenReturn(annee);
    when(imports.save(any(ImportFichier.class))).thenAnswer(i -> {
      ImportFichier fichier = i.getArgument(0);
      ReflectionTestUtils.setField(fichier, "id", 1001L);
      return fichier;
    });
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  private ImportServiceImpl service(TraitementImport... traitements) {
    return new ImportServiceImpl(imports, mock(CorrectionImportRepository.class), referentiel,
        new LectureFichier(), new ModelesImport(),
        List.of(traitements), journal, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
  }

  private static MockMultipartFile csv(String texte) {
    return new MockMultipartFile("fichier", "C:\\Documents\\etudiants.csv", "text/csv",
        utf8(texte));
  }

  @Test
  void lAperçuProposeLaCorrespondanceSignaleLesAnomaliesEtGardeLImportEnAttente() {
    // Étant donné un CSV fictif dont une ligne n'a pas de prénom
    // Quand on l'analyse
    ApercuImport apercu = service().analyser(csv(ETUDIANTS_CSV),
        TypeDonneesImport.ETUDIANTS_INSCRIPTIONS, 51L);

    // Alors la correspondance est complète, l'anomalie signalée et l'import en attente 24 h
    assertThat(apercu.id()).isEqualTo(1001L);
    assertThat(apercu.nomFichier()).isEqualTo("etudiants.csv");
    assertThat(apercu.colonnesManquantes()).isEmpty();
    assertThat(apercu.correspondance()).containsEntry("matricule", "matricule");
    assertThat(apercu.nbLignes()).isEqualTo(3);
    assertThat(apercu.premieresLignes()).hasSize(3);
    assertThat(apercu.anomalies()).containsExactly(new AnomalieVue(4, "prenom",
        ImportServiceImpl.VALEUR_OBLIGATOIRE, "Valeur obligatoire absente : prenom."));
    assertThat(apercu.dejaImporte()).isFalse();
    assertThat(apercu.expireLe()).isEqualTo(A_10H.plusHours(24));

    ArgumentCaptor<ImportFichier> enregistre = ArgumentCaptor.forClass(ImportFichier.class);
    verify(imports).save(enregistre.capture());
    assertThat(enregistre.getValue().getStatut()).isEqualTo(StatutImport.EN_ATTENTE);
    assertThat(enregistre.getValue().getEmpreinteSha256()).hasSize(64);
    assertThat(enregistre.getValue().getNbAnomalies()).isEqualTo(1);
    verify(journal).analyse(any(ImportVue.class));
  }

  @Test
  void unFichierDejaImporteEstSignale() {
    // Étant donné un fichier dont l'empreinte est celle d'un import validé
    when(imports.existsByEmpreinteSha256AndStatut(any(), eq(StatutImport.VALIDE)))
        .thenReturn(true);

    // Quand on l'analyse, alors l'aperçu le signale
    assertThat(service().analyser(csv(ETUDIANTS_CSV), TypeDonneesImport.ETUDIANTS_INSCRIPTIONS,
        51L).dejaImporte()).isTrue();
  }

  @Test
  void sansColonneObligatoireLAperçuLaSignaleSansAnomalieDeLigne() {
    // Étant donné un fichier sans colonne « statut »
    ApercuImport apercu = service().analyser(csv("matricule;nom;prenom;niveau;filiere\n"
        + "ETU-0001;Exemple;Alice;ING1;TC\n"), TypeDonneesImport.ETUDIANTS_INSCRIPTIONS, 51L);

    // Alors la colonne manque, sans une anomalie par ligne
    assertThat(apercu.colonnesManquantes()).containsExactly("statut");
    assertThat(apercu.anomalies()).isEmpty();
  }

  @Test
  void uneAnneeNonOuverteEstRefusee() {
    // Étant donné une année encore en préparation
    AnneeAcademique enPreparation = new AnneeAcademique("2027-2028",
        LocalDate.of(2027, 10, 1), LocalDate.of(2028, 7, 31));
    ReflectionTestUtils.setField(enPreparation, "ecoleId", ECOLE);
    when(referentiel.anneeParId(52L)).thenReturn(enPreparation);

    assertThatThrownBy(() -> service().analyser(csv(ETUDIANTS_CSV),
        TypeDonneesImport.ETUDIANTS_INSCRIPTIONS, 52L))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", ImportServiceImpl.ANNEE_NON_OUVERTE);
    verify(imports, never()).save(any());
  }

  @Test
  void unTypeSansTraitementNeSeValidePasEncore() {
    // Étant donné un aperçu en attente d'un type que M5 n'enregistre pas encore
    enAttente(TypeDonneesImport.ETUDIANTS_INSCRIPTIONS, ETUDIANTS_CSV);

    assertThatThrownBy(() -> service().importer(1001L, new DonneesValidation(null, null)))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", ImportServiceImpl.TYPE_NON_DISPONIBLE);
  }

  @Test
  void laValidationEnregistreLesLignesRetenuesEtProduitLeRapport() {
    // Étant donné un aperçu en attente, et un traitement qui refuse le matricule ETU-0002
    ImportFichier fichier = enAttente(TypeDonneesImport.ETUDIANTS_INSCRIPTIONS,
        ETUDIANTS_CSV + "ETU-0004;Test;Chloe;ING1;TC;NOUVEAU\n");
    TraitementEnregistre traitement = new TraitementEnregistre();

    // Quand le gestionnaire exclut la ligne 5 et valide
    RapportImport rapport = service(traitement).importer(1001L,
        new DonneesValidation(Map.of(), Set.of(5)));

    // Alors seule la ligne 2 est enregistrée : 3 et 4 sont en anomalie, 5 est exclue
    assertThat(traitement.enregistrees).extracting(LigneImport::numero).containsExactly(2);
    assertThat(traitement.importId).isEqualTo(1001L);
    assertThat(rapport).extracting(RapportImport::lignesLues, RapportImport::importees,
        RapportImport::exclues, RapportImport::enAnomalie).containsExactly(4, 1, 1, 2);
    assertThat(rapport.anomalies()).extracting(AnomalieVue::ligne).containsExactly(3, 4);
    assertThat(fichier.getStatut()).isEqualTo(StatutImport.VALIDE);
    assertThat(fichier.getContenu()).isNull();
    assertThat(fichier.getNbImportees()).isEqualTo(1);
    verify(journal).valide(any(ImportVue.class), any(ImportVue.class));
  }

  @Test
  void uneCorrespondanceChoisieRemplaceLaCorrespondanceProposee() {
    // Étant donné un fichier dont la colonne de matricule a un nom inconnu du modèle
    enAttente(TypeDonneesImport.INSCRIPTIONS_PEDAGOGIQUES, "Identifiant;ec;motif\n"
        + "ETU-0001;EC-ALGO1;NORMAL\n");
    TraitementEnregistre traitement = new TraitementEnregistre(
        TypeDonneesImport.INSCRIPTIONS_PEDAGOGIQUES);

    // Sans correspondance choisie, la colonne obligatoire manque
    assertThatThrownBy(() -> service(traitement).importer(1001L,
        new DonneesValidation(null, null)))
        .hasFieldOrPropertyWithValue("code", "COLONNE_OBLIGATOIRE_ABSENTE");

    // Avec la correspondance du gestionnaire, la ligne est enregistrée
    RapportImport rapport = service(traitement).importer(1001L, new DonneesValidation(
        Map.of("matricule", "Identifiant", "code_ec", "ec", "motif", "motif"), null));
    assertThat(rapport.importees()).isEqualTo(1);
    assertThat(traitement.enregistrees.getFirst().valeur("matricule")).isEqualTo("ETU-0001");
  }

  @Test
  void unImportInconnuExpireOuDejaValideNeSeValidePas() {
    TraitementEnregistre traitement = new TraitementEnregistre();
    // Inconnu
    when(imports.findById(anyLong())).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service(traitement).importer(7L, new DonneesValidation(null, null)))
        .isInstanceOf(RessourceIntrouvableException.class);

    // Expiré : téléversé il y a plus de 24 heures
    ImportFichier expire = new ImportFichier(51L, TypeDonneesImport.ETUDIANTS_INSCRIPTIONS,
        "e.csv", "b".repeat(64), utf8(ETUDIANTS_CSV), 3, 0, A_10H.minusHours(25));
    ReflectionTestUtils.setField(expire, "ecoleId", ECOLE);
    when(imports.findById(8L)).thenReturn(Optional.of(expire));
    assertThatThrownBy(() -> service(traitement).importer(8L, new DonneesValidation(null, null)))
        .isInstanceOf(RessourceIntrouvableException.class);
    assertThat(traitement.enregistrees).isEmpty();
  }

  @Test
  void unImportDUneAutreEcoleResteIntrouvableMemeDejaCharge() {
    // Étant donné un import en attente de l'école 4, déjà présent dans la session
    ImportFichier autre = enAttente(TypeDonneesImport.ETUDIANTS_INSCRIPTIONS, ETUDIANTS_CSV);
    ReflectionTestUtils.setField(autre, "ecoleId", 4L);
    TraitementEnregistre traitement = new TraitementEnregistre();

    // Quand l'école 3 tente de le valider, alors il est introuvable et rien n'est enregistré
    assertThatThrownBy(() -> service(traitement).importer(1001L,
        new DonneesValidation(null, null)))
        .isInstanceOf(RessourceIntrouvableException.class);
    assertThat(traitement.enregistrees).isEmpty();
    assertThat(autre.getStatut()).isEqualTo(StatutImport.EN_ATTENTE);
  }

  @Test
  void lHistoriqueNeDonneQueLesTypesAutorises() {
    // L'historique sans utilisateur connecté ne demande aucun type
    when(imports.rechercher(any(), any(), any(), any()))
        .thenReturn(Page.empty());

    service().lister(null, null, Pageable.unpaged());

    verify(imports).rechercher(eq(Set.of()), eq(null), eq(null), any());
  }

  @Test
  void leNomDuFichierPerdSonCheminEtEstLimite() {
    assertThat(ImportServiceImpl.nomFichier("C:\\a\\b\\notes.xlsx")).isEqualTo("notes.xlsx");
    assertThat(ImportServiceImpl.nomFichier("/tmp/notes.csv")).isEqualTo("notes.csv");
    assertThat(ImportServiceImpl.nomFichier(null)).isEqualTo("fichier");
    assertThat(ImportServiceImpl.nomFichier("x".repeat(300) + ".csv")).hasSize(255)
        .endsWith(".csv");
  }

  private ImportFichier enAttente(TypeDonneesImport type, String texte) {
    ImportFichier fichier = new ImportFichier(51L, type, "fichier.csv", "c".repeat(64),
        utf8(texte), 0, 0, A_10H.minusHours(1));
    ReflectionTestUtils.setField(fichier, "id", 1001L);
    ReflectionTestUtils.setField(fichier, "ecoleId", ECOLE);
    when(imports.findById(1001L)).thenReturn(Optional.of(fichier));
    return fichier;
  }

  /** Traitement de test : refuse le matricule ETU-0002 et garde les lignes enregistrées. */
  private static final class TraitementEnregistre implements TraitementImport {

    private final TypeDonneesImport type;
    private final List<LigneImport> enregistrees = new ArrayList<>();
    private Long importId;

    TraitementEnregistre() {
      this(TypeDonneesImport.ETUDIANTS_INSCRIPTIONS);
    }

    TraitementEnregistre(TypeDonneesImport type) {
      this.type = type;
    }

    @Override
    public TypeDonneesImport type() {
      return type;
    }

    @Override
    public List<AnomalieVue> controler(Long anneeId, List<LigneImport> lignes) {
      return lignes.stream()
          .filter(l -> l.valeur("matricule").equals("ETU-0002"))
          .map(l -> new AnomalieVue(l.numero(), "matricule", "ETUDIANT_REFUSE", "Refusé."))
          .toList();
    }

    @Override
    public int enregistrer(Long importId, Long anneeId, List<LigneImport> lignes) {
      this.importId = importId;
      enregistrees.addAll(lignes);
      return lignes.size();
    }
  }
}
