package com.delibera.importation.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Fichier téléversé (CU03, CU07) : provenance des données importées (SPEC M5, section 6).
 *
 * <p>Entre l'aperçu et la validation, l'import est {@link StatutImport#EN_ATTENTE} et garde le
 * contenu du fichier, 24 heures au plus (décision 0009). À la validation, le contenu est effacé :
 * il ne reste que les métadonnées (nom, empreinte SHA-256, nombres de lignes).
 */
@Entity
@Table(name = "import_fichier")
public class ImportFichier extends EntiteEcole {

  /** Durée de conservation d'un aperçu non validé (décision 0009). */
  public static final Duration DUREE_ATTENTE = Duration.ofHours(24);

  public static final String IMPORT_DEJA_VALIDE = "IMPORT_DEJA_VALIDE";

  @Column(name = "annee_academique_id", nullable = false, updatable = false)
  private Long anneeId;

  @Enumerated(EnumType.STRING)
  @Column(name = "type_donnees", nullable = false, length = 30, updatable = false)
  private TypeDonneesImport typeDonnees;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StatutImport statut;

  @Column(name = "nom_fichier", nullable = false, length = 255, updatable = false)
  private String nomFichier;

  @Column(name = "empreinte_sha256", nullable = false, length = 64, updatable = false)
  private String empreinteSha256;

  @Column(name = "contenu")
  private byte[] contenu;

  @Column(name = "date_import", nullable = false, updatable = false)
  private LocalDateTime dateImport;

  @Column(name = "date_validation")
  private LocalDateTime dateValidation;

  @Column(name = "nb_lignes", nullable = false)
  private int nbLignes;

  @Column(name = "nb_anomalies", nullable = false)
  private int nbAnomalies;

  @Column(name = "nb_importees", nullable = false)
  private int nbImportees;

  @Column(name = "nb_exclues", nullable = false)
  private int nbExclues;

  /** Cellules corrigées dans l'aperçu (décision 0049). */
  @Column(name = "nb_corrections", nullable = false)
  private int nbCorrections;

  protected ImportFichier() {}

  /**
   * Import en attente de validation, après l'aperçu.
   *
   * @param nbAnomalies lignes en anomalie à l'aperçu
   */
  public ImportFichier(Long anneeId, TypeDonneesImport typeDonnees, String nomFichier,
      String empreinteSha256, byte[] contenu, int nbLignes, int nbAnomalies,
      LocalDateTime dateImport) {
    this.anneeId = Objects.requireNonNull(anneeId);
    this.typeDonnees = Objects.requireNonNull(typeDonnees);
    this.nomFichier = Objects.requireNonNull(nomFichier);
    this.empreinteSha256 = Objects.requireNonNull(empreinteSha256);
    this.contenu = Objects.requireNonNull(contenu).clone();
    this.nbLignes = nbLignes;
    this.nbAnomalies = nbAnomalies;
    this.dateImport = Objects.requireNonNull(dateImport);
    this.statut = StatutImport.EN_ATTENTE;
  }

  /** Fin de conservation de l'aperçu ; {@code null} une fois l'import validé. */
  public LocalDateTime expireLe() {
    return statut == StatutImport.EN_ATTENTE ? dateImport.plus(DUREE_ATTENTE) : null;
  }

  /**
   * Vérifie que l'aperçu peut encore être validé.
   *
   * @throws ConflitException {@code IMPORT_DEJA_VALIDE}
   * @throws RessourceIntrouvableException aperçu expiré : il est traité comme supprimé, la purge
   *     pouvant passer à tout moment
   */
  public void verifierValidable(LocalDateTime maintenant) {
    if (statut == StatutImport.VALIDE) {
      throw new ConflitException(IMPORT_DEJA_VALIDE, "Cet import est déjà validé : téléversez "
          + "à nouveau le fichier pour l'importer une seconde fois.");
    }
    if (!maintenant.isBefore(expireLe())) {
      throw new RessourceIntrouvableException("Import", id);
    }
  }

  /** Enregistre le résultat de la validation et efface le contenu du fichier (décision 0009). */
  public void valider(int importees, int exclues, int anomalies, LocalDateTime maintenant) {
    this.nbImportees = importees;
    this.nbExclues = exclues;
    this.nbAnomalies = anomalies;
    this.dateValidation = maintenant;
    this.statut = StatutImport.VALIDE;
    this.contenu = null;
  }

  /** Nombre de cellules corrigées dans l'aperçu, gardé après la validation. */
  public void compterCorrections(int nombre) {
    this.nbCorrections = nombre;
  }

  public Long getAnneeId() {
    return anneeId;
  }

  public TypeDonneesImport getTypeDonnees() {
    return typeDonnees;
  }

  public StatutImport getStatut() {
    return statut;
  }

  public String getNomFichier() {
    return nomFichier;
  }

  public String getEmpreinteSha256() {
    return empreinteSha256;
  }

  /** Copie du contenu du fichier ; {@code null} une fois l'import validé. */
  public byte[] getContenu() {
    return contenu == null ? null : contenu.clone();
  }

  public LocalDateTime getDateImport() {
    return dateImport;
  }

  public LocalDateTime getDateValidation() {
    return dateValidation;
  }

  public int getNbLignes() {
    return nbLignes;
  }

  public int getNbAnomalies() {
    return nbAnomalies;
  }

  public int getNbImportees() {
    return nbImportees;
  }

  public int getNbExclues() {
    return nbExclues;
  }

  public int getNbCorrections() {
    return nbCorrections;
  }
}
