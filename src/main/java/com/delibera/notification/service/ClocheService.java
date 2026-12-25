package com.delibera.notification.service;

import com.delibera.notification.domaine.TypeNotification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Notifications de la cloche (décision 0039). */
public interface ClocheService {

  /**
   * Crée une notification dans la transaction de l'appelant. Sans effet si le destinataire est
   * nul ou s'il est l'utilisateur connecté : on ne se notifie pas de sa propre action.
   */
  void notifier(Long destinataireId, TypeNotification type, String titre, String message,
      Long deliberationId);

  /** Notifications de l'utilisateur connecté, les plus récentes d'abord. */
  Page<NotificationVue> lister(Pageable page);

  /** Nombre de notifications non lues de l'utilisateur connecté. */
  long nombreNonLues();

  /** Marque comme lue une notification de l'utilisateur connecté. */
  NotificationVue marquerLue(Long notificationId);

  /** Marque comme lues toutes les notifications de l'utilisateur connecté ; rend leur nombre. */
  int marquerToutesLues();
}
