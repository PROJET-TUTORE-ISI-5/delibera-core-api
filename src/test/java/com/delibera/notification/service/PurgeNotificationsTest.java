package com.delibera.notification.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.delibera.notification.repository.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PurgeNotificationsTest {

  @Test
  void lesNotificationsDePlusDeQuinzeJoursSontSupprimees() {
    NotificationRepository notifications = mock(NotificationRepository.class);
    PurgeNotifications purge = new PurgeNotifications(notifications,
        Clock.fixed(Instant.parse("2027-12-31T03:30:00Z"), ZoneOffset.UTC));

    purge.purger();

    verify(notifications).supprimerAvant(LocalDateTime.of(2027, 12, 16, 3, 30));
  }
}
