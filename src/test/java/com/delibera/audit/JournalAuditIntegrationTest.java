package com.delibera.audit;

import static com.delibera.audit.fixtures.EntreesFictives.classeCreee;
import static com.delibera.audit.fixtures.EntreesFictives.decision;
import static com.delibera.audit.fixtures.EntreesFictives.ecoleCreee;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.audit.repository.CriteresJournal;
import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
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
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * CU11 de bout en bout sur PostgreSQL (SPEC, section 11) : permission, isolation, filtres,
 * recherche sans casse ni accents (V10), détail, export XLSX journalisé.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class JournalAuditIntegrationTest {

  private static final String JOURNAL = "/api/v1/journal-audit";
  private static final LocalDateTime JUILLET = LocalDateTime.of(2026, 7, 10, 9, 30);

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

  private Long sji;
  private SessionUtilisateur auditeurSji;
  private SessionUtilisateur sansDroitSji;
  private SessionUtilisateur auditeurSjm;
  private Long decisionSji;
  private Long decisionSjm;

  @BeforeEach
  void preparer() {
    sji = ecoles.save(new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    Long sjm = ecoles.save(new Ecole("SJM", "Saint-Jean Management", "SJM", "Africa/Douala",
        false, LocalDate.of(2026, 9, 1))).getId();
    auditeurSji = session(auditeur("audit@sji.test", sji));
    sansDroitSji = session(new Utilisateur("rien@sji.test", "Sans", "Droit", sji));
    auditeurSjm = session(auditeur("audit@sjm.test", sjm));
    Long paul = utilisateurs.save(new Utilisateur("paul@sji.test", "Paul", "NGONO", sji))
        .getId();

    // SJI : deux décisions sur le même dossier (juillet et juin), une classe créée en juillet
    decisionSji = journal.save(decision(sji, paul, 3401L, JUILLET)).getId();
    journal.save(decision(sji, paul, 3300L, JUILLET.minusMonths(1)));
    journal.save(classeCreee(sji, paul, JUILLET.plusDays(1)));
    // SJM : une décision
    decisionSjm = journal.save(decision(sjm, null, 9901L, JUILLET)).getId();
  }

  @Test
  void lesRoutesExigentUnJetonEtAuditConsulter() throws Exception {
    for (String route : List.of(JOURNAL, JOURNAL + "/actions", JOURNAL + "/export",
        JOURNAL + "/" + decisionSji)) {
      mockMvc.perform(get(route)).andExpect(status().isUnauthorized());
      mockMvc.perform(get(route).with(jeton(sansDroitSji))).andExpect(status().isForbidden());
      mockMvc.perform(get(route).with(jeton(auditeurSji))).andExpect(status().isOk());
    }
  }

  @Test
  void lAuditeurNeVoitQueSonEcoleDuPlusRecentAuPlusAncien() throws Exception {
    mockMvc.perform(get(JOURNAL).with(jeton(auditeurSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.size").value(50))
        .andExpect(jsonPath("$.content[0].action").value("REFERENTIEL_CLASSE_CREATION"))
        .andExpect(jsonPath("$.content[0].libelleAction").value("Classe créée"))
        .andExpect(jsonPath("$.content[1].auteur").value("Paul NGONO"))
        .andExpect(jsonPath("$.content[1].categorieAction").value("DELIBERATION"))
        .andExpect(jsonPath("$.content[1].dateAction").value("2026-07-10T09:30:00Z"));

    // SJM ne voit ni la liste ni le détail d'une entrée de SJI
    mockMvc.perform(get(JOURNAL).with(jeton(auditeurSjm)))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].id").value(decisionSjm));
    mockMvc.perform(get(JOURNAL + "/" + decisionSji).with(jeton(auditeurSjm)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
  }

  @Test
  void lesFiltresSeCombinentEtLaRechercheIgnoreCasseEtAccents() throws Exception {
    // Recherche « sji24-0157 » dans l'objet, sans tenir compte de la casse
    mockMvc.perform(get(JOURNAL).param("texte", "sji24-0157").with(jeton(auditeurSji)))
        .andExpect(jsonPath("$.totalElements").value(2));
    // « genie logiciel » trouve « Génie logiciel » dans le motif
    mockMvc.perform(get(JOURNAL).param("texte", "GENIE logiciel").with(jeton(auditeurSji)))
        .andExpect(jsonPath("$.totalElements").value(2));
    // Les jokers saisis sont cherchés tels quels
    mockMvc.perform(get(JOURNAL).param("texte", "%").with(jeton(auditeurSji)))
        .andExpect(jsonPath("$.totalElements").value(0));
    // Filtre par délibération
    mockMvc.perform(get(JOURNAL).param("deliberationId", "3401").with(jeton(auditeurSji)))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].id").value(decisionSji));
    // Juillet seulement (jours de Douala), et l'action
    mockMvc.perform(get(JOURNAL).param("du", "2026-07-01").param("au", "2026-07-10")
            .param("action", "DECISION_JURY").with(jeton(auditeurSji)))
        .andExpect(jsonPath("$.totalElements").value(1));
    // Catégorie : deux décisions en « Délibération », la classe créée en « Autre », rien en
    // « Sécurité »
    mockMvc.perform(get(JOURNAL).param("categorie", "DELIBERATION").with(jeton(auditeurSji)))
        .andExpect(jsonPath("$.totalElements").value(2));
    mockMvc.perform(get(JOURNAL).param("categorie", "AUTRE").with(jeton(auditeurSji)))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].action").value("REFERENTIEL_CLASSE_CREATION"));
    mockMvc.perform(get(JOURNAL).param("categorie", "SECURITE").with(jeton(auditeurSji)))
        .andExpect(jsonPath("$.totalElements").value(0));
    // Entité et objet
    mockMvc.perform(get(JOURNAL).param("entite", "Classe").param("entiteId", "301")
            .with(jeton(auditeurSji)))
        .andExpect(jsonPath("$.totalElements").value(1));
    // Période à l'envers
    mockMvc.perform(get(JOURNAL).param("du", "2026-08-01").param("au", "2026-07-01")
            .with(jeton(auditeurSji)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("PERIODE_INVALIDE"));
  }

  @Test
  void leDetailDonneLesValeursEtLHistoriqueDuDossier() throws Exception {
    mockMvc.perform(get(JOURNAL + "/" + decisionSji).with(jeton(auditeurSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.entree.motif").value("Assiduité et progression en Génie logiciel"))
        .andExpect(jsonPath("$.entree.adresseIp").value("196.168.12.4"))
        .andExpect(jsonPath("$.ancienneValeur.decision").value("SOUS_CONDITION"))
        .andExpect(jsonPath("$.nouvelleValeur.decision").value("ADMIS"))
        .andExpect(jsonPath("$.historique.length()").value(2))
        .andExpect(jsonPath("$.historique[0].id").value(decisionSji));
  }

  @Test
  void leCatalogueDonneLibelleEtCategorie() throws Exception {
    mockMvc.perform(get(JOURNAL + "/actions").with(jeton(auditeurSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.code == 'REFUS_ACCES')].categorie").value("SECURITE"))
        .andExpect(jsonPath("$[?(@.code == 'NOTE_REMPLACEE')].libelle").value("Note remplacée"));
  }

  @Test
  void lExportContientExactementLesEntreesFiltreesEtEstJournalise() throws Exception {
    // Quand l'auditeur exporte juillet
    byte[] classeur = mockMvc.perform(get(JOURNAL + "/export").param("du", "2026-07-01")
            .param("au", "2026-07-31").with(jeton(auditeurSji)))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .andExpect(header().string("Content-Disposition",
            containsString("journal-audit-SJI-2026-07-01_2026-07-31.xlsx")))
        .andReturn().getResponse().getContentAsByteArray();

    // Alors il contient les deux entrées de juillet, dates à Douala (UTC+1)
    try (ReadableWorkbook lu = new ReadableWorkbook(new ByteArrayInputStream(classeur))) {
      List<Row> lignes = lu.getFirstSheet().read();
      assertThat(lignes).hasSize(3);
      assertThat(lignes.get(1).getCellText(3)).isEqualTo("REFERENTIEL_CLASSE_CREATION");
      assertThat(lignes.get(2).getCellAsDate(0)).contains(LocalDateTime.of(2026, 7, 10, 10, 30));
      assertThat(lignes.get(2).getCellText(1)).isEqualTo("Paul NGONO");
    }
    // Et l'export laisse une entrée JOURNAL_EXPORTE, au nom de l'auditeur
    var exports = ContexteEcole.executerPour(sji,
        () -> journal.rechercher(new CriteresJournal(sji, null, null, null, "JOURNAL_EXPORTE",
            null, null, null, null, null, null), PageRequest.of(0, 5)).getContent());
    assertThat(exports).singleElement().satisfies(e -> {
      assertThat(e.getUtilisateurId()).isEqualTo(auditeurSji.getUtilisateur().getId());
      assertThat(e.getResume()).isEqualTo("2 entrée(s) exportée(s)");
      assertThat(e.getNouvelleValeur()).contains("\"lignes\":2");
    });
  }

  // --- Outils ---

  @Test
  void laPlateformeNeVoitQueLesEntreesSansEcole() throws Exception {
    // Étant donné l'administrateur de la plateforme (rôle prédéfini, V5 et V11) et une école créée
    Role rolePlateforme = roles.findByCodeAndEcoleIdIsNull("ADMIN_PLATEFORME").orElseThrow();
    Utilisateur ada = new Utilisateur("ada@plateforme.test", "Ada", "Min", null);
    ada.affecter(rolePlateforme, TypePerimetre.ECOLE, null, LocalDate.of(2020, 1, 1), null);
    SessionUtilisateur plateforme = session(ada);
    Long creation = journal.save(ecoleCreee(ada.getId(), JUILLET)).getId();

    // Quand elle consulte le journal, alors seule l'entrée sans école apparaît
    mockMvc.perform(get(JOURNAL).with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].action").value("ECOLE_CREEE"));
    mockMvc.perform(get(JOURNAL + "/" + creation).with(jeton(plateforme)))
        .andExpect(status().isOk());
    // Et aucune entrée d'une école ne lui est ouverte (BNF13)
    mockMvc.perform(get(JOURNAL + "/" + decisionSji).with(jeton(plateforme)))
        .andExpect(status().isNotFound());
    mockMvc.perform(get(JOURNAL + "/export").with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition", containsString("journal-audit-")));
    // L'auditeur d'une école ne voit pas l'entrée de la plateforme
    mockMvc.perform(get(JOURNAL + "/" + creation).with(jeton(auditeurSji)))
        .andExpect(status().isNotFound());
  }

  private Utilisateur auditeur(String courriel, Long ecoleId) {
    Role role = new Role("AUDIT_" + Math.abs(courriel.hashCode()), "Auditeur de test", ecoleId);
    role.accorder(permissions.findByCode("AUDIT_CONSULTER").orElseThrow());
    roles.save(role);
    Utilisateur utilisateur = new Utilisateur(courriel, "Aude", "Iteur", ecoleId);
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
}
