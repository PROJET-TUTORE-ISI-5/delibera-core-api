package com.delibera.notification.service;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.notification.domaine.Notification;
import com.delibera.notification.domaine.TypeNotification;
import com.delibera.notification.repository.NotificationRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ClocheService}. */
@Service
@Transactional(readOnly = true)
class ClocheServiceImpl implements ClocheService {

  /** Taille de page maximale de la cloche. */
  static final int TAILLE_MAX = 50;

  private final NotificationRepository notifications;
  private final Clock horloge;

  @Autowired
  ClocheServiceImpl(NotificationRepository notifications) {
    this(notifications, Clock.systemDefaultZone());
  }

  ClocheServiceImpl(NotificationRepository notifications, Clock horloge) {
    this.notifications = notifications;
    this.horloge = horloge;
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRED)
  public void notifier(Long destinataireId, TypeNotification type, String titre, String message,
      Long deliberationId) {
    if (destinataireId == null || Objects.equals(destinataireId, connecteOuNul())) {
      return;
    }
    notifications.save(new Notification(destinataireId, type, titre, message, deliberationId));
  }

  @Override
  public Page<NotificationVue> lister(Pageable page) {
    ecole();
    Pageable borne = PageRequest.of(page.getPageNumber(),
        Math.min(Math.max(page.getPageSize(), 1), TAILLE_MAX));
    return notifications.findByDestinataireIdOrderByCreeLeDescIdDesc(connecte(), borne)
        .map(NotificationVue::de);
  }

  @Override
  public long nombreNonLues() {
    ecole();
    return notifications.countByDestinataireIdAndLueLeIsNull(connecte());
  }

  @Override
  @Transactional
  public NotificationVue marquerLue(Long notificationId) {
    ecole();
    Notification n = notifications.findByIdAndDestinataireId(notificationId, connecte())
        .orElseThrow(() -> new RessourceIntrouvableException("Notification", notificationId));
    n.marquerLue(LocalDateTime.now(horloge));
    return NotificationVue.de(n);
  }

  @Override
  @Transactional
  public int marquerToutesLues() {
    return notifications.marquerToutesLues(connecte(), ecole(), LocalDateTime.now(horloge));
  }

  /** École du compte connecté ; un compte de la plateforme n'a pas de cloche (403). */
  private static Long ecole() {
    return ContexteEcole.ecoleCourante().orElseThrow(() -> new AccesRefuseException(
        "Les notifications sont réservées aux comptes d'une école."));
  }

  private static Long connecte() {
    Long id = connecteOuNul();
    if (id == null) {
      throw new AccesRefuseException("Aucun utilisateur connecté.");
    }
    return id;
  }

  private static Long connecteOuNul() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null) {
      return null;
    }
    try {
      return Long.valueOf(auth.getName());
    } catch (NumberFormatException sansCompte) {
      return null;
    }
  }
}
