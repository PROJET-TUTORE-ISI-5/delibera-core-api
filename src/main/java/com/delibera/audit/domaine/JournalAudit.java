package com.delibera.audit.domaine;

import com.delibera.commun.entite.EntiteBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;
import org.hibernate.annotations.Immutable;

/**
 * Entrée du journal d'audit (module M9, cahier de conception §6.1.7).
 *
 * <p>Non effaçable (BNF03) : l'entité est immuable pour Hibernate, le dépôt n'offre ni
 * modification ni suppression, et un déclencheur PostgreSQL refuse {@code UPDATE}, {@code DELETE}
 * et {@code TRUNCATE}.
 *
 * <p>Elle hérite de {@link EntiteBase}, et non de {@code EntiteEcole} : l'école est facultative
 * (actions de la plateforme, connexions échouées). Le filtre d'isolation ne s'y applique donc pas :
 * toute lecture filtre explicitement {@code ecoleId}.
 */
@Entity
@Immutable
@Table(name = "journal_audit")
public class JournalAudit extends EntiteBase {

  @Column(nullable = false, updatable = false, length = 80)
  private String action;

  @Column(updatable = false, length = 80)
  private String entite;

  @Column(name = "entite_id", updatable = false)
  private Long entiteId;

  /** Objet lisible, calculé à l'écriture (255 caractères au plus). */
  @Column(updatable = false, length = 255)
  private String resume;

  @Column(updatable = false, columnDefinition = "text")
  private String motif;

  @Column(name = "deliberation_id", updatable = false)
  private Long deliberationId;

  /** État avant, en JSON. */
  @Column(name = "ancienne_valeur", updatable = false, columnDefinition = "text")
  private String ancienneValeur;

  /** État après, en JSON. */
  @Column(name = "nouvelle_valeur", updatable = false, columnDefinition = "text")
  private String nouvelleValeur;

  /** Date de l'action, en UTC. */
  @Column(name = "date_action", nullable = false, updatable = false)
  private LocalDateTime dateAction;

  @Column(name = "adresse_ip", updatable = false, length = 45)
  private String adresseIp;

  @Column(name = "ecole_id", updatable = false)
  private Long ecoleId;

  @Column(name = "utilisateur_id", updatable = false)
  private Long utilisateurId;

  /** Réservé à JPA. */
  protected JournalAudit() {}

  private JournalAudit(Builder b) {
    this.action = Objects.requireNonNull(b.action, "action");
    this.dateAction = Objects.requireNonNull(b.dateAction, "dateAction");
    this.entite = b.entite;
    this.entiteId = b.entiteId;
    this.resume = b.resume;
    this.motif = b.motif;
    this.deliberationId = b.deliberationId;
    this.ancienneValeur = b.ancienneValeur;
    this.nouvelleValeur = b.nouvelleValeur;
    this.adresseIp = b.adresseIp;
    this.ecoleId = b.ecoleId;
    this.utilisateurId = b.utilisateurId;
  }

  /** Commence une entrée pour l'action donnée, datée de l'instant donné (UTC). */
  public static Builder action(String action, LocalDateTime dateAction) {
    return new Builder(action, dateAction);
  }

  public String getAction() {
    return action;
  }

  public String getEntite() {
    return entite;
  }

  public Long getEntiteId() {
    return entiteId;
  }

  public String getResume() {
    return resume;
  }

  public String getMotif() {
    return motif;
  }

  public Long getDeliberationId() {
    return deliberationId;
  }

  public String getAncienneValeur() {
    return ancienneValeur;
  }

  public String getNouvelleValeur() {
    return nouvelleValeur;
  }

  public LocalDateTime getDateAction() {
    return dateAction;
  }

  public String getAdresseIp() {
    return adresseIp;
  }

  public Long getEcoleId() {
    return ecoleId;
  }

  public Long getUtilisateurId() {
    return utilisateurId;
  }

  /** Construit une entrée ; une entrée ne change plus une fois construite. */
  public static final class Builder {

    private static final int RESUME_MAX = 255;

    private final String action;
    private final LocalDateTime dateAction;
    private String entite;
    private Long entiteId;
    private String resume;
    private String motif;
    private Long deliberationId;
    private String ancienneValeur;
    private String nouvelleValeur;
    private String adresseIp;
    private Long ecoleId;
    private Long utilisateurId;

    private Builder(String action, LocalDateTime dateAction) {
      this.action = action;
      this.dateAction = dateAction;
    }

    public Builder objet(String entite, Long entiteId) {
      this.entite = entite;
      this.entiteId = entiteId;
      return this;
    }

    /** Objet lisible ; tronqué à 255 caractères. */
    public Builder resume(String resume) {
      this.resume = resume == null || resume.length() <= RESUME_MAX
          ? resume
          : resume.substring(0, RESUME_MAX - 1) + "…";
      return this;
    }

    public Builder motif(String motif) {
      this.motif = motif;
      return this;
    }

    public Builder deliberation(Long deliberationId) {
      this.deliberationId = deliberationId;
      return this;
    }

    public Builder valeurs(String ancienneValeur, String nouvelleValeur) {
      this.ancienneValeur = ancienneValeur;
      this.nouvelleValeur = nouvelleValeur;
      return this;
    }

    public Builder auteur(Long utilisateurId, Long ecoleId, String adresseIp) {
      this.utilisateurId = utilisateurId;
      this.ecoleId = ecoleId;
      this.adresseIp = adresseIp;
      return this;
    }

    public JournalAudit construire() {
      return new JournalAudit(this);
    }
  }
}
