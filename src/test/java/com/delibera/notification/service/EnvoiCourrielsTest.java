package com.delibera.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.chiffrement.ChiffrementAes;
import com.delibera.commun.chiffrement.ChiffrementProprietes;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.notification.config.NotificationProprietes;
import com.delibera.notification.domaine.Courriel;
import com.delibera.notification.domaine.StatutCourriel;
import com.delibera.notification.domaine.TypeCourriel;
import com.delibera.notification.repository.CourrielRepository;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import tools.jackson.databind.json.JsonMapper;

class EnvoiCourrielsTest {

  private static final LocalDateTime MAINTENANT = LocalDateTime.of(2026, 12, 4, 10, 0);

  private final ChiffrementAes chiffrement = new ChiffrementAes(new ChiffrementProprietes(
      Base64.getEncoder().encodeToString("cle-aes-256-reservee-aux-tests!!".getBytes())));
  private final JsonMapper json = JsonMapper.builder().build();
  private JavaMailSender serveurSmtp;
  private AuditService audit;
  private EcoleService ecoles;
  private EnvoiCourriels envoi;

  @BeforeEach
  void preparer() {
    serveurSmtp = mock(JavaMailSender.class);
    when(serveurSmtp.createMimeMessage())
        .thenAnswer(invocation -> new MimeMessage(Session.getInstance(new Properties())));
    audit = mock(AuditService.class);
    ecoles = mock(EcoleService.class);
    NotificationProprietes proprietes = new NotificationProprietes("no-reply@delibera.test",
        Duration.ofSeconds(30),
        List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15)), 20, false);
    envoi = new EnvoiCourriels(mock(CourrielRepository.class), chiffrement, json,
        new RenduCourriel(), serveurSmtp, audit, ecoles, proprietes, null,
        Clock.fixed(MAINTENANT.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
  }

  private Courriel courriel(Long ecoleId) {
    String variables = chiffrement.chiffrer(json.writeValueAsString(Map.of(
        "nomComplet", "Paul Mbida", "email", "paul@sji.cm", "nomEcole", "Saint Jean Ingénieur",
        "sigleEcole", "SJI", "lien", "https://delibera.cm/app/reinitialisation?jeton=abc123",
        "demandeLe", "4 décembre 2026 à 10 h 12", "heureLimite", "10 h 42")));
    return new Courriel(TypeCourriel.REINITIALISATION, "paul@sji.cm", variables, ecoleId,
        MAINTENANT);
  }

  @Test
  void unEnvoiReussiPartEtEffaceLesVariables() throws Exception {
    Courriel courriel = courriel(7L);

    envoi.traiter(courriel);

    ArgumentCaptor<MimeMessage> capture = ArgumentCaptor.forClass(MimeMessage.class);
    verify(serveurSmtp).send(capture.capture());
    MimeMessage message = capture.getValue();
    assertThat(message.getSubject()).isEqualTo("Réinitialisation de votre mot de passe Délibéra");
    assertThat(message.getRecipients(Message.RecipientType.TO)[0].toString())
        .isEqualTo("paul@sji.cm");
    assertThat(((jakarta.mail.internet.InternetAddress) message.getFrom()[0]).getAddress())
        .isEqualTo("no-reply@delibera.test");
    assertThat(((jakarta.mail.internet.InternetAddress) message.getFrom()[0]).getPersonal())
        .isEqualTo("Délibéra pour Saint Jean Ingénieur");
    assertThat(courriel.getStatut()).isEqualTo(StatutCourriel.ENVOYE);
    assertThat(courriel.getEnvoyeLe()).isEqualTo(MAINTENANT);
    assertThat(courriel.getVariablesChiffrees()).isNull();
    verifyNoInteractions(audit);
  }

  @Test
  void leLogoDeLEcoleEstJointEnImageEtRemplaceLeSigle() throws Exception {
    // Logo large (PNG 216 × 54) : affiché à 108 × 27 px, proportions gardées
    byte[] png;
    try (java.io.ByteArrayOutputStream sortie = new java.io.ByteArrayOutputStream()) {
      javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(216, 54,
          java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", sortie);
      png = sortie.toByteArray();
    }
    when(ecoles.logoPng(7L, 216, 72)).thenReturn(java.util.Optional.of(png));

    envoi.traiter(courriel(7L));

    ArgumentCaptor<MimeMessage> capture = ArgumentCaptor.forClass(MimeMessage.class);
    verify(serveurSmtp).send(capture.capture());
    MimeMessage message = capture.getValue();
    message.saveChanges();
    java.io.ByteArrayOutputStream brut = new java.io.ByteArrayOutputStream();
    message.writeTo(brut);
    String contenu = brut.toString(java.nio.charset.StandardCharsets.UTF_8);
    assertThat(contenu).contains("Content-ID: <logo-ecole>").contains("cid:logo-ecole")
        .contains("width=3D\"108\"").contains("height=3D\"27\"");
  }

  @Test
  void unLogoIllisibleNEmpechePasLEnvoi() {
    when(ecoles.logoPng(7L, 216, 72)).thenThrow(new IllegalStateException("illisible"));
    Courriel courriel = courriel(7L);

    envoi.traiter(courriel);

    assertThat(courriel.getStatut()).isEqualTo(StatutCourriel.ENVOYE);
  }

  @Test
  void unLogoDontLaTailleNeSeLitPasNEmpechePasLEnvoi() {
    when(ecoles.logoPng(7L, 216, 72))
        .thenReturn(java.util.Optional.of(new byte[] {(byte) 0x89, 'P', 'N', 'G'}));
    Courriel courriel = courriel(7L);

    envoi.traiter(courriel);

    assertThat(courriel.getStatut()).isEqualTo(StatutCourriel.ENVOYE);
  }

  @Test
  void unEchecProgrammeUneNouvelleTentativeSansJournaliser() {
    doThrow(new MailSendException("SMTP indisponible")).when(serveurSmtp)
        .send(any(MimeMessage.class));
    Courriel courriel = courriel(7L);

    envoi.traiter(courriel);

    assertThat(courriel.getStatut()).isEqualTo(StatutCourriel.EN_ATTENTE);
    assertThat(courriel.getProchaineTentative()).isEqualTo(MAINTENANT.plusMinutes(1));
    assertThat(courriel.getDerniereErreur()).isEqualTo("MailSendException");
    assertThat(courriel.getVariablesChiffrees()).isNotNull();
    verifyNoInteractions(audit);
  }

  @Test
  void leDernierEchecAbandonneLeCourrielEtLeJournaliseSansAdresse() {
    doThrow(new MailSendException("SMTP indisponible")).when(serveurSmtp)
        .send(any(MimeMessage.class));
    AtomicReference<Long> ecoleAuMomentDuJournal = new AtomicReference<>();
    doAnswer(invocation -> {
      ecoleAuMomentDuJournal.set(ContexteEcole.ecoleCourante().orElse(null));
      return null;
    }).when(audit).journaliser(any(), any(), any(), any(), any());
    Courriel courriel = courriel(7L);

    for (int i = 0; i < 4; i++) {
      envoi.traiter(courriel);
    }

    assertThat(courriel.getStatut()).isEqualTo(StatutCourriel.ABANDONNE);
    assertThat(courriel.getVariablesChiffrees()).isNull();
    ArgumentCaptor<Object> apres = ArgumentCaptor.forClass(Object.class);
    verify(audit).journaliser(eq("COURRIEL_ECHEC"), eq("Courriel"), isNull(), isNull(),
        apres.capture());
    assertThat(apres.getValue().toString()).doesNotContain("paul@sji.cm")
        .doesNotContain("abc123").contains("REINITIALISATION");
    assertThat(ecoleAuMomentDuJournal.get()).isEqualTo(7L);
    assertThat(ContexteEcole.ecoleCourante()).isEmpty();
  }

  @Test
  void desVariablesIndechiffrablesComptentCommeUnEchec() {
    Courriel courriel = new Courriel(TypeCourriel.ACTIVATION, "paul@sji.cm", "illisible", null,
        MAINTENANT);

    envoi.traiter(courriel);

    assertThat(courriel.getNbTentatives()).isEqualTo(1);
    assertThat(courriel.getDerniereErreur()).isEqualTo("IllegalStateException");
    verify(serveurSmtp, never()).send(any(MimeMessage.class));
  }
}
