package com.delibera.notification.service;

import com.delibera.notification.repository.NotificationRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Supprime chaque nuit les notifications de plus de 15 jours (décision 0039). */
@Component
class PurgeNotifications {

  /** Durée de conservation d'une notification. */
  static final int CONSERVATION_JOURS = 15;

  private static final Logger LOG = LoggerFactory.getLogger(PurgeNotifications.class);

  private final NotificationRepository notifications;
  private final Clock horloge;

  @Autowired
  PurgeNotifications(NotificationRepository notifications) {
    this(notifications, Clock.systemDefaultZone());
  }

  PurgeNotifications(NotificationRepository notifications, Clock horloge) {
    this.notifications = notifications;
    this.horloge = horloge;
  }

  /** Tous les jours à 3 h 30 (heure du serveur). */
  @Scheduled(cron = "${delibera.notification.purge:0 30 3 * * *}")
  @Transactional
  public void purger() {
    int supprimees = notifications.supprimerAvant(
        LocalDateTime.now(horloge).minusDays(CONSERVATION_JOURS));
    if (supprimees > 0) {
      LOG.info("{} notification(s) de plus de {} jours supprimée(s)", supprimees,
          CONSERVATION_JOURS);
    }
  }
}
