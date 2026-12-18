package com.delibera.importation;

import static com.delibera.importation.fixtures.FichiersFictifs.classeur;
import static com.delibera.importation.fixtures.FichiersFictifs.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.repository.EtudiantRepository;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Classe;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Specialite;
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
 * Lot 2 de M5 de bout en bout : import des étudiants et des inscriptions annuelles (migration
 * V14), provenance, réimport, périmètre A8, consultation et isolation des écoles.
 * Données fictives uniquement.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class EtudiantsImportIntegrationTest {

  /** Trois lignes valides (ING1 avec classe, ING1, ING3 avec spécialité) et un niveau inconnu. */
  private static final String CSV = """
      matricule;nom;prenom;niveau;filiere;specialite;classe;statut;date_inscription
      ETU-0001;Exemple;Alice;ING1;TC;;ING1-A;NOUVEAU;2026-10-01
      ETU-0002;Modele;Bruno;ING1;TC;;;NOUVEAU;01/10/2026
      ETU-0003;Essai;Chloé;ING3;ISI;GL;;PASSANT;
      ETU-0004;Test;Denis;ING9;TC;;;NOUVEAU;
      """;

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
  private EtudiantRepository etudiants;
  @Autowired
  private InscriptionAnnuelleRepository inscriptions;
  @Autowired
  private EntityManager entityManager;

  private Long sji;
  private Long sjm;
  private Referentiel refSji;
  private Referentiel refSjm;
  private SessionUtilisateur gestionnaireSji;
  private SessionUtilisateur gestionnaireSjm;

  @BeforeEach
  void preparer() {
    sji = ecoles.save(new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    sjm = ecoles.save(new Ecole("SJM", "Saint-Jean Management", "SJM", "Africa/Douala",
        false, LocalDate.of(2026, 9, 1))).getId();
    refSji = ContexteEcole.executerPour(sji, this::referentiel);
    refSjm = ContexteEcole.executerPour(sjm, this::referentiel);
    gestionnaireSji = session(avecRole("gestion@sji.test", sji, TypePerimetre.ECOLE, null,
        "DONNEES_IMPORTER", "DOSSIER_CONSULTER"));
    gestionnaireSjm = session(avecRole("gestion@sjm.test", sjm, TypePerimetre.ECOLE, null,
        "DONNEES_IMPORTER", "DOSSIER_CONSULTER"));
  }

  @Test
  void lImportEnregistreLesLignesValidesAvecLeurProvenanceEtSeConsulte() throws Exception {
    // Étant donné l'aperçu du CSV : seule la ligne du niveau inconnu est en anomalie
    Long importId = lireId(televerser(gestionnaireSji, refSji.annee, "etudiants.csv", utf8(CSV))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.anomalies.length()").value(1))
        .andExpect(jsonPath("$.anomalies[0].ligne").value(5))
        .andExpect(jsonPath("$.anomalies[0].code").value("NIVEAU_INCONNU"))
        .andReturn().getResponse().getContentAsString());

    // Quand le gestionnaire valide
    valider(gestionnaireSji, importId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importees").value(3))
        .andExpect(jsonPath("$.enAnomalie").value(1));

    // Alors étudiants et inscriptions existent, avec la provenance de l'import
    ContexteEcole.executerPour(sji, () -> {
      List<InscriptionAnnuelle> enregistrees = inscriptions.findAll();
      assertThat(enregistrees).hasSize(3)
          .allSatisfy(i -> assertThat(i.getImportId()).isEqualTo(importId));
      assertThat(etudiants.findByMatriculeIn(List.of("ETU-0001", "ETU-0004")))
          .extracting("matricule").containsExactly("ETU-0001");
      return null;
    });
    // Et se consultent : recherche, fiche, population d'un niveau
    mockMvc.perform(get("/api/v1/etudiants").param("q", "etu-000").with(jeton(gestionnaireSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(3))
        .andExpect(jsonPath("$.content[0].nom").value("Essai"));
    mockMvc.perform(get("/api/v1/inscriptions-annuelles").with(jeton(gestionnaireSji))
            .param("anneeId", refSji.annee.toString()).param("niveauId", refSji.ing1.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(2))
        .andExpect(jsonPath("$.content[0].etudiant.matricule").value("ETU-0001"))
        .andExpect(jsonPath("$.content[0].classeLibelle").value("ING1-A"))
        .andExpect(jsonPath("$.content[0].dateInscription").value("2026-10-01"));
    Long chloe = ContexteEcole.executerPour(sji,
        () -> etudiants.findByMatriculeIn(List.of("ETU-0003")).getFirst().getId());
    mockMvc.perform(get("/api/v1/etudiants/" + chloe).with(jeton(gestionnaireSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.etudiant.nomComplet").value("Chloé Essai"))
        .andExpect(jsonPath("$.inscriptions[0].specialiteCode").value("GL"))
        .andExpect(jsonPath("$.inscriptions[0].statut").value("PASSANT"));
  }

  @Test
  void unSecondImportDesMemesEtudiantsNeCreeNiDoublonNiSecondeInscription() throws Exception {
    // Étant donné le CSV déjà importé
    valider(gestionnaireSji, lireId(televerser(gestionnaireSji, refSji.annee, "etudiants.csv",
        utf8(CSV)).andReturn().getResponse().getContentAsString()));

    // Quand les mêmes étudiants arrivent dans un classeur
    byte[] xlsx = classeur(List.of(
        List.of("matricule", "nom", "prenom", "niveau", "filiere", "statut"),
        List.of("ETU-0001", "Exemple", "Alice", "ING1", "TC", "NOUVEAU"),
        List.of("ETU-0002", "Modele", "Bruno", "ING2", "TC", "NOUVEAU")));
    Long second = lireId(televerser(gestionnaireSji, refSji.annee, "etudiants.xlsx", xlsx)
        .andExpect(jsonPath("$.anomalies[0].code").value("INSCRIPTION_EXISTANTE"))
        .andExpect(jsonPath("$.anomalies[1].code").value("INSCRIPTION_EXISTANTE"))
        .andReturn().getResponse().getContentAsString());

    // Alors rien n'est enregistré
    valider(gestionnaireSji, second).andExpect(jsonPath("$.importees").value(0));
    ContexteEcole.executerPour(sji, () -> {
      assertThat(etudiants.count()).isEqualTo(3);
      assertThat(inscriptions.count()).isEqualTo(3);
      return null;
    });
  }

  // Le périmètre (A8, HORS_PERIMETRE et 403 sur un autre niveau) est vérifié par
  // TraitementEtudiantsTest et EtudiantServiceImplTest : un refus de périmètre est journalisé
  // dans sa propre transaction, qui ne voit pas les écoles créées par ce test.

  @Test
  void laConsultationExigeLaPermissionDossierConsulter() throws Exception {
    SessionUtilisateur importeur = session(avecRole("import@sji.test", sji, TypePerimetre.ECOLE,
        null, "DONNEES_IMPORTER"));
    mockMvc.perform(get("/api/v1/etudiants").with(jeton(importeur)))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/v1/inscriptions-annuelles").with(jeton(importeur))
            .param("anneeId", refSji.annee.toString()).param("niveauId", refSji.ing1.toString()))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/v1/etudiants")).andExpect(status().isUnauthorized());
  }

  @Test
  void chaqueEcoleRattacheSesLignesASonPropreReferentiel() throws Exception {
    // Étant donné le même fichier importé par SJI puis par SJM (mêmes codes)
    valider(gestionnaireSji, lireId(televerser(gestionnaireSji, refSji.annee, "etudiants.csv",
        utf8(CSV)).andReturn().getResponse().getContentAsString()));
    valider(gestionnaireSjm, lireId(televerser(gestionnaireSjm, refSjm.annee, "etudiants.csv",
        utf8(CSV)).andReturn().getResponse().getContentAsString()))
        .andExpect(jsonPath("$.importees").value(3));

    // Alors les inscriptions de SJM visent les niveaux de SJM, et chacune ne voit que les siens
    ContexteEcole.executerPour(sjm, () -> {
      assertThat(inscriptions.findAll()).extracting(i -> i.getNiveau().getId())
          .containsOnly(refSjm.ing1, refSjm.ing3);
      return null;
    });
    Long alice = ContexteEcole.executerPour(sji,
        () -> etudiants.findByMatriculeIn(List.of("ETU-0001")).getFirst().getId());
    mockMvc.perform(get("/api/v1/etudiants/" + alice).with(jeton(gestionnaireSjm)))
        .andExpect(status().isNotFound());
    mockMvc.perform(get("/api/v1/inscriptions-annuelles").with(jeton(gestionnaireSjm))
            .param("anneeId", refSji.annee.toString()).param("niveauId", refSji.ing1.toString()))
        .andExpect(status().isNotFound());
  }

  // --- Outils ---

  /** Identifiants du référentiel fictif d'une école. */
  private record Referentiel(Long annee, Long ing1, Long ing3) {}

  private Referentiel referentiel() {
    Cycle ing = persister(new Cycle("ING", "Cycle ingénieur"));
    Niveau ing1 = persister(new Niveau("ING1", 1, "Ingénieur 1", false, ing));
    Niveau ing2 = persister(new Niveau("ING2", 2, "Ingénieur 2", false, ing));
    Niveau ing3 = persister(new Niveau("ING3", 3, "Ingénieur 3", false, ing));
    Filiere tc = persister(new Filiere("TC", "Tronc commun", ing, List.of(ing1, ing2)));
    Filiere isi = persister(new Filiere("ISI", "Systèmes d'information", ing, List.of(ing3)));
    persister(new Specialite("GL", "Génie logiciel", isi));
    AnneeAcademique annee = new AnneeAcademique("2026-2027", LocalDate.of(2026, 10, 1),
        LocalDate.of(2027, 7, 31));
    annee.ouvrir();
    persister(annee);
    persister(new Classe(annee, "ING1-A", ing1, tc, null));
    entityManager.flush();
    return new Referentiel(annee.getId(), ing1.getId(), ing3.getId());
  }

  private <T> T persister(T entite) {
    entityManager.persist(entite);
    return entite;
  }

  private ResultActions televerser(SessionUtilisateur session, Long anneeId, String nom,
      byte[] contenu) throws Exception {
    return mockMvc.perform(multipart("/api/v1/imports")
        .file(new MockMultipartFile("fichier", nom, "application/octet-stream", contenu))
        .with(jeton(session))
        .param("type", "ETUDIANTS_INSCRIPTIONS")
        .param("anneeId", anneeId.toString()));
  }

  private ResultActions valider(SessionUtilisateur session, Long importId) throws Exception {
    return mockMvc.perform(post("/api/v1/imports/" + importId + "/validation")
        .with(jeton(session)).contentType(MediaType.APPLICATION_JSON).content("{}"));
  }

  private Utilisateur avecRole(String courriel, Long ecoleId, TypePerimetre perimetre,
      Long perimetreId, String... codes) {
    Role role = new Role("ROLE_" + courriel.hashCode(), "Rôle de test", ecoleId);
    for (String code : codes) {
      role.accorder(permissions.findByCode(code).orElseThrow());
    }
    roles.save(role);
    Utilisateur utilisateur = new Utilisateur(courriel, "Pré", "Nom", ecoleId);
    utilisateur.affecter(role, perimetre, perimetreId, LocalDate.of(2020, 1, 1), null);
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
