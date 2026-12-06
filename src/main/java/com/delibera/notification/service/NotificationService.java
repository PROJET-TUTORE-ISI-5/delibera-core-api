package com.delibera.notification.service;

/**
 * Envoi des courriels (cahier de conception §6.1.8, décision 0005).
 *
 * <p>Appel interne seulement : aucune route ne l'expose, d'où l'absence de {@code @PreAuthorize}.
 */
public interface NotificationService {

  /**
   * Met le courriel dans la file d'envoi, dans la transaction de l'appelant, et rend la main
   * aussitôt : l'envoi SMTP a lieu plus tard, avec de nouvelles tentatives en cas d'échec. Si la
   * transaction de l'appelant est annulée, le courriel ne part pas.
   */
  void envoyer(DemandeCourriel demande);
}
