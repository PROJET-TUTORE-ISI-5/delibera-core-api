package com.delibera.ecole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.documents.domaine.ProcesVerbal;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import com.delibera.securite.service.EmetteurJetonAcces;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Console de la plateforme (CU15), sur PostgreSQL : la fiche et le tableau de bord comptent les
 * délibérations (M7) et le volume des PV (M8) de chaque école, sans rien montrer de leur contenu
 * (BNF13), alors que la plateforme n'a pas d'école.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class VolumesConsoleIntegrationTest {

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
  EntityManager em;

  Long sjm;
  SessionUtilisateur plateforme;

  @BeforeEach
  void preparer() {
    sjm = ecoles.save(new Ecole("SJM", "Saint-Jean Management", "SJM", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    Role role = roles.findByCodeAndEcoleIdIsNull("ADMIN_PLATEFORME").orElseThrow();
    Utilisateur admin = new Utilisateur("plateforme@delibera.test", "Prénom", "Nom", null);
    admin.affecter(role, TypePerimetre.ECOLE, null, LocalDate.of(2020, 1, 1), null);
    plateforme = sessions.save(new SessionUtilisateur(utilisateurs.save(admin),
        "%064d".formatted(1), LocalDateTime.now(ZoneOffset.UTC), "192.0.2.10",
        "Navigateur de test"));

    // Deux délibérations de SJM, dont une clôturée, et un PV de 1 234 octets
    ContexteEcole.definir(sjm);
    Cycle cycle = persister(new Cycle("ING", "Cycle ingénieur"));
    Niveau ing1 = persister(new Niveau("ING1", 1, "Ingénieur 1", false, cycle));
    Niveau ing2 = persister(new Niveau("ING2", 2, "Ingénieur 2", false, cycle));
    AnneeAcademique annee = new AnneeAcademique("2026-2027", LocalDate.of(2026, 10, 1),
        LocalDate.of(2027, 7, 31));
    annee.ouvrir();
    persister(annee);
    Deliberation enCours = persister(new Deliberation(annee, ing1));
    Deliberation cloturee = persister(new Deliberation(annee, ing2));
    em.flush();
    persister(new ProcesVerbal(enCours.getId(), "PV-1", 1, true,
        LocalDateTime.of(2027, 2, 1, 10, 0), plateforme.getUtilisateur().getId(), "sjm/1/1.pdf", 1234, "a".repeat(64),
        "b".repeat(64)));
    em.flush();
    // Statut posé en base : le cycle de vie complet n'est pas l'objet de ce test
    em.createNativeQuery("update deliberation set statut = 'CLOTUREE' where id = :id")
        .setParameter("id", cloturee.getId()).executeUpdate();
    em.clear();
    ContexteEcole.effacer();
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  @Test
  void laFicheEtLeTableauDeBordComptentLesDeliberationsEtLesPv() throws Exception {
    String fiche = mockMvc.perform(get("/api/v1/ecoles/" + sjm + "/fiche").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.utilisation.deliberationsParStatut.EN_PREPARATION").value(1))
        .andExpect(jsonPath("$.utilisation.deliberationsParStatut.CLOTUREE").value(1))
        .andExpect(jsonPath("$.utilisation.volumeDocumentsOctets").value(1234))
        .andExpect(jsonPath("$.utilisation.sourcesEnAttente.length()").value(0))
        .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    // Des nombres seulement : ni le niveau, ni le numéro du PV
    assertThat(fiche).doesNotContain("ING1").doesNotContain("PV-1");

    mockMvc.perform(get("/api/v1/plateforme/utilisation").param("mois", "1").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.ecoles[0].code").value("SJM"))
        .andExpect(jsonPath("$.ecoles[0].deliberationsEnCours").value(1));
  }

  private <T> T persister(T entite) {
    em.persist(entite);
    return entite;
  }

  JwtRequestPostProcessor jeton() {
    return jwt().jwt(j -> j.subject(plateforme.getUtilisateur().getId().toString())
        .claim(EmetteurJetonAcces.CLAIM_SESSION, plateforme.getId()));
  }
}
