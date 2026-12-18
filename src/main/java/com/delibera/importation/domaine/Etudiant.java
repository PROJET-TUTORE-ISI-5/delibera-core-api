package com.delibera.importation.domaine;

import com.delibera.commun.entite.EntiteEcole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Étudiant accueilli par l'école (SPEC M5, section 6). Le matricule est unique dans l'école ; il
 * sert de clé de rattachement dans les fichiers importés.
 */
@Entity
@Table(name = "etudiant")
public class Etudiant extends EntiteEcole {

  public static final int LONGUEUR_MATRICULE = 30;
  public static final int LONGUEUR_NOM = 100;

  @Column(nullable = false, length = LONGUEUR_MATRICULE, updatable = false)
  private String matricule;

  @Column(nullable = false, length = LONGUEUR_NOM)
  private String nom;

  @Column(nullable = false, length = LONGUEUR_NOM)
  private String prenom;

  /** Import qui a créé l'étudiant ; nul pour une donnée saisie à la main. */
  @Column(name = "import_fichier_id", updatable = false)
  private Long importId;

  protected Etudiant() {}

  public Etudiant(String matricule, String nom, String prenom, Long importId) {
    this.matricule = Objects.requireNonNull(matricule, "matricule").strip();
    this.nom = Objects.requireNonNull(nom, "nom").strip();
    this.prenom = Objects.requireNonNull(prenom, "prenom").strip();
    this.importId = importId;
  }

  /** Prénom puis nom, comme sur les documents. */
  public String getNomComplet() {
    return prenom + " " + nom;
  }

  public String getMatricule() {
    return matricule;
  }

  public String getNom() {
    return nom;
  }

  public String getPrenom() {
    return prenom;
  }

  public Long getImportId() {
    return importId;
  }
}
