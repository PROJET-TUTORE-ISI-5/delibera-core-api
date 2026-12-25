package com.delibera.notification.service;

import com.delibera.notification.domaine.Notification;
import com.delibera.notification.domaine.TypeNotification;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/** Notification de la cloche telle que l'API la renvoie. */
@Schema(description = "Notification de la cloche")
public record NotificationVue(
    @Schema(example = "42") Long id,
    @Schema(example = "JURY_DESIGNATION") TypeNotification type,
    @Schema(example = "Désignation dans un jury") String titre,
    @Schema(example = "Vous êtes président du jury de ING1 (2027-2028).") String message,
    @Schema(description = "Délibération concernée, pour ouvrir son suivi ; nulle sinon",
        example = "12") Long deliberationId,
    @Schema(example = "false") boolean lue,
    @Schema(example = "2027-12-15T10:00:00") LocalDateTime creeLe) {

  /** Vue d'une notification. */
  public static NotificationVue de(Notification n) {
    return new NotificationVue(n.getId(), n.getType(), n.getTitre(), n.getMessage(),
        n.getDeliberationId(), n.estLue(), n.getCreeLe());
  }
}
