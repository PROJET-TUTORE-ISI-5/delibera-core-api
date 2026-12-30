package com.delibera.importation;

import static com.delibera.importation.fixtures.FichiersFictifs.ETUDIANTS_CSV;
import static com.delibera.importation.fixtures.FichiersFictifs.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.audit.domaine.JournalAudit;
import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.importation.domaine.ImportFichier;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.repository.CorrectionImportRepository;
import com.delibera.importation.repository.ImportFichierRepository;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.securite.config.ContexteEcoleFilter;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.PermissionRepository;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import com.delibera.securite.service.EmetteurJetonAcces;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Socle de M5 de bout en bout (SPEC, section 12) : aperçu, permissions par type de données,
 * isolation des écoles, journal et purge, sur PostgreSQL (migration V13).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class ImportIntegrationTest {

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private EcoleRepository ecoles;
  @Autowired
  private UtilisateurRepository utilisateurs;
  @Autowired
  private SessionUtilisateurRepository sessions;
  @Autowired
  private RoleRepository roles;
  @Autowired
  private PermissionRepository permissions;
  @Autowired
  private JournalAuditRepository journal;
  @Autowired
  private ImportFichierRepository imports;
  @Autowired
  private CorrectionImportRepository corrections;
  @Autowired
  private EntityManager entityManager;

  private Long sji;
  private SessionUtilisateur gestionnaireSji;
  private SessionUtilisateur rattrapageSji;
  private SessionUtilisateur lecteurSji;
  private SessionUtilisateur gestionnaireSjm;
  private Long anneeOuverte;
  private Long anneeEnPreparation;

  @BeforeEach
  void preparer() {
    sji = ecoles.save(new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    Long sjm = ecoles.save(new Ecole("SJM", "Saint-Jean Management", "SJM", "Africa/Douala",
        false, LocalDate.of(2026, 9, 1))).getId();
    gestionnaireSji = session(avecRole("gestion@sji.test", sji, "DONNEES_IMPORTER"));
    rattrapageSji = session(avecRole("rattrapage@sji.test", sji, "RATTRAPAGE_SAISIR"));
    lecteurSji = session(avecRole("lecteur@sji.test", sji, "DOSSIER_CONSULTER"));
    gestionnaireSjm = session(avecRole("gestion@sjm.test", sjm, "DONNEES_IMPORTER"));
    ContexteEcole.executerPour(sji, () -> {
      AnneeAcademique ouverte = new AnneeAcademique("2026-2027", LocalDate.of(2026, 10, 1),
          LocalDate.of(2027, 7, 31));
      ouverte.ouvrir();
      entityManager.persist(ouverte);
      AnneeAcademique enPreparation = new AnneeAcademique("2027-2028",
          LocalDate.of(2027, 10, 1), LocalDate.of(2028, 7, 31));
      entityManager.persist(enPreparation);
      entityManager.flush();
      anneeOuverte = ouverte.getId();
      anneeEnPreparation = enPreparation.getId();
      return null;
    });
  }

  @Test
  void lesRoutesExigentUnJetonEtLaPermissionDuType() throws Exception {
    // Sans jeton : 401
    mockMvc.perform(get("/api/v1/imports")).andExpect(status().isUnauthorized());
    // Sans permission d'import : 403
    mockMvc.perform(get("/api/v1/imports").with(jeton(lecteurSji)))
        .andExpect(status().isForbidden());
    televerser(lecteurSji, TypeDonneesImport.ETUDIANTS_INSCRIPTIONS, anneeOuverte)
        .andExpect(status().isForbidden());
    // RATTRAPAGE_SAISIR : notes de rattrapage seulement
    televerser(rattrapageSji, TypeDonneesImport.NOTES, anneeOuverte)
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/v1/imports/modeles/NOTES").with(jeton(rattrapageSji)))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/v1/imports/modeles/NOTES_RATTRAPAGE").with(jeton(rattrapageSji)))
        .andExpect(status().isOk());
    // DONNEES_IMPORTER : modèles et historique
    mockMvc.perform(get("/api/v1/imports/modeles/NOTES").with(jeton(gestionnaireSji))
            .param("format", "CSV"))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition", containsString("modele-notes.csv")));
    mockMvc.perform(get("/api/v1/imports").with(jeton(gestionnaireSji)))
        .andExpect(status().isOk());
  }

  @Test
  void lAperçuGardeLImportEnAttenteEtLeJournalise() throws Exception {
    // Quand le gestionnaire téléverse un CSV d'étudiants fictifs
    String reponse = televerser(gestionnaireSji, TypeDonneesImport.ETUDIANTS_INSCRIPTIONS,
            anneeOuverte)
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.nbLignes").value(3))
        .andExpect(jsonPath("$.colonnesManquantes").isEmpty())
        .andExpect(jsonPath("$.anomalies[?(@.code == 'VALEUR_OBLIGATOIRE')].ligne").value(4))
        .andExpect(jsonPath("$.dejaImporte").value(false))
        .andReturn().getResponse().getContentAsString();
    Long importId = lireId(reponse);

    // Alors l'import attend sa validation, avec son contenu, et l'analyse est journalisée
    mockMvc.perform(get("/api/v1/imports/" + importId).with(jeton(gestionnaireSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
        .andExpect(jsonPath("$.expireLe").exists());
    ImportFichier enAttente = ContexteEcole.executerPour(sji,
        () -> imports.findById(importId).orElseThrow());
    assertThat(enAttente.getContenu()).isEqualTo(utf8(ETUDIANTS_CSV));
    assertThat(ContexteEcole.executerPour(sji, () -> journal
        .findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
            "ImportFichier", importId, "IMPORT")))
        .extracting(JournalAudit::getAction).containsExactly("IMPORT_ANALYSE");

    // Et la validation n'enregistre aucune ligne : niveau et filière sont inconnus dans l'école
    mockMvc.perform(post("/api/v1/imports/" + importId + "/validation")
            .with(jeton(gestionnaireSji)).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lignesLues").value(3))
        .andExpect(jsonPath("$.importees").value(0))
        .andExpect(jsonPath("$.enAnomalie").value(3));
  }

  @Test
  void unImportSurUneAnneeNonOuverteOuDansUnFormatInconnuEstRefuse() throws Exception {
    televerser(gestionnaireSji, TypeDonneesImport.ETUDIANTS_INSCRIPTIONS, anneeEnPreparation)
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("ANNEE_NON_OUVERTE"));
    mockMvc.perform(multipart("/api/v1/imports")
            .file(new MockMultipartFile("fichier", "notes.pdf", "application/pdf",
                utf8("%PDF-1.7")))
            .with(jeton(gestionnaireSji))
            .param("type", "NOTES").param("anneeId", anneeOuverte.toString()))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("FORMAT_NON_RECONNU"));
  }

  @Test
  void lesImportsDUneEcoleSontInvisiblesDepuisUneAutre() throws Exception {
    // Étant donné un import de SJI
    Long importId = lireId(televerser(gestionnaireSji, TypeDonneesImport.ETUDIANTS_INSCRIPTIONS,
        anneeOuverte).andReturn().getResponse().getContentAsString());

    // Alors SJM ne le voit ni dans l'historique, ni par son identifiant, ni ne le valide
    mockMvc.perform(get("/api/v1/imports").with(jeton(gestionnaireSjm)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").isEmpty());
    mockMvc.perform(get("/api/v1/imports/" + importId).with(jeton(gestionnaireSjm)))
        .andExpect(status().isNotFound());
    mockMvc.perform(post("/api/v1/imports/" + importId + "/validation")
            .with(jeton(gestionnaireSjm)).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isNotFound());
    // Ni n'importe sur une année de SJI
    televerser(gestionnaireSjm, TypeDonneesImport.ETUDIANTS_INSCRIPTIONS, anneeOuverte)
        .andExpect(status().isNotFound());
  }

  @Test
  void lesCellulesDeLAperçuSeCorrigentAvantLaValidation() throws Exception {
    // Étant donné un aperçu dont la ligne 4 n'a pas de prénom
    Long importId = lireId(televerser(gestionnaireSji, TypeDonneesImport.ETUDIANTS_INSCRIPTIONS,
        anneeOuverte).andReturn().getResponse().getContentAsString());
    mockMvc.perform(get("/api/v1/imports/" + importId + "/lignes").with(jeton(gestionnaireSji))
            .param("anomalies", "true"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.content[2].numero").value(4))
        .andExpect(jsonPath("$.content[2].anomalies[?(@.code == 'VALEUR_OBLIGATOIRE')]")
            .isNotEmpty());

    // Quand le gestionnaire complète le prénom, et touche aussi une cellule sans anomalie
    mockMvc.perform(patch("/api/v1/imports/" + importId + "/lignes").with(jeton(gestionnaireSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"corrections": [{"ligne": 4, "colonne": 2, "valeur": " Carla "},
                                 {"ligne": 2, "colonne": 1, "valeur": "Exemplaire"}]}"""))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nbCorrections").value(2))
        .andExpect(jsonPath("$.anomalies[?(@.code == 'VALEUR_OBLIGATOIRE')]").isEmpty())
        .andExpect(jsonPath("$.premieresLignes[2].valeurs[2]").value("Carla"));

    // Alors les lignes montrent la valeur corrigée et celle du fichier
    mockMvc.perform(get("/api/v1/imports/" + importId + "/lignes").with(jeton(gestionnaireSji)))
        .andExpect(jsonPath("$.content[0].valeurs[1]").value("Exemplaire"))
        .andExpect(jsonPath("$.content[0].valeursFichier.1").value("Exemple"))
        .andExpect(jsonPath("$.content[2].valeursFichier.2").value(""));

    // Et la valeur du fichier annule une correction ; une cellule hors du fichier est refusée
    mockMvc.perform(patch("/api/v1/imports/" + importId + "/lignes").with(jeton(gestionnaireSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"corrections\": [{\"ligne\": 2, \"colonne\": 1, "
                + "\"valeur\": \"Exemple\"}]}"))
        .andExpect(jsonPath("$.nbCorrections").value(1));
    mockMvc.perform(patch("/api/v1/imports/" + importId + "/lignes").with(jeton(gestionnaireSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"corrections\": [{\"ligne\": 9, \"colonne\": 1, \"valeur\": \"x\"}]}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("CORRECTION_INVALIDE"));
    mockMvc.perform(get("/api/v1/imports/" + importId + "/lignes").with(jeton(lecteurSji)))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/v1/imports/" + importId + "/lignes").with(jeton(gestionnaireSjm)))
        .andExpect(status().isNotFound());

    // Et à la validation, les corrections partent avec le contenu ; leur nombre reste
    mockMvc.perform(post("/api/v1/imports/" + importId + "/validation")
            .with(jeton(gestionnaireSji)).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/v1/imports/" + importId).with(jeton(gestionnaireSji)))
        .andExpect(jsonPath("$.nbCorrections").value(1));
    assertThat(corrections.findByImportIdOrderByLigneAscColonneAsc(importId)).isEmpty();
    List<JournalAudit> entrees = ContexteEcole.executerPour(sji, () -> journal
        .findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
            "ImportFichier", importId, "IMPORT_CORRIGE"));
    assertThat(entrees).hasSize(2);
    // Le journal garde la position des cellules, jamais leur valeur
    assertThat(entrees).allSatisfy(e -> assertThat(e.getNouvelleValeur())
        .doesNotContain("Carla").doesNotContain("Exemplaire"));
    assertThat(entrees.get(1).getNouvelleValeur()).contains("\"colonne\":\"prenom\"");
  }

  @Test
  void laPurgeSupprimeLesImportsEnAttenteExpires() {
    // Étant donné un import en attente depuis 25 heures et un autre depuis une heure
    LocalDateTime maintenant = LocalDateTime.now(ZoneOffset.UTC);
    List<Long> ids = ContexteEcole.executerPour(sji, () -> List.of(
        imports.save(new ImportFichier(anneeOuverte, TypeDonneesImport.NOTES, "ancien.csv",
            "a".repeat(64), utf8("x"), 1, 0, maintenant.minusHours(25))).getId(),
        imports.save(new ImportFichier(anneeOuverte, TypeDonneesImport.NOTES, "recent.csv",
            "b".repeat(64), utf8("x"), 1, 0, maintenant.minusHours(1))).getId()));
    imports.flush();

    // Quand la purge passe, hors de toute école
    int supprimes = imports.purgerEnAttente(maintenant.minus(ImportFichier.DUREE_ATTENTE));
    entityManager.clear();

    // Alors seul l'import expiré est supprimé
    assertThat(supprimes).isEqualTo(1);
    ContexteEcole.executerPour(sji, () -> {
      assertThat(imports.findById(ids.get(0))).isEmpty();
      assertThat(imports.findById(ids.get(1))).isPresent();
      return null;
    });
  }

  private ResultActions televerser(SessionUtilisateur session, TypeDonneesImport type,
      Long anneeId) throws Exception {
    return mockMvc.perform(multipart("/api/v1/imports")
        .file(new MockMultipartFile("fichier", "etudiants.csv", "text/csv", utf8(ETUDIANTS_CSV)))
        .with(jeton(session))
        .param("type", type.name())
        .param("anneeId", anneeId.toString()));
  }

  private Utilisateur avecRole(String courriel, Long ecoleId, String... codes) {
    Role role = new Role("ROLE_" + courriel.hashCode(), "Rôle de test", ecoleId);
    for (String code : codes) {
      role.accorder(permissions.findByCode(code).orElseThrow());
    }
    roles.save(role);
    Utilisateur utilisateur = new Utilisateur(courriel, "Pré", "Nom", ecoleId);
    utilisateur.affecter(role, TypePerimetre.ECOLE, null, LocalDate.of(2020, 1, 1), null);
    return utilisateur;
  }

  private SessionUtilisateur session(Utilisateur utilisateur) {
    Utilisateur enregistre = utilisateurs.save(utilisateur);
    return sessions.save(new SessionUtilisateur(enregistre,
        "%064d".formatted(enregistre.getId()), LocalDateTime.now(ZoneOffset.UTC), null, null));
  }

  private static RequestPostProcessor jeton(SessionUtilisateur session) {
    Utilisateur utilisateur = session.getUtilisateur();
    return jwt().jwt(j -> j
        .subject(utilisateur.getId().toString())
        .claim(ContexteEcoleFilter.CLAIM_ECOLE, utilisateur.getEcoleId())
        .claim(EmetteurJetonAcces.CLAIM_SESSION, session.getId()));
  }

  private static Long lireId(String json) {
    int debut = json.indexOf("\"id\":") + 5;
    int fin = json.indexOf(',', debut);
    return Long.parseLong(json.substring(debut, fin).trim());
  }
}
