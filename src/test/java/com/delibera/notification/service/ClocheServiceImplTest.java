package com.delibera.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.notification.domaine.Notification;
import com.delibera.notification.domaine.TypeNotification;
import com.delibera.notification.repository.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class ClocheServiceImplTest {

  private NotificationRepository notifications;
  private ClocheServiceImpl service;

  @BeforeEach
  void preparer() {
    notifications = mock(NotificationRepository.class);
    service = new ClocheServiceImpl(notifications,
        Clock.fixed(Instant.parse("2027-12-15T10:00:00Z"), ZoneOffset.UTC));
    SecurityContextHolder.getContext().setAuthentication(
        new TestingAuthenticationToken("7", null));
    ContexteEcole.definir(3L);
  }

  @AfterEach
  void nettoyer() {
    SecurityContextHolder.clearContext();
    ContexteEcole.effacer();
  }

  @Test
  void unCompteDeLaPlateformeNAPasDeCloche() {
    ContexteEcole.effacer();

    assertThatThrownBy(() -> service.nombreNonLues()).isInstanceOf(AccesRefuseException.class);
    assertThatThrownBy(() -> service.marquerToutesLues())
        .isInstanceOf(AccesRefuseException.class);
  }

  @Test
  void uneNotificationEstCreeePourUnAutreCompte() {
    service.notifier(9L, TypeNotification.SEANCE_OUVERTE, "Séance ouverte",
        "La séance du jury de ING1 2027-2028 est ouverte.", 12L);

    ArgumentCaptor<Notification> capture = ArgumentCaptor.forClass(Notification.class);
    verify(notifications).save(capture.capture());
    Notification n = capture.getValue();
    assertThat(n.getDestinataireId()).isEqualTo(9L);
    assertThat(n.getType()).isEqualTo(TypeNotification.SEANCE_OUVERTE);
    assertThat(n.getDeliberationId()).isEqualTo(12L);
    assertThat(n.estLue()).isFalse();
  }

  @Test
  void onNeSeNotifiePasDeSaPropreActionNiSansDestinataire() {
    service.notifier(7L, TypeNotification.SEANCE_OUVERTE, "Séance ouverte", "…", 12L);
    service.notifier(null, TypeNotification.RECLAMATION_ENREGISTREE, "Nouvelle", "…", 12L);

    verify(notifications, never()).save(any());
  }

  @Test
  void leTitreEtLeMessageTropLongsSontTronques() {
    Notification n = new Notification(9L, TypeNotification.RECLAMATION_ENREGISTREE,
        "t".repeat(300), "m".repeat(800), null);

    assertThat(n.getTitre()).hasSize(Notification.TITRE_MAX).endsWith("…");
    assertThat(n.getMessage()).hasSize(Notification.MESSAGE_MAX).endsWith("…");
  }

  @Test
  void laListeEstCelleDuCompteConnecteEtLaTailleEstBornee() {
    when(notifications.findByDestinataireIdOrderByCreeLeDescIdDesc(any(), any()))
        .thenReturn(new PageImpl<>(List.of()));

    service.lister(PageRequest.of(0, 500));

    ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
    verify(notifications).findByDestinataireIdOrderByCreeLeDescIdDesc(eq(7L), page.capture());
    assertThat(page.getValue().getPageSize()).isEqualTo(ClocheServiceImpl.TAILLE_MAX);
  }

  @Test
  void marquerLueDateLaLectureUneSeuleFois() {
    Notification n = new Notification(7L, TypeNotification.PV_A_SIGNER, "PV à signer", "…", 3L);
    when(notifications.findByIdAndDestinataireId(42L, 7L)).thenReturn(Optional.of(n));

    assertThat(service.marquerLue(42L).lue()).isTrue();
    n.marquerLue(LocalDateTime.of(2028, 1, 1, 0, 0));

    assertThat(n.getLueLe()).isEqualTo(LocalDateTime.of(2027, 12, 15, 10, 0));
  }

  @Test
  void laNotificationDUnAutreCompteEstIntrouvable() {
    when(notifications.findByIdAndDestinataireId(42L, 7L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.marquerLue(42L))
        .isInstanceOf(RessourceIntrouvableException.class);
  }
}
