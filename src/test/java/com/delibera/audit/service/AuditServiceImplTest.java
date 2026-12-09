package com.delibera.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.audit.domaine.JournalAudit;
import com.delibera.commun.isolation.ContexteEcole;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

class AuditServiceImplTest {

  private static final Instant MAINTENANT = Instant.parse("2026-12-04T10:15:30Z");

  private JournalAuditRepository journal;
  private AuditServiceImpl service;

  @BeforeEach
  void preparer() {
    journal = mock(JournalAuditRepository.class);
    when(journal.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    service = new AuditServiceImpl(journal, JsonMapper.builder().build(),
        Clock.fixed(MAINTENANT, ZoneOffset.UTC));
  }

  @AfterEach
  void nettoyer() {
    SecurityContextHolder.clearContext();
    RequestContextHolder.resetRequestAttributes();
    ContexteEcole.effacer();
  }

  private JournalAudit entreeEnregistree() {
    ArgumentCaptor<JournalAudit> capture = ArgumentCaptor.forClass(JournalAudit.class);
    verify(journal).save(capture.capture());
    return capture.getValue();
  }

  private static void connecter(String sujet) {
    Jwt jeton = Jwt.withTokenValue("jeton")
        .header("alg", "HS256")
        .subject(sujet)
        .claim("ecole", 7L)
        .build();
    SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jeton));
  }

  @Test
  void lAuteurLEcoleEtLAdresseViennentDuContexte() {
    connecter("42");
    ContexteEcole.definir(7L);
    MockHttpServletRequest requete = new MockHttpServletRequest();
    requete.setRemoteAddr("196.200.10.4");
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));

    service.journaliser("REGLE_MODIFIEE", "ReglePassage", 5L,
        Map.of("seuil", 45), Map.of("seuil", 42));

    JournalAudit entree = entreeEnregistree();
    assertThat(entree.getAction()).isEqualTo("REGLE_MODIFIEE");
    assertThat(entree.getEntite()).isEqualTo("ReglePassage");
    assertThat(entree.getEntiteId()).isEqualTo(5L);
    assertThat(entree.getUtilisateurId()).isEqualTo(42L);
    assertThat(entree.getEcoleId()).isEqualTo(7L);
    assertThat(entree.getAdresseIp()).isEqualTo("196.200.10.4");
    assertThat(entree.getDateAction()).isEqualTo(LocalDateTime.of(2026, 12, 4, 10, 15, 30));
    assertThat(entree.getAncienneValeur()).isEqualTo("{\"seuil\":45}");
    assertThat(entree.getNouvelleValeur()).isEqualTo("{\"seuil\":42}");
    assertThat(entree.getDeliberationId()).isNull();
    assertThat(entree.getMotif()).isNull();
  }

  @Test
  void lAuteurDonneRemplaceCeluiDuJeton() {
    // Étant donné une route publique de la connexion : aucun jeton, ou un autre compte
    connecter("42");

    service.journaliserPour(7L, "CONNEXION_REUSSIE", "Utilisateur", 7L, "Canal : MOBILE");

    JournalAudit entree = entreeEnregistree();
    assertThat(entree.getUtilisateurId()).isEqualTo(7L);
    assertThat(entree.getResume()).isEqualTo("Canal : MOBILE");
  }

  @Test
  void sansContexteLEntreeNAPasDAuteurNiDEcole() {
    service.journaliserHorsTransaction("CONNEXION_ECHOUEE", "Utilisateur", null, null, null,
        null, null, null);

    JournalAudit entree = entreeEnregistree();
    assertThat(entree.getUtilisateurId()).isNull();
    assertThat(entree.getEcoleId()).isNull();
    assertThat(entree.getAdresseIp()).isNull();
    assertThat(entree.getAncienneValeur()).isNull();
    assertThat(entree.getNouvelleValeur()).isNull();
  }

  @Test
  void laSurchargeEnregistreDeliberationResumeEtMotif() {
    service.journaliser("DECISION_JURY", "DecisionJury", 9L, 3L,
        "SJI24-0157 · NGONO Paul : Sous condition → Admis", "Dossier complet",
        "SOUS_CONDITION", "ADMIS");

    JournalAudit entree = entreeEnregistree();
    assertThat(entree.getDeliberationId()).isEqualTo(3L);
    assertThat(entree.getResume()).isEqualTo("SJI24-0157 · NGONO Paul : Sous condition → Admis");
    assertThat(entree.getMotif()).isEqualTo("Dossier complet");
    assertThat(entree.getAncienneValeur()).isEqualTo("\"SOUS_CONDITION\"");
    assertThat(entree.getNouvelleValeur()).isEqualTo("\"ADMIS\"");
  }

  @Test
  void unSujetNonNumeriqueNeDonneAucunAuteur() {
    connecter("plateforme");

    service.journaliser("ECOLE_CREEE", "Ecole", 1L, null, Map.of("code", "SJI"));

    assertThat(entreeEnregistree().getUtilisateurId()).isNull();
  }

  @Test
  void unResumeTropLongEstTronqueA255Caracteres() {
    service.journaliser("NOTE_REMPLACEE", "Note", 1L, null, "x".repeat(300), null, null, null);

    String resume = entreeEnregistree().getResume();
    assertThat(resume).hasSize(255).endsWith("…");
  }
}
