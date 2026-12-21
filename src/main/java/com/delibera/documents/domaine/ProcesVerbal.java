package com.delibera.documents.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Procès-verbal d'une délibération (CU09, décision 0025). Chaque génération est une nouvelle
 * version : les versions d'une délibération partagent un numéro, aucune n'est supprimée. Le PDF
 * est stocké hors de la base ; {@code empreinteSha256} prouve qu'il n'a pas changé,
 * {@code empreinteContenu} (imprimée sur le PV) porte sur ses données.
 *
 * <p>Un PV généré hors séance et avant la clôture (délibération pré-délibérée ou rouverte) est un
 * projet : il ne se signe pas. Un PV signé ne change plus.
 */
@Entity
@Table(name = "proces_verbal")
public class ProcesVerbal extends EntiteEcole {

  public static final String PV_NON_SIGNABLE = "PV_NON_SIGNABLE";

  @Column(name = "deliberation_id", nullable = false, updatable = false)
  private Long deliberationId;

  @Column(nullable = false, length = 40, updatable = false)
  private String numero;

  @Column(nullable = false, updatable = false)
  private int version;

  @Column(nullable = false, updatable = false)
  private boolean projet;

  @Column(name = "date_generation", nullable = false, updatable = false)
  private LocalDateTime dateGeneration;

  @Column(name = "genere_par", nullable = false, updatable = false)
  private Long generePar;

  @Column(name = "chemin_fichier", nullable = false, updatable = false)
  private String cheminFichier;

  @Column(nullable = false, updatable = false)
  private long taille;

  @Column(name = "empreinte_sha256", nullable = false, length = 64, updatable = false)
  private String empreinteSha256;

  @Column(name = "empreinte_contenu", nullable = false, length = 64, updatable = false)
  private String empreinteContenu;

  @Column(name = "date_signature")
  private LocalDateTime dateSignature;

  @Column(name = "signe_par")
  private Long signePar;

  /** Réservé à JPA. */
  protected ProcesVerbal() {}

  /** Version générée d'un PV, avec son fichier déjà écrit. */
  public ProcesVerbal(Long deliberationId, String numero, int version, boolean projet,
      LocalDateTime dateGeneration, Long generePar, String cheminFichier, long taille,
      String empreinteSha256, String empreinteContenu) {
    if (version < 1) {
      throw new IllegalArgumentException("La version d'un PV commence à 1.");
    }
    this.deliberationId = Objects.requireNonNull(deliberationId);
    this.numero = Objects.requireNonNull(numero);
    this.version = version;
    this.projet = projet;
    this.dateGeneration = Objects.requireNonNull(dateGeneration);
    this.generePar = Objects.requireNonNull(generePar);
    this.cheminFichier = Objects.requireNonNull(cheminFichier);
    this.taille = taille;
    this.empreinteSha256 = Objects.requireNonNull(empreinteSha256);
    this.empreinteContenu = Objects.requireNonNull(empreinteContenu);
  }

  /**
   * Enregistre la signature du président.
   *
   * @throws RegleMetierException {@code PV_NON_SIGNABLE} pour un projet ou un PV déjà signé
   */
  public void signer(Long utilisateurId, LocalDateTime date) {
    if (projet) {
      throw new RegleMetierException(PV_NON_SIGNABLE, "Un PV généré hors séance est un projet : "
          + "générez le PV pendant la séance ou après la clôture.");
    }
    if (estSigne()) {
      throw new RegleMetierException(PV_NON_SIGNABLE, "Le PV " + numero + " version " + version
          + " est déjà signé.");
    }
    this.signePar = Objects.requireNonNull(utilisateurId);
    this.dateSignature = Objects.requireNonNull(date);
  }

  public boolean estSigne() {
    return dateSignature != null;
  }

  public Long getDeliberationId() {
    return deliberationId;
  }

  public String getNumero() {
    return numero;
  }

  public int getVersion() {
    return version;
  }

  public boolean isProjet() {
    return projet;
  }

  public LocalDateTime getDateGeneration() {
    return dateGeneration;
  }

  public Long getGenerePar() {
    return generePar;
  }

  public String getCheminFichier() {
    return cheminFichier;
  }

  public long getTaille() {
    return taille;
  }

  public String getEmpreinteSha256() {
    return empreinteSha256;
  }

  public String getEmpreinteContenu() {
    return empreinteContenu;
  }

  public LocalDateTime getDateSignature() {
    return dateSignature;
  }

  public Long getSignePar() {
    return signePar;
  }
}
