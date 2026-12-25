package com.delibera.notification.domaine;

import com.delibera.commun.entite.EntiteEcole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Notification de la cloche, adressée à un compte de l'école (décision 0039). Le titre et le
 * message sont rédigés à la création ; la notification est supprimée 15 jours plus tard.
 */
@Entity
@Table(name = "notification")
public class Notification extends EntiteEcole {

  /** Longueur maximale du titre. */
  public static final int TITRE_MAX = 200;
  /** Longueur maximale du message. */
  public static final int MESSAGE_MAX = 500;

  @Column(name = "destinataire_id", nullable = false, updatable = false)
  private Long destinataireId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40, updatable = false)
  private TypeNotification type;

  @Column(nullable = false, length = TITRE_MAX, updatable = false)
  private String titre;

  @Column(nullable = false, length = MESSAGE_MAX, updatable = false)
  private String message;

  @Column(name = "deliberation_id", updatable = false)
  private Long deliberationId;

  @Column(name = "lue_le")
  private LocalDateTime lueLe;

  protected Notification() {
    // JPA
  }

  /** Nouvelle notification non lue ; titre et message sont tronqués à leur longueur maximale. */
  public Notification(Long destinataireId, TypeNotification type, String titre, String message,
      Long deliberationId) {
    this.destinataireId = destinataireId;
    this.type = type;
    this.titre = tronquer(titre, TITRE_MAX);
    this.message = tronquer(message, MESSAGE_MAX);
    this.deliberationId = deliberationId;
  }

  /** Marque la notification comme lue ; sans effet si elle l'est déjà. */
  public void marquerLue(LocalDateTime date) {
    if (lueLe == null) {
      lueLe = date;
    }
  }

  public boolean estLue() {
    return lueLe != null;
  }

  private static String tronquer(String texte, int max) {
    return texte.length() <= max ? texte : texte.substring(0, max - 1) + "…";
  }

  public Long getDestinataireId() {
    return destinataireId;
  }

  public TypeNotification getType() {
    return type;
  }

  public String getTitre() {
    return titre;
  }

  public String getMessage() {
    return message;
  }

  public Long getDeliberationId() {
    return deliberationId;
  }

  public LocalDateTime getLueLe() {
    return lueLe;
  }
}
