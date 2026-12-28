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
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Rattachement d'un compte à une école (décision 0044) : une personne a un seul compte et un
 * rattachement par école où elle travaille. Il se crée par {@link Utilisateur}.
 */
@Entity
@Table(name = "rattachement_ecole")
public class RattachementEcole extends EntiteBase {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "utilisateur_id", nullable = false, updatable = false)
  private Utilisateur utilisateur;

  @Column(name = "ecole_id", nullable = false, updatable = false)
  private Long ecoleId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private StatutRattachement statut;

  /** Activation dans cette école ; désactiver le compte depuis une école ne touche qu'elle. */
  @Column(nullable = false)
  private boolean actif;

  @Column(name = "invite_le")
  private LocalDateTime inviteLe;

  @Column(name = "accepte_le")
  private LocalDateTime accepteLe;

  /** Réservé à JPA. */
  protected RattachementEcole() {}

  RattachementEcole(Utilisateur utilisateur, Long ecoleId, StatutRattachement statut,
      LocalDateTime le) {
    this.utilisateur = Objects.requireNonNull(utilisateur, "utilisateur");
    this.ecoleId = Objects.requireNonNull(ecoleId, "ecoleId");
    this.statut = Objects.requireNonNull(statut, "statut");
    this.actif = true;
    if (statut == StatutRattachement.INVITE) {
      this.inviteLe = le;
    } else {
      this.accepteLe = le;
    }
  }

  /** L'école est accessible : rattachement accepté et actif. */
  public boolean estUtilisable() {
    return statut == StatutRattachement.ACTIF && actif;
  }

  void accepter(LocalDateTime maintenant) {
    this.statut = StatutRattachement.ACTIF;
    this.accepteLe = maintenant;
  }

  void activer(boolean valeur) {
    this.actif = valeur;
  }

  public Utilisateur getUtilisateur() {
    return utilisateur;
  }

  public Long getEcoleId() {
    return ecoleId;
  }

  public StatutRattachement getStatut() {
    return statut;
  }

  public boolean isActif() {
    return actif;
  }

  public LocalDateTime getInviteLe() {
    return inviteLe;
  }

  public LocalDateTime getAccepteLe() {
    return accepteLe;
  }
}
