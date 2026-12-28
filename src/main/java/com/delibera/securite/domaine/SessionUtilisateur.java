package com.delibera.securite.domaine;

import com.delibera.commun.entite.EntiteBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Session ouverte par une connexion (SPEC M1, sections 5 et 6, décision 0004).
 *
 * <p>Le jeton d'accès JWT n'est pas stocké. La session dure tant qu'elle n'est pas révoquée, que
 * l'inactivité reste sous le maximum (30 min) et qu'elle a moins de la durée maximale (12 h).
 */
@Entity
@Table(name = "session_utilisateur")
public class SessionUtilisateur extends EntiteBase {

  private static final int TAILLE_APPAREIL = 255;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "utilisateur_id", nullable = false, updatable = false)
  private Utilisateur utilisateur;

  /** SHA-256 du jeton de renouvellement en cours. */
  @Column(name = "empreinte_jeton_renouvellement", nullable = false, length = 64)
  private String empreinteJetonRenouvellement;

  /** SHA-256 du jeton remplacé au dernier renouvellement, pour détecter son réemploi. */
  @Column(name = "empreinte_jeton_precedent", length = 64)
  private String empreinteJetonPrecedent;

  @Column(name = "renouvelee_le")
  private LocalDateTime renouveleeLe;

  @Column(name = "ouverte_le", nullable = false, updatable = false)
  private LocalDateTime ouverteLe;

  @Column(name = "derniere_activite", nullable = false)
  private LocalDateTime derniereActivite;

  @Column(name = "adresse_ip", updatable = false, length = 45)
  private String adresseIp;

  /** En-tête {@code User-Agent}, tronqué à 255 caractères. */
  @Column(updatable = false, length = TAILLE_APPAREIL)
  private String appareil;

  @Column(nullable = false)
  private boolean revoquee;

  /** Client qui a ouvert la session ; jamais modifié (décision 0008). */
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false, length = 10)
  private CanalSession canal;

  /**
   * École active de la session (décision 0044), portée par le jeton d'accès ; nulle pour
   * l'administrateur de la plateforme.
   */
  @Column(name = "ecole_id")
  private Long ecoleId;

  /** Réservé à JPA. */
  protected SessionUtilisateur() {}

  /** Session ouverte par le site web. */
  public SessionUtilisateur(Utilisateur utilisateur, String empreinteJetonRenouvellement,
      LocalDateTime maintenant, String adresseIp, String appareil) {
    this(utilisateur, empreinteJetonRenouvellement, maintenant, adresseIp, appareil,
        CanalSession.WEB);
  }

  public SessionUtilisateur(Utilisateur utilisateur, String empreinteJetonRenouvellement,
      LocalDateTime maintenant, String adresseIp, String appareil, CanalSession canal) {
    this.canal = Objects.requireNonNull(canal, "canal");
    this.utilisateur = Objects.requireNonNull(utilisateur, "utilisateur");
    this.empreinteJetonRenouvellement =
        Objects.requireNonNull(empreinteJetonRenouvellement, "empreinteJetonRenouvellement");
    this.ouverteLe = Objects.requireNonNull(maintenant, "maintenant");
    this.derniereActivite = maintenant;
    this.ecoleId = utilisateur.getDerniereEcoleId();
    this.adresseIp = adresseIp;
    this.appareil = appareil == null || appareil.length() <= TAILLE_APPAREIL
        ? appareil : appareil.substring(0, TAILLE_APPAREIL);
  }

  /** Indique si la session est encore ouverte : non révoquée, ni inactive, ni trop ancienne. */
  public boolean estActive(LocalDateTime maintenant, Duration inactiviteMax, Duration dureeMax) {
    return !revoquee
        && maintenant.isBefore(derniereActivite.plus(inactiviteMax))
        && maintenant.isBefore(ouverteLe.plus(dureeMax));
  }

  /** Fin de la session au plus tard : un jeton d'accès n'est jamais valable au-delà. */
  public LocalDateTime finAuPlusTard(Duration dureeMax) {
    return ouverteLe.plus(dureeMax);
  }

  /** Remplace le jeton de renouvellement ; l'ancien est gardé pour détecter son réemploi. */
  public void renouveler(String nouvelleEmpreinte, LocalDateTime maintenant) {
    this.empreinteJetonPrecedent = empreinteJetonRenouvellement;
    this.empreinteJetonRenouvellement = Objects.requireNonNull(nouvelleEmpreinte,
        "nouvelleEmpreinte");
    this.renouveleeLe = maintenant;
    this.derniereActivite = maintenant;
  }

  /**
   * Indique si l'empreinte présentée est celle du jeton précédent, et depuis quand : dans le
   * délai, deux onglets renouvellent en même temps ; au-delà, c'est un réemploi (vol probable).
   */
  public boolean estReemploiTardif(String empreinte, LocalDateTime maintenant, Duration delai) {
    return empreinte.equals(empreinteJetonPrecedent)
        && renouveleeLe != null
        && !maintenant.isBefore(renouveleeLe.plus(delai));
  }

  /** Note une requête de l'utilisateur, pour le calcul de l'inactivité. */
  public void enregistrerActivite(LocalDateTime maintenant) {
    if (maintenant.isAfter(derniereActivite)) {
      this.derniereActivite = maintenant;
    }
  }

  /** Ferme la session (déconnexion, désactivation, retrait de rôle, réemploi). */
  public void revoquer() {
    this.revoquee = true;
  }

  /** Fait travailler la session dans une autre école (décision 0044). */
  public void changerEcole(Long ecole) {
    this.ecoleId = Objects.requireNonNull(ecole, "ecole");
  }

  public Long getEcoleId() {
    return ecoleId;
  }

  public Utilisateur getUtilisateur() {
    return utilisateur;
  }

  public String getEmpreinteJetonRenouvellement() {
    return empreinteJetonRenouvellement;
  }

  public String getEmpreinteJetonPrecedent() {
    return empreinteJetonPrecedent;
  }

  public LocalDateTime getRenouveleeLe() {
    return renouveleeLe;
  }

  public LocalDateTime getOuverteLe() {
    return ouverteLe;
  }

  public LocalDateTime getDerniereActivite() {
    return derniereActivite;
  }

  public String getAdresseIp() {
    return adresseIp;
  }

  public String getAppareil() {
    return appareil;
  }

  public CanalSession getCanal() {
    return canal;
  }

  public boolean isRevoquee() {
    return revoquee;
  }
}
