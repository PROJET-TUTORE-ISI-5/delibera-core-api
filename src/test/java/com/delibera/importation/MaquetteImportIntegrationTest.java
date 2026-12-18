package com.delibera.importation;

import static com.delibera.importation.fixtures.FichiersFictifs.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.MotifInscriptionEC;
import com.delibera.importation.repository.InscriptionPedagogiqueRepository;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Semestre;
import com.delibera.referentiel.service.ReferentielService;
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
 * Lot 3 de M5 de bout en bout : import de la maquette (UE et EC ajoutés au catalogue, UE
 * programmées), puis des inscriptions aux enseignements (migration V15). Données fictives.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class MaquetteImportIntegrationTest {

  /** UE-INF1 (ING1, S1) : deux EC ; UE-MAT2 (ING2, S2) : un EC ; UE-ERR : pourcentages faux. */
  private static final String MAQUETTE = """
      semestre;niveau;filiere;specialite;code_ue;libelle_ue;code_ec;libelle_ec;credits;\
      type_evaluation;pourcentage
      S1;ING1;TC;;UE-INF1;Informatique 1;EC-ALGO1;Algorithmique;4;CC;40
      S1;ING1;TC;;UE-INF1;Informatique 1;EC-ALGO1;Algorithmique;4;SN;60
      S1;ING1;TC;;UE-INF1;Informatique 1;EC-PROG1;Programmation;3;SN;100
      2;ING2;TC;;UE-MAT2;Mathématiques 2;EC-ANA2;Analyse 2;5;SN;100
      S1;ING1;TC;;UE-ERR;Erreur;EC-ERR;Erreur;2;SN;90
      """;

  private static final String ETUDIANTS = """
      matricule;nom;prenom;niveau;filiere;specialite;classe;statut;date_inscription
      ETU-0001;Exemple;Alice;ING1;TC;;;NOUVEAU;
      ETU-0002;Modele;Bruno;ING2;TC;;;PASSANT;
      """;

  private static final String INSCRIPTIONS = """
      matricule;code_ec;motif
      ETU-0001;EC-ALGO1;NORMAL
      ETU-0001;EC-PROG1;NORMAL
      ETU-0002;EC-ANA2;NORMAL
      ETU-0002;EC-ALGO1;DETTE
      ETU-0002;EC-PROG1;NORMAL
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
  private ReferentielService referentiel;
  @Autowired
  private InscriptionPedagogiqueRepository inscriptions;
  @Autowired
  private EntityManager entityManager;

  private Long sji;
  private Long annee;
  private SessionUtilisateur gestionnaire;

  @BeforeEach
  void preparer() {
    sji = ecoles.save(new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    annee = ContexteEcole.executerPour(sji, this::referentiel);
    gestionnaire = session(avecRole("gestion@sji.test", sji, "DONNEES_IMPORTER"));
  }

  @Test
  void laMaquettePuisLesInscriptionsAuxEnseignementsSontImportees() throws Exception {
    // Étant donné l'aperçu de la maquette : seule l'UE aux pourcentages faux est en anomalie
    Long maquette = lireId(televerser("MAQUETTE", "maquette.csv", MAQUETTE)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.anomalies.length()").value(1))
        .andExpect(jsonPath("$.anomalies[0].ligne").value(6))
        .andExpect(jsonPath("$.anomalies[0].code").value("POURCENTAGES_INVALIDES"))
        .andReturn().getResponse().getContentAsString());

    // Quand le gestionnaire valide
    valider(maquette)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importees").value(4))
        .andExpect(jsonPath("$.enAnomalie").value(1));

    // Alors les deux UE sont programmées, avec leurs enseignements
    ContexteEcole.executerPour(sji, () -> {
      assertThat(referentiel.maquettes(annee))
          .extracting(m -> m.getUe().getCodeUE(), m -> m.getNiveau().getCode(),
              m -> m.getSemestre().getLibelle(), MaquetteUE::getCredits)
          .containsExactlyInAnyOrder(tuple("UE-INF1", "ING1", "S1", 7),
              tuple("UE-MAT2", "ING2", "S2", 5));
      assertThat(referentiel.ecs()).extracting("codeEC")
          .containsExactlyInAnyOrder("EC-ALGO1", "EC-PROG1", "EC-ANA2");
      return null;
    });

    // Et, les étudiants inscrits, leurs inscriptions aux enseignements s'importent
    valider(lireId(televerser("ETUDIANTS_INSCRIPTIONS", "etudiants.csv", ETUDIANTS)
        .andReturn().getResponse().getContentAsString())).andExpect(status().isOk());
    Long pedagogiques = lireId(televerser("INSCRIPTIONS_PEDAGOGIQUES", "inscriptions.csv",
        INSCRIPTIONS)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.anomalies.length()").value(1))
        .andExpect(jsonPath("$.anomalies[0].ligne").value(6))
        .andExpect(jsonPath("$.anomalies[0].code").value("ENSEIGNEMENT_INTROUVABLE"))
        .andReturn().getResponse().getContentAsString());
    valider(pedagogiques)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importees").value(4));
    ContexteEcole.executerPour(sji, () -> {
      assertThat(inscriptions.findAll())
          .extracting(i -> i.getInscriptionAnnuelle().getEtudiant().getMatricule(),
              i -> i.getEnseignement().getEc().getCodeEC(), InscriptionPedagogique::getMotif,
              InscriptionPedagogique::getImportId)
          .containsExactlyInAnyOrder(
              tuple("ETU-0001", "EC-ALGO1", MotifInscriptionEC.NORMAL, pedagogiques),
              tuple("ETU-0001", "EC-PROG1", MotifInscriptionEC.NORMAL, pedagogiques),
              tuple("ETU-0002", "EC-ANA2", MotifInscriptionEC.NORMAL, pedagogiques),
              tuple("ETU-0002", "EC-ALGO1", MotifInscriptionEC.DETTE, pedagogiques));
      return null;
    });

    // Et un second import des mêmes inscriptions ne crée rien
    televerser("INSCRIPTIONS_PEDAGOGIQUES", "inscriptions.csv", INSCRIPTIONS)
        .andExpect(jsonPath("$.anomalies[?(@.code == 'INSCRIPTION_PEDAGOGIQUE_EXISTANTE')]"
            + ".ligne").value(contains(2, 3, 4, 5)));
  }

  @Test
  void uneUeDejaProgrammeeNEstPasReimportee() throws Exception {
    valider(lireId(televerser("MAQUETTE", "maquette.csv", MAQUETTE)
        .andReturn().getResponse().getContentAsString())).andExpect(status().isOk());
    entityManager.flush();
    entityManager.clear();

    televerser("MAQUETTE", "maquette.csv", MAQUETTE)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.anomalies[?(@.code == 'MAQUETTE_EXISTANTE')].ligne")
            .value(contains(2, 3, 4, 5)));

    ContexteEcole.executerPour(sji, () -> {
      assertThat(referentiel.maquettes(annee)).hasSize(2);
      return null;
    });
  }

  /** École fictive : ING1 et ING2 (tronc commun), année ouverte, semestres S1 et S2. */
  private Long referentiel() {
    Cycle ing = persister(new Cycle("ING", "Cycle ingénieur"));
    Niveau ing1 = persister(new Niveau("ING1", 1, "Ingénieur 1", false, ing));
    Niveau ing2 = persister(new Niveau("ING2", 2, "Ingénieur 2", false, ing));
    persister(new Filiere("TC", "Tronc commun", ing, List.of(ing1, ing2)));
    AnneeAcademique anneeAcademique = new AnneeAcademique("2026-2027",
        LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 31));
    anneeAcademique.ouvrir();
    persister(anneeAcademique);
    persister(new Semestre(anneeAcademique, "S1", 1));
    persister(new Semestre(anneeAcademique, "S2", 2));
    entityManager.flush();
    return anneeAcademique.getId();
  }

  private <T> T persister(T entite) {
    entityManager.persist(entite);
    return entite;
  }

  private ResultActions televerser(String type, String nom, String contenu) throws Exception {
    return mockMvc.perform(multipart("/api/v1/imports")
        .file(new MockMultipartFile("fichier", nom, "application/octet-stream", utf8(contenu)))
        .with(jeton(gestionnaire))
        .param("type", type)
        .param("anneeId", annee.toString()));
  }

  private ResultActions valider(Long importId) throws Exception {
    return mockMvc.perform(post("/api/v1/imports/" + importId + "/validation")
        .with(jeton(gestionnaire)).contentType(MediaType.APPLICATION_JSON).content("{}"));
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
