package com.delibera.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.commun.chiffrement.ChiffrementAes;
import com.delibera.commun.chiffrement.ChiffrementProprietes;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.notification.domaine.Courriel;
import com.delibera.notification.domaine.StatutCourriel;
import com.delibera.notification.domaine.TypeCourriel;
import com.delibera.notification.repository.CourrielRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class NotificationServiceImplTest {

  private final ChiffrementAes chiffrement = new ChiffrementAes(new ChiffrementProprietes(
      Base64.getEncoder().encodeToString("cle-aes-256-reservee-aux-tests!!".getBytes())));
  private final JsonMapper json = JsonMapper.builder().build();
  private CourrielRepository courriels;
  private NotificationServiceImpl service;

  @BeforeEach
  void preparer() {
    courriels = mock(CourrielRepository.class);
    when(courriels.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    service = new NotificationServiceImpl(courriels, chiffrement, json,
        Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneOffset.UTC));
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  private Courriel courrielEnregistre() {
    ArgumentCaptor<Courriel> capture = ArgumentCaptor.forClass(Courriel.class);
    verify(courriels).save(capture.capture());
    return capture.getValue();
  }

  @Test
  void laDemandeEstMiseEnFileAvecDesVariablesChiffrees() {
    ContexteEcole.definir(7L);

    service.envoyer(new DemandeCourriel("paul@sji.cm", TypeCourriel.ACTIVATION,
        Map.of("prenom", "Paul", "lien", "https://delibera.cm/activation?jeton=abc123")));

    Courriel courriel = courrielEnregistre();
    assertThat(courriel.getType()).isEqualTo(TypeCourriel.ACTIVATION);
    assertThat(courriel.getDestinataire()).isEqualTo("paul@sji.cm");
    assertThat(courriel.getStatut()).isEqualTo(StatutCourriel.EN_ATTENTE);
    assertThat(courriel.getEcoleId()).isEqualTo(7L);
    assertThat(courriel.getProchaineTentative()).isEqualTo(LocalDateTime.of(2026, 12, 4, 10, 0));
    assertThat(courriel.getVariablesChiffrees()).doesNotContain("abc123").doesNotContain("Paul");
    assertThat(json.readValue(chiffrement.dechiffrer(courriel.getVariablesChiffrees()), Map.class))
        .containsEntry("prenom", "Paul")
        .containsEntry("lien", "https://delibera.cm/activation?jeton=abc123");
  }

  @Test
  void sansEcoleLeCourrielEstCeluiDeLaPlateforme() {
    service.envoyer(new DemandeCourriel("admin@delibera.cm", TypeCourriel.ACTIVATION, null));

    assertThat(courrielEnregistre().getEcoleId()).isNull();
  }
}
