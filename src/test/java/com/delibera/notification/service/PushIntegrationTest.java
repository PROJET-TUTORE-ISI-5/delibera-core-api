package com.delibera.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.notification.domaine.CanalPush;
import com.delibera.notification.domaine.Notification;
import com.delibera.notification.domaine.TypeNotification;
import com.delibera.notification.repository.AppareilPushRepository;
import com.delibera.notification.repository.NotificationRepository;
import com.delibera.notification.service.EnvoyeurPush.MessagePush;
import com.delibera.securite.config.ContexteEcoleFilter;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import com.delibera.securite.service.EmetteurJetonAcces;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Notifications push de bout en bout (décision 0051), le service Expo étant simulé. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class PushIntegrationTest {

  private static final String JETON = "ExponentPushToken[abcdefghij0123456789]";

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private EcoleRepository ecoles;
  @Autowired
  private UtilisateurRepository utilisateurs;
  @Autowired
  private SessionUtilisateurRepository sessions;
  @Autowired
  private AppareilPushRepository appareils;
  @Autowired
  private NotificationRepository notifications;
  @Autowired
  private EnvoiPush envoi;
  @Autowired
  private EntityManager em;
  @MockitoBean
  private EnvoyeurExpo expo;

  private Long ecole;
  private SessionUtilisateur alice;
  private SessionUtilisateur bruno;

  @BeforeEach
  void preparer() {
    when(expo.canal()).thenReturn(CanalPush.EXPO);
    ecole = ecoles.save(new Ecole("PSH", "École push fictive", "PSH", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    alice = session(new Utilisateur("alice@psh.test", "Alice", "Exemple", ecole));
    bruno = session(new Utilisateur("bruno@psh.test", "Bruno", "Exemple", ecole));
  }

  @Test
  void chaqueNotificationEstPousseeUneFoisVersLesAppareilsInscrits() throws Exception {
    // Étant donné l'appareil d'Alice inscrit, et des abonnements invalides refusés
    inscrire(alice, "{\"canal\":\"EXPO\",\"jeton\":\"" + JETON + "\",\"libelle\":\"Pixel\"}")
        .andExpect(status().isNoContent());
    inscrire(alice, "{\"canal\":\"EXPO\",\"jeton\":\"n-importe-quoi\"}")
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("JETON_PUSH_INVALIDE"));
    inscrire(alice, "{\"canal\":\"WEB\",\"jeton\":\"https://push.exemple.test/abc\"}")
        .andExpect(status().isUnprocessableContent());
    // Le même téléphone passe à Bruno, puis revient à Alice
    inscrire(bruno, "{\"canal\":\"EXPO\",\"jeton\":\"" + JETON + "\"}")
        .andExpect(status().isNoContent());
    assertThat(appareils.findByJeton(JETON).orElseThrow().getUtilisateurId())
        .isEqualTo(idDe(bruno));
    inscrire(alice, "{\"canal\":\"EXPO\",\"jeton\":\"" + JETON + "\"}")
        .andExpect(status().isNoContent());

    // Quand Alice et Bruno reçoivent chacun une notification
    notifier(idDe(alice), "Séance ouverte", "La séance du jury de ING1 2026-2027 est ouverte.");
    notifier(idDe(bruno), "Désignation", "Vous êtes membre du jury de ING1 2026-2027.");
    when(expo.envoyer(anyList())).thenReturn(Set.of());

    // Alors seule celle d'Alice part, avec le titre et le texte de la cloche, une seule fois
    assertThat(envoi.pousserDues()).isEqualTo(2);
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<MessagePush>> messages = ArgumentCaptor.forClass(List.class);
    verify(expo).envoyer(messages.capture());
    assertThat(messages.getValue()).singleElement().satisfies(m -> {
      assertThat(m.jeton()).isEqualTo(JETON);
      assertThat(m.titre()).isEqualTo("Séance ouverte");
      assertThat(m.corps()).isEqualTo("La séance du jury de ING1 2026-2027 est ouverte.");
      assertThat(m.donnees()).containsEntry("type", "SEANCE_OUVERTE");
    });
    assertThat(envoi.pousserDues()).isZero();
  }

  @Test
  void unJetonRefuseParExpoEstRetireEtLeRetraitNeVautQueSurSonAppareil() throws Exception {
    inscrire(alice, "{\"canal\":\"EXPO\",\"jeton\":\"" + JETON + "\"}")
        .andExpect(status().isNoContent());

    // Bruno ne peut pas retirer l'appareil d'Alice
    retirer(bruno, JETON).andExpect(status().isNoContent());
    assertThat(appareils.findByJeton(JETON)).isPresent();

    // Expo signale l'appareil désinscrit : le jeton est retiré
    notifier(idDe(alice), "Résultats publiés", "Les résultats de ING1 2026-2027 sont publiés.");
    when(expo.envoyer(anyList())).thenReturn(Set.of(JETON));
    envoi.pousserDues();
    assertThat(appareils.findByJeton(JETON)).isEmpty();

    // Alice réinscrit puis retire son appareil
    inscrire(alice, "{\"canal\":\"EXPO\",\"jeton\":\"" + JETON + "\"}");
    retirer(alice, JETON).andExpect(status().isNoContent());
    assertThat(appareils.findByJeton(JETON)).isEmpty();
  }

  @Test
  void sansConfigurationVapidLePushWebNEstPasOffert() throws Exception {
    mockMvc.perform(get("/api/v1/notifications/appareils/web").with(jeton(alice)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clePublique").doesNotExist());
    // Un abonnement vers un service push inconnu est refusé (pas d'adresse quelconque, SSRF)
    inscrire(alice, "{\"canal\":\"WEB\",\"jeton\":\"https://127.0.0.1/abc\","
        + "\"cleP256dh\":\"BNc\",\"cleAuth\":\"tB\"}")
        .andExpect(status().isUnprocessableContent());
  }

  @Test
  void sansAppareilInscritRienNePartMaisLaNotificationEstTraitee() {
    notifier(idDe(alice), "Séance ouverte", "La séance est ouverte.");
    assertThat(envoi.pousserDues()).isEqualTo(1);
    verify(expo, never()).envoyer(anyList());
  }

  private void notifier(Long destinataire, String titre, String message) {
    ContexteEcole.executerPour(ecole, () -> notifications.save(new Notification(destinataire,
        titre.startsWith("Séance") ? TypeNotification.SEANCE_OUVERTE
            : TypeNotification.values()[0], titre, message, null)));
    em.flush();
  }

  private ResultActions inscrire(SessionUtilisateur session, String corps) throws Exception {
    return mockMvc.perform(put("/api/v1/notifications/appareils").with(jeton(session))
        .contentType(MediaType.APPLICATION_JSON).content(corps));
  }

  private ResultActions retirer(SessionUtilisateur session, String jeton) throws Exception {
    return mockMvc.perform(post("/api/v1/notifications/appareils/retrait")
        .with(jeton(session)).contentType(MediaType.APPLICATION_JSON)
        .content("{\"jeton\":\"" + jeton + "\"}"));
  }

  private SessionUtilisateur session(Utilisateur utilisateur) {
    Utilisateur enregistre = utilisateurs.save(utilisateur);
    return sessions.save(new SessionUtilisateur(enregistre,
        "%064d".formatted(enregistre.getId()), LocalDateTime.now(ZoneOffset.UTC), null, null));
  }

  private static Long idDe(SessionUtilisateur session) {
    return session.getUtilisateur().getId();
  }

  private static RequestPostProcessor jeton(SessionUtilisateur session) {
    Utilisateur utilisateur = session.getUtilisateur();
    return jwt().jwt(j -> j
        .subject(utilisateur.getId().toString())
        .claim(ContexteEcoleFilter.CLAIM_ECOLE, utilisateur.getEcoleId())
        .claim(EmetteurJetonAcces.CLAIM_SESSION, session.getId()));
  }
}
