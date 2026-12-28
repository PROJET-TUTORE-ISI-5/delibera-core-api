package com.delibera.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.securite.config.ContexteEcoleFilter;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import com.delibera.securite.service.EmetteurJetonAcces;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestion des comptes (CU12) et des rôles (CU16) de bout en bout, sur PostgreSQL :
 * permissions relues en base à chaque requête (A8), refus 403, effet immédiat sur les sessions,
 * isolation des écoles.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class GestionComptesIntegrationTest {

  @Autowired
  MockMvc mockMvc;
  @Autowired
  EcoleRepository ecoles;
  @Autowired
  UtilisateurRepository utilisateurs;
  @Autowired
  SessionUtilisateurRepository sessions;
  @Autowired
  RoleRepository roles;
  @Autowired
  EntityManager entityManager;
  @Autowired
  com.delibera.securite.repository.JetonUtilisateurRepository jetons;

  Long sji;
  Long sjm;
  /** Administrateur de SJI (rôle prédéfini ADMIN_ECOLE). */
  SessionUtilisateur adminSji;
  /** Administrateur de SJM. */
  SessionUtilisateur adminSjm;
  /** Compte de SJI sans rôle. */
  SessionUtilisateur sansRole;
  private int compteur;

  @BeforeEach
  void preparer() {
    sji = ecoles.save(new Ecole("SJI", "École d'exemple I", "SJI", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    sjm = ecoles.save(new Ecole("SJM", "École d'exemple M", "SJM", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    Role adminEcole = roles.findByCodeAndEcoleIdIsNull("ADMIN_ECOLE").orElseThrow();
    adminSji = session(compte("admin.sji@ecole.test", sji, adminEcole));
    adminSjm = session(compte("admin.sjm@ecole.test", sjm, adminEcole));
    sansRole = session(compte("sans.role@ecole.test", sji, null));
  }

  // --- CU12 : utilisateurs ---

  @Test
  void sansPermissionLesComptesSontRefuses() throws Exception {
    mockMvc.perform(get("/api/v1/utilisateurs").with(jeton(sansRole)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
    mockMvc.perform(post("/api/v1/utilisateurs/" + adminSji.getUtilisateur().getId()
            + "/desactivation").with(jeton(sansRole)))
        .andExpect(status().isForbidden());
  }

  @Test
  void unCompteSeCreeSeRetrouveEtSeCorrige() throws Exception {
    // Quand
    Long id = creerCompte(adminSji, "P.Mbida@Ecole.test", "{\"roleId\":" + idRole("AUDITEUR")
        + ",\"typePerimetre\":\"ECOLE\",\"dateDebut\":\"2026-09-01\"}");

    // Alors
    mockMvc.perform(get("/api/v1/utilisateurs/" + id).with(jeton(adminSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("p.mbida@ecole.test"))
        .andExpect(jsonPath("$.statut").value("EN_ATTENTE_ACTIVATION"))
        .andExpect(jsonPath("$.affectations[0].roleCode").value("AUDITEUR"))
        .andExpect(jsonPath("$.affectations[0].perimetreLibelle").value("École d'exemple I"));
    mockMvc.perform(get("/api/v1/utilisateurs").param("recherche", "MBIDA")
            .with(jeton(adminSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.content[0].roles[0]").value("Auditeur"))
        .andExpect(jsonPath("$.content[0].partage").value(false));
    mockMvc.perform(patch("/api/v1/utilisateurs/" + id).with(jeton(adminSji))
            .contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"Mbida Essomba\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nom").value("Mbida Essomba"))
        .andExpect(jsonPath("$.prenom").value("Prénom"));
    mockMvc.perform(post("/api/v1/utilisateurs/" + id + "/lien-activation")
            .with(jeton(adminSji)))
        .andExpect(status().isNoContent());
  }

  @Test
  void uneAdresseDejaPriseDansLEcoleEstRefusee() throws Exception {
    mockMvc.perform(post("/api/v1/utilisateurs").with(jeton(adminSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"SANS.ROLE@ecole.test\",\"prenom\":\"A\",\"nom\":\"B\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EMAIL_DEJA_UTILISE"));
  }

  // --- Décision 0044 : un compte, plusieurs écoles ---

  @Test
  void uneEcoleInviteUnCompteDUneAutreQuiAccepteEtChangeDEcole() throws Exception {
    // Quand SJI saisit l'e-mail de l'administrateur de SJM, avec un rôle préparé
    Long id = creerCompte(adminSji, "ADMIN.SJM@ecole.test", "{\"roleId\":"
        + idRole("AUDITEUR") + ",\"typePerimetre\":\"ECOLE\",\"dateDebut\":\"2026-09-01\"}");

    // Alors le compte existant est invité, sans création ni changement d'identité
    assertThat(id).isEqualTo(adminSjm.getUtilisateur().getId());
    mockMvc.perform(get("/api/v1/utilisateurs/" + id).with(jeton(adminSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("INVITATION_ENVOYEE"))
        .andExpect(jsonPath("$.nom").value("Nom"))
        .andExpect(jsonPath("$.partage").value(true))
        .andExpect(jsonPath("$.creeLe").doesNotExist())
        .andExpect(jsonPath("$.affectations[0].roleCode").value("AUDITEUR"));
    // Tant qu'il n'a pas accepté, SJI ne lui est pas accessible
    mockMvc.perform(get("/api/v1/moi").with(jeton(adminSjm)))
        .andExpect(jsonPath("$.autresEcoles").isEmpty());
    changerEcole(adminSjm, sji).andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("ECOLE_INACCESSIBLE"));
    mockMvc.perform(post("/api/v1/utilisateurs/" + id + "/desactivation")
            .with(jeton(adminSji)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INVITATION_EN_ATTENTE"));

    // Quand il accepte par le lien reçu
    String lien = lienInvitation(id, sji);
    mockMvc.perform(post("/api/v1/auth/invitation/contexte")
            .contentType(MediaType.APPLICATION_JSON).content("{\"jeton\":\"" + lien + "\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sigleEcole").value("SJI"));
    mockMvc.perform(post("/api/v1/auth/invitation/acceptation")
            .contentType(MediaType.APPLICATION_JSON).content("{\"jeton\":\"" + lien + "\"}"))
        .andExpect(status().isOk());
    entityManager.flush();
    entityManager.clear();

    // Alors SJI apparaît dans son sélecteur et il peut y travailler
    mockMvc.perform(get("/api/v1/moi").with(jeton(adminSjm)))
        .andExpect(jsonPath("$.ecole.sigle").value("SJM"))
        .andExpect(jsonPath("$.autresEcoles[0].sigle").value("SJI"));
    changerEcole(adminSjm, sji).andExpect(status().isOk())
        .andExpect(jsonPath("$.jetonAcces").isNotEmpty());
    assertThat(sessions.findById(adminSjm.getId()).orElseThrow().getEcoleId()).isEqualTo(sji);
    // Le lien ne sert qu'une fois
    mockMvc.perform(post("/api/v1/auth/invitation/acceptation")
            .contentType(MediaType.APPLICATION_JSON).content("{\"jeton\":\"" + lien + "\"}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("INVITATION_INVALIDE"));
    // Son identité ne se modifie plus depuis SJI
    mockMvc.perform(patch("/api/v1/utilisateurs/" + id).with(jeton(adminSji))
            .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"autre@ecole.test\"}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("COMPTE_PARTAGE"));

    // Quand SJI le retire, SJM ne change pas
    mockMvc.perform(delete("/api/v1/utilisateurs/" + id + "/rattachement")
            .with(jeton(adminSji)))
        .andExpect(status().isNoContent());
    entityManager.flush();
    entityManager.clear();
    Utilisateur retire = utilisateurs.findById(id).orElseThrow();
    assertThat(retire.rattachement(sji)).isEmpty();
    assertThat(retire.peutTravaillerDans(sjm)).isTrue();
    assertThat(retire.affectationsValides(LocalDate.now(), sji)).isEmpty();
  }

  @Test
  void refuserUneInvitationRetireLeRattachementPrepare() throws Exception {
    Long id = creerCompte(adminSji, "admin.sjm@ecole.test", "");
    String lien = lienInvitation(id, sji);

    mockMvc.perform(post("/api/v1/auth/invitation/refus")
            .contentType(MediaType.APPLICATION_JSON).content("{\"jeton\":\"" + lien + "\"}"))
        .andExpect(status().isOk());
    entityManager.flush();
    entityManager.clear();

    assertThat(utilisateurs.findById(id).orElseThrow().rattachement(sji)).isEmpty();
    mockMvc.perform(get("/api/v1/utilisateurs/" + id).with(jeton(adminSji)))
        .andExpect(status().isNotFound());
  }

  private org.springframework.test.web.servlet.ResultActions changerEcole(
      SessionUtilisateur session, Long ecole) throws Exception {
    return mockMvc.perform(post("/api/v1/moi/ecole-active").with(jeton(session))
        .contentType(MediaType.APPLICATION_JSON).content("{\"ecoleId\":" + ecole + "}"));
  }

  /**
   * Lien d'invitation connu du test : le vrai ne part que par e-mail. Un nouveau jeton remplace
   * celui de l'invitation, comme un renvoi.
   */
  private String lienInvitation(Long utilisateurId, Long ecole) {
    String lien = "lien-invitation-" + utilisateurId + "-" + ecole;
    jetons.save(com.delibera.securite.domaine.JetonUtilisateur.invitation(
        utilisateurs.findById(utilisateurId).orElseThrow(), ecole,
        com.delibera.securite.service.JetonsAleatoires.empreinte(lien),
        LocalDateTime.now(ZoneOffset.UTC).plusDays(7)));
    entityManager.flush();
    return lien;
  }

  @Test
  void uneEcoleNeVoitNiNeModifieLesComptesDUneAutre() throws Exception {
    Long compteSji = sansRole.getUtilisateur().getId();

    mockMvc.perform(get("/api/v1/utilisateurs").with(jeton(adminSjm)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[?(@.email == 'sans.role@ecole.test')]").isEmpty());
    mockMvc.perform(get("/api/v1/utilisateurs/" + compteSji).with(jeton(adminSjm)))
        .andExpect(status().isNotFound());
    mockMvc.perform(post("/api/v1/utilisateurs/" + compteSji + "/desactivation")
            .with(jeton(adminSjm)))
        .andExpect(status().isNotFound());
    assertThat(utilisateurs.findById(compteSji).orElseThrow().isActif()).isTrue();
  }

  @Test
  void unCycleDUneAutreEcoleNePeutPasServirDePerimetre() throws Exception {
    Long cycleSji = creerCycle(adminSji);
    Long cycleSjm = creerCycle(adminSjm);
    // Chaque requête réelle a sa propre session : on vide le cache de premier niveau.
    entityManager.flush();
    entityManager.clear();
    Long compte = sansRole.getUtilisateur().getId();
    String corps = "{\"roleId\":" + idRole("GESTIONNAIRE_ACADEMIQUE")
        + ",\"typePerimetre\":\"CYCLE\",\"perimetreId\":%d,\"dateDebut\":\"2026-09-01\"}";

    mockMvc.perform(post("/api/v1/utilisateurs/" + compte + "/affectations")
            .with(jeton(adminSji)).contentType(MediaType.APPLICATION_JSON)
            .content(corps.formatted(cycleSjm)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("PERIMETRE_INTROUVABLE"));
    mockMvc.perform(post("/api/v1/utilisateurs/" + compte + "/affectations")
            .with(jeton(adminSji)).contentType(MediaType.APPLICATION_JSON)
            .content(corps.formatted(cycleSji)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.perimetreLibelle").value("Ingénieur"));
  }

  @Test
  void desactiverUnCompteCoupeSaSessionDesLaRequeteSuivante() throws Exception {
    // Étant donné un second administrateur connecté
    Role adminEcole = roles.findByCodeAndEcoleIdIsNull("ADMIN_ECOLE").orElseThrow();
    SessionUtilisateur autreAdmin = session(compte("autre.admin@ecole.test", sji, adminEcole));
    mockMvc.perform(get("/api/v1/utilisateurs").with(jeton(autreAdmin)))
        .andExpect(status().isOk());

    // Quand il est désactivé
    mockMvc.perform(post("/api/v1/utilisateurs/" + autreAdmin.getUtilisateur().getId()
            + "/desactivation").with(jeton(adminSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("DESACTIVE"))
        .andExpect(jsonPath("$.sessionsOuvertes").value(0));

    // Alors son jeton ne vaut plus rien
    mockMvc.perform(get("/api/v1/utilisateurs").with(jeton(autreAdmin)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void retirerUnRoleCoupeLaSessionDuCompte() throws Exception {
    Role adminEcole = roles.findByCodeAndEcoleIdIsNull("ADMIN_ECOLE").orElseThrow();
    SessionUtilisateur autreAdmin = session(compte("autre.admin@ecole.test", sji, adminEcole));
    Long affectation = autreAdmin.getUtilisateur().getAffectations().getFirst().getId();

    mockMvc.perform(delete("/api/v1/utilisateurs/" + autreAdmin.getUtilisateur().getId()
            + "/affectations/" + affectation).with(jeton(adminSji)))
        .andExpect(status().isNoContent());

    mockMvc.perform(get("/api/v1/utilisateurs").with(jeton(autreAdmin)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void laListeSeFiltreParEtatDuCompte() throws Exception {
    // Étant donné un compte de SJI dans chaque état (admin.sji et sans.role attendent leur
    // activation : ils n'ont pas de mot de passe)
    LocalDateTime maintenant = LocalDateTime.now(ZoneOffset.UTC);
    Utilisateur actif = compte("actif@ecole.test", sji, null);
    actif.changerMotDePasse("$2a$10$empreinte.fictive", maintenant);
    utilisateurs.save(actif);
    Utilisateur verrouille = compte("verrou@ecole.test", sji, null);
    verrouille.changerMotDePasse("$2a$10$empreinte.fictive", maintenant);
    verrouille.enregistrerEchec(1, Duration.ofHours(1), maintenant);
    utilisateurs.save(verrouille);
    Utilisateur desactive = compte("desactive@ecole.test", sji, null);
    desactive.desactiver();
    utilisateurs.save(desactive);

    // Alors chaque état ne renvoie que ses comptes, sans ceux de SJM
    attendre("ACTIF", null, 1, "actif@ecole.test");
    attendre("VERROUILLE", null, 1, "verrou@ecole.test");
    attendre("DESACTIVE", null, 1, "desactive@ecole.test");
    attendre("EN_ATTENTE_ACTIVATION", null, 2, null);
    // Et le filtre se combine avec la recherche
    attendre("VERROUILLE", "VERROU", 1, "verrou@ecole.test");
    attendre("VERROUILLE", "actif", 0, null);
  }

  private void attendre(String statut, String recherche, int total, String email)
      throws Exception {
    var requete = get("/api/v1/utilisateurs").param("statut", statut).with(jeton(adminSji));
    if (recherche != null) {
      requete.param("recherche", recherche);
    }
    var resultat = mockMvc.perform(requete)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(total));
    if (email != null) {
      resultat.andExpect(jsonPath("$.content[0].email").value(email))
          .andExpect(jsonPath("$.content[0].statut").value(statut));
    }
  }

  @Test
  void unEtatInconnuEstRefuse() throws Exception {
    mockMvc.perform(get("/api/v1/utilisateurs").param("statut", "SUSPENDU")
            .with(jeton(adminSji)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void deverrouillerUnCompteQuiNeLEstPasEstUnConflit() throws Exception {
    mockMvc.perform(post("/api/v1/utilisateurs/" + sansRole.getUtilisateur().getId()
            + "/deverrouillage").with(jeton(adminSji)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("COMPTE_NON_VERROUILLE"));
  }

  // --- CU16 : rôles ---

  @Test
  void sansJetonLesRolesSontRefuses() throws Exception {
    mockMvc.perform(get("/api/v1/roles")).andExpect(status().isUnauthorized());
  }

  @Test
  void sansPermissionLesRoutesDesRolesSontRefusees() throws Exception {
    mockMvc.perform(get("/api/v1/roles").with(jeton(sansRole)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
    mockMvc.perform(get("/api/v1/permissions").with(jeton(sansRole)))
        .andExpect(status().isForbidden());
    mockMvc.perform(post("/api/v1/roles").with(jeton(sansRole))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"X\",\"libelle\":\"X\",\"permissions\":[]}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void lesAutoritesPoseesDansLeJetonSontIgnorees() throws Exception {
    mockMvc.perform(get("/api/v1/permissions").with(jeton(sansRole)
            .authorities(new SimpleGrantedAuthority("ROLE_GERER"))))
        .andExpect(status().isForbidden());
  }

  @Test
  void lAdministrateurDEcoleVoitLesQuatreRolesPredefinisSaufCeluiDeLaPlateforme()
      throws Exception {
    mockMvc.perform(get("/api/v1/roles").with(jeton(adminSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(3))
        .andExpect(jsonPath("$[?(@.code == 'ADMIN_PLATEFORME')]").isEmpty())
        .andExpect(jsonPath("$[?(@.code == 'MEMBRE_JURY')]").isEmpty());
    mockMvc.perform(get("/api/v1/permissions").with(jeton(adminSji)))
        .andExpect(status().isOk())
        // 19 permissions (dont NOTE_SAISIR, V19), moins ECOLE_GERER réservée à la plateforme
        .andExpect(jsonPath("$.length()").value(18))
        .andExpect(jsonPath("$[?(@.code == 'ECOLE_GERER')]").isEmpty());
  }

  @Test
  void unRolePersonnaliseSeCreeSeModifieEtSeSupprime() throws Exception {
    Long roleId = creerRole(adminSji, "GESTION_DONNEES", "DONNEES_IMPORTER");

    mockMvc.perform(put("/api/v1/roles/" + roleId).with(jeton(adminSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"libelle\":\"Gestion\",\"permissions\":[\"STATS_CONSULTER\"]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.permissions[0]").value("STATS_CONSULTER"));
    mockMvc.perform(delete("/api/v1/roles/" + roleId).with(jeton(adminSji)))
        .andExpect(status().isNoContent());
  }

  @Test
  void ecoleGererEstRefuseeEtUnCodeNePeutPasReprendreUnRolePredefini() throws Exception {
    mockMvc.perform(post("/api/v1/roles").with(jeton(adminSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"PIRATE\",\"libelle\":\"P\",\"permissions\":[\"ECOLE_GERER\"]}"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("PERMISSION_RESERVEE_PLATEFORME"));
    mockMvc.perform(post("/api/v1/roles").with(jeton(adminSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"auditeur\",\"libelle\":\"A\",\"permissions\":[]}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CODE_ROLE_DEJA_UTILISE"));
  }

  @Test
  void unRolePredefiniEstEnLectureSeuleMaisSeDuplique() throws Exception {
    Long auditeur = roles.findByCodeAndEcoleIdIsNull("AUDITEUR").orElseThrow().getId();

    mockMvc.perform(put("/api/v1/roles/" + auditeur).with(jeton(adminSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"libelle\":\"Autre\",\"permissions\":[]}"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("ROLE_PREDEFINI_NON_MODIFIABLE"));
    mockMvc.perform(post("/api/v1/roles/" + auditeur + "/duplication").with(jeton(adminSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"AUDITEUR_EXTERNE\",\"libelle\":\"Auditeur externe\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.predefini").value(false))
        .andExpect(jsonPath("$.permissions.length()").value(3));
  }

  @Test
  void unRoleEncoreAttribueNeSeSupprimePas() throws Exception {
    Long roleId = creerRole(adminSji, "GESTION_DONNEES", "DONNEES_IMPORTER");
    Utilisateur titulaire = utilisateurs.findById(sansRole.getUtilisateur().getId()).orElseThrow();
    titulaire.affecter(roles.findById(roleId).orElseThrow(), TypePerimetre.ECOLE, null,
        LocalDate.of(2026, 1, 1), null);

    mockMvc.perform(delete("/api/v1/roles/" + roleId).with(jeton(adminSji)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ROLE_ATTRIBUE"));
  }

  @Test
  void unRoleModifieSAppliqueDesLaRequeteSuivante() throws Exception {
    // Étant donné un compte dont le rôle n'accorde pas ROLE_GERER
    Long roleId = creerRole(adminSji, "LECTEUR", "STATS_CONSULTER");
    Utilisateur titulaire = utilisateurs.findById(sansRole.getUtilisateur().getId()).orElseThrow();
    titulaire.affecter(roles.findById(roleId).orElseThrow(), TypePerimetre.ECOLE, null,
        LocalDate.of(2026, 1, 1), null);
    mockMvc.perform(get("/api/v1/permissions").with(jeton(sansRole)))
        .andExpect(status().isForbidden());

    // Quand l'administrateur lui ajoute ROLE_GERER
    mockMvc.perform(put("/api/v1/roles/" + roleId).with(jeton(adminSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"libelle\":\"Lecteur\",\"permissions\":[\"ROLE_GERER\"]}"))
        .andExpect(status().isOk());

    // Alors le même jeton suffit dès la requête suivante
    mockMvc.perform(get("/api/v1/permissions").with(jeton(sansRole)))
        .andExpect(status().isOk());
  }

  @Test
  void uneEcoleNeVoitPasLesRolesDUneAutre() throws Exception {
    Long roleSji = creerRole(adminSji, "GESTION_DONNEES", "DONNEES_IMPORTER");

    mockMvc.perform(get("/api/v1/roles").with(jeton(adminSjm)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.code == 'GESTION_DONNEES')]").isEmpty());
    mockMvc.perform(delete("/api/v1/roles/" + roleSji).with(jeton(adminSjm)))
        .andExpect(status().isNotFound());
    // Le même code reste libre dans l'autre école.
    creerRole(adminSjm, "GESTION_DONNEES", "STATS_CONSULTER");
  }

  // --- Outils ---

  Long idRole(String code) {
    return roles.findByCodeAndEcoleIdIsNull(code).orElseThrow().getId();
  }

  Long creerCompte(SessionUtilisateur admin, String email, String affectation) throws Exception {
    String corps = mockMvc.perform(post("/api/v1/utilisateurs").with(jeton(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"" + email + "\",\"prenom\":\"Prénom\",\"nom\":\"Mbida\","
                + "\"affectations\":[" + affectation + "]}"))
        .andExpect(status().isCreated())
        .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    return ((Number) JsonPath.read(corps, "$.id")).longValue();
  }

  Long creerCycle(SessionUtilisateur admin) throws Exception {
    String corps = mockMvc.perform(post("/api/v1/cycles").with(jeton(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"ING\",\"libelle\":\"Ingénieur\"}"))
        .andExpect(status().isCreated())
        .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    return ((Number) JsonPath.read(corps, "$.id")).longValue();
  }

  Long creerRole(SessionUtilisateur admin, String code, String permission) throws Exception {
    String corps = mockMvc.perform(post("/api/v1/roles").with(jeton(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"" + code + "\",\"libelle\":\"" + code
                + "\",\"permissions\":[\"" + permission + "\"]}"))
        .andExpect(status().isCreated())
        .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    return ((Number) JsonPath.read(corps, "$.id")).longValue();
  }

  Utilisateur compte(String email, Long ecoleId, Role role) {
    Utilisateur utilisateur = new Utilisateur(email, "Prénom", "Nom", ecoleId);
    if (role != null) {
      utilisateur.affecter(role, TypePerimetre.ECOLE, null, LocalDate.of(2020, 1, 1), null);
    }
    return utilisateurs.save(utilisateur);
  }

  SessionUtilisateur session(Utilisateur utilisateur) {
    compteur++;
    return sessions.save(new SessionUtilisateur(utilisateur, "%064d".formatted(compteur),
        LocalDateTime.now(ZoneOffset.UTC), "192.0.2.10", "Navigateur de test"));
  }

  /** Jeton d'accès de la session : {@code sub}, {@code ecole} et {@code sid}, sans autorité. */
  static JwtRequestPostProcessor jeton(SessionUtilisateur session) {
    Utilisateur utilisateur = session.getUtilisateur();
    return jwt().jwt(j -> {
      j.subject(utilisateur.getId().toString())
          .claim(EmetteurJetonAcces.CLAIM_SESSION, session.getId());
      if (session.getEcoleId() != null) {
        j.claim(ContexteEcoleFilter.CLAIM_ECOLE, session.getEcoleId());
      }
    });
  }
}
