package com.delibera.portail.domaine;

import com.delibera.commun.entite.EntiteBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Session d'un étudiant sur le portail (décision 0048). Elle hérite de {@link EntiteBase} et porte
 * son école à part : elle est vérifiée à chaque requête, avant que l'école de la requête soit
 * connue. Mêmes durées que celles du personnel : 30 min d'inactivité, 12 h au plus.
 */
@Entity
@Table(name = "session_etudiant")
public class SessionEtudiant extends EntiteBase {

  @Column(name = "compte_etudiant_id", nullable = false, updatable = false)
  private Long compteId;

  @Column(name = "ecole_id", nullable = false, updatable = false)
  private Long ecoleId;

  @Column(name = "empreinte_jeton_renouvellement", nullable = false, length = 64)
  private String empreinteJetonRenouvellement;

  @Column(name = "ouverte_le", nullable = false, updatable = false)
  private LocalDateTime ouverteLe;

  @Column(name = "derniere_activite", nullable = false)
  private LocalDateTime derniereActivite;

  @Column(nullable = false)
  private boolean revoquee;

  protected SessionEtudiant() {}

  public SessionEtudiant(Long compteId, Long ecoleId, String empreinte, LocalDateTime maintenant) {
    this.compteId = Objects.requireNonNull(compteId, "compteId");
    this.ecoleId = Objects.requireNonNull(ecoleId, "ecoleId");
    this.empreinteJetonRenouvellement = Objects.requireNonNull(empreinte, "empreinte");
    this.ouverteLe = maintenant;
    this.derniereActivite = maintenant;
  }

  public boolean estActive(LocalDateTime maintenant, Duration inactiviteMax, Duration dureeMax) {
    return !revoquee && maintenant.isBefore(derniereActivite.plus(inactiviteMax))
        && maintenant.isBefore(ouverteLe.plus(dureeMax));
  }

  public LocalDateTime finAuPlusTard(Duration dureeMax) {
    return ouverteLe.plus(dureeMax);
  }

  /** Nouveau jeton de renouvellement : l'ancien ne sert plus. */
  public void renouveler(String empreinte, LocalDateTime maintenant) {
    this.empreinteJetonRenouvellement = Objects.requireNonNull(empreinte, "empreinte");
    this.derniereActivite = maintenant;
  }

  public void enregistrerActivite(LocalDateTime maintenant) {
    this.derniereActivite = maintenant;
  }

  public void revoquer() {
    this.revoquee = true;
  }

  public Long getCompteId() {
    return compteId;
  }

  public Long getEcoleId() {
    return ecoleId;
  }

  public boolean isRevoquee() {
    return revoquee;
  }
}
