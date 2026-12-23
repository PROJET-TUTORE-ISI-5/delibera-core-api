package com.delibera.ecole.domaine;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Logo d'une école (décision 0034) : une ligne par école, remplacée à chaque dépôt. Le contenu est
 * déjà contrôlé et, pour un SVG, nettoyé.
 */
@Entity
@Table(name = "logo_ecole")
public class LogoEcole {

  @Id
  @Column(name = "ecole_id")
  private Long ecoleId;

  @Column(nullable = false)
  private byte[] contenu;

  /** {@code image/png} ou {@code image/svg+xml}. */
  @Column(nullable = false, length = 20)
  private String type;

  @Column(name = "nom_fichier", nullable = false)
  private String nomFichier;

  @Column(nullable = false)
  private int taille;

  /** SHA-256 du contenu stocké, en hexadécimal. */
  @Column(nullable = false, length = 64)
  private String empreinte;

  /** UTC. */
  @Column(name = "depose_le", nullable = false)
  private LocalDateTime deposeLe;

  /** Réservé à JPA. */
  protected LogoEcole() {}

  public LogoEcole(Long ecoleId) {
    this.ecoleId = Objects.requireNonNull(ecoleId, "ecoleId");
  }

  /** Remplace le logo par un fichier déjà contrôlé. */
  public void remplacer(byte[] contenu, String type, String nomFichier, String empreinte,
      LocalDateTime deposeLe) {
    this.contenu = contenu.clone();
    this.type = type;
    this.nomFichier = nomFichier;
    this.taille = contenu.length;
    this.empreinte = empreinte;
    this.deposeLe = deposeLe;
  }

  public Long getEcoleId() {
    return ecoleId;
  }

  public byte[] getContenu() {
    return contenu.clone();
  }

  public String getType() {
    return type;
  }

  public String getNomFichier() {
    return nomFichier;
  }

  public int getTaille() {
    return taille;
  }

  public String getEmpreinte() {
    return empreinte;
  }

  public LocalDateTime getDeposeLe() {
    return deposeLe;
  }
}
