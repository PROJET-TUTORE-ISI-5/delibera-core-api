package com.delibera.deliberation.domaine;

import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * Réclamation d'un étudiant sur une délibération publiée (CU14), saisie par le gestionnaire.
 * Hors délai, elle est close aussitôt ({@code HORS_DELAI}). La réouverture qu'elle motive,
 * demandée par le gestionnaire puis autorisée par le président, y est enregistrée (décision
 * 0023).
 */
@Entity
@Table(name = "reclamation")
public class Reclamation extends EntiteEcole {

  public static final String RECLAMATION_INVALIDE = "RECLAMATION_INVALIDE";

  @Column(nullable = false, length = 40, updatable = false)
  private String numero;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "deliberation_id", nullable = false, updatable = false)
  private Deliberation deliberation;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "inscription_annuelle_id", nullable = false, updatable = false)
  private InscriptionAnnuelle inscriptionAnnuelle;

  /** Résultat d'EC contesté, dans la version en vigueur au dépôt ; nul pour la décision. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "resultat_ec_id", updatable = false)
  private ResultatEC resultatEC;

  @Column(nullable = false, length = 200, updatable = false)
  private String objet;

  @Column(nullable = false, length = 2000, updatable = false)
  private String motif;

  @Column(name = "date_depot", nullable = false, updatable = false)
  private LocalDate dateDepot;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StatutReclamation statut;

  @Column(length = 2000)
  private String issue;

  @Column(name = "date_cloture")
  private LocalDateTime dateCloture;

  /** Nul pour une réclamation déposée par l'étudiant sur le portail (décision 0048). */
  @Column(name = "enregistree_par", updatable = false)
  private Long enregistreePar;

  @Column(name = "deposee_par_etudiant", nullable = false, updatable = false)
  private boolean deposeeParEtudiant;

  @Column(name = "motif_demande", length = 1000)
  private String motifDemande;

  @Column(name = "date_demande")
  private LocalDateTime dateDemande;

  @Column(name = "demandee_par")
  private Long demandeePar;

  @Column(name = "motif_reouverture", length = 1000)
  private String motifReouverture;

  @Column(name = "date_reouverture")
  private LocalDateTime dateReouverture;

  @Column(name = "autorisee_par")
  private Long autoriseePar;

  /** Réservé à JPA. */
  protected Reclamation() {}

  /**
   * Enregistre la réclamation ; hors délai (dépôt après la publication + délai), elle est close
   * aussitôt avec le statut {@code HORS_DELAI}.
   *
   * @param auteur compte du personnel qui l'enregistre ; nul si l'étudiant la dépose lui-même
   *     sur le portail (décision 0048)
   * @throws RegleMetierException {@code RECLAMATION_INVALIDE} (objet ou motif vide,
   *     délibération non publiée)
   */
  public Reclamation(String numero, Deliberation deliberation, InscriptionAnnuelle inscription,
      ResultatEC resultatEC, String objet, String motif, LocalDate dateDepot, Long auteur,
      LocalDateTime maintenant) {
    if (objet == null || objet.isBlank() || motif == null || motif.isBlank()) {
      throw new RegleMetierException(RECLAMATION_INVALIDE, "L'objet et le motif de la "
          + "réclamation sont obligatoires.");
    }
    if (!deliberation.estPubliee()) {
      throw new RegleMetierException(RECLAMATION_INVALIDE, "Les réclamations se déposent "
          + "après la publication des résultats.");
    }
    this.numero = Objects.requireNonNull(numero, "numero");
    this.deliberation = deliberation;
    this.inscriptionAnnuelle = Objects.requireNonNull(inscription, "inscription");
    this.resultatEC = resultatEC;
    this.objet = objet.strip();
    this.motif = motif.strip();
    this.dateDepot = Objects.requireNonNull(dateDepot, "dateDepot");
    this.enregistreePar = auteur;
    this.deposeeParEtudiant = auteur == null;
    int delai = deliberation.getParametres().getDelaiReclamationJours();
    if (estDansLeDelai(deliberation.getDatePublication(), delai)) {
      this.statut = StatutReclamation.RECUE;
    } else {
      this.statut = StatutReclamation.HORS_DELAI;
      this.issue = "Déposée le " + dateDepot + ", après le délai de " + delai + " jour(s) "
          + "suivant la publication du " + deliberation.getDatePublication() + ".";
      this.dateCloture = maintenant;
    }
  }

  /** Dépôt au plus tard le jour de la publication + {@code delaiJours}. */
  public boolean estDansLeDelai(LocalDate publication, int delaiJours) {
    return !dateDepot.isAfter(publication.plusDays(delaiJours));
  }

  /**
   * Le gestionnaire demande la réouverture (CU14) : la réclamation passe en instruction.
   *
   * @throws RegleMetierException {@code MOTIF_OBLIGATOIRE}, {@code RECLAMATION_INVALIDE}
   *     (réclamation close ou déjà en instruction)
   */
  public void demanderReouverture(String motif, Long auteur, LocalDateTime date) {
    exigerMotif(motif);
    if (statut != StatutReclamation.RECUE) {
      throw new RegleMetierException(RECLAMATION_INVALIDE, "La réouverture se demande sur une "
          + "réclamation reçue (statut actuel : " + statut + ").");
    }
    this.statut = StatutReclamation.EN_INSTRUCTION;
    this.motifDemande = motif.strip();
    this.demandeePar = Objects.requireNonNull(auteur, "auteur");
    this.dateDemande = Objects.requireNonNull(date, "date");
  }

  /** Le président autorise la réouverture demandée ; la délibération passe {@code ROUVERTE}. */
  public void autoriserReouverture(String motif, Long president, LocalDateTime date) {
    exigerMotif(motif);
    if (statut != StatutReclamation.EN_INSTRUCTION || dateReouverture != null) {
      throw new RegleMetierException(RECLAMATION_INVALIDE, "Aucune demande de réouverture en "
          + "attente sur la réclamation " + numero + ".");
    }
    deliberation.rouvrir(date);
    this.motifReouverture = motif.strip();
    this.autoriseePar = Objects.requireNonNull(president, "president");
    this.dateReouverture = date;
  }

  /**
   * Clôt la réclamation. {@code ACCEPTEE} : la délibération a été rouverte depuis le dépôt puis
   * clôturée à nouveau (la correction est faite) ; {@code REJETEE} : à tout moment.
   *
   * <p>Les horodatages sont en UTC et la date de dépôt est un jour de l'école : la réouverture
   * est ramenée au {@code fuseau} de l'école avant d'être comparée au dépôt.
   *
   * @throws RegleMetierException {@code MOTIF_OBLIGATOIRE} (issue vide),
   *     {@code RECLAMATION_INVALIDE}
   */
  public void cloturer(StatutReclamation nouveau, String issue, LocalDateTime date,
      ZoneId fuseau) {
    if (issue == null || issue.isBlank()) {
      throw new RegleMetierException(DecisionJury.MOTIF_OBLIGATOIRE, "L'issue de la "
          + "réclamation est obligatoire.");
    }
    if (statut.estClose()) {
      throw new RegleMetierException(RECLAMATION_INVALIDE, "La réclamation " + numero
          + " est déjà close (" + statut + ").");
    }
    if (nouveau != StatutReclamation.ACCEPTEE && nouveau != StatutReclamation.REJETEE) {
      throw new RegleMetierException(RECLAMATION_INVALIDE, "Une réclamation se clôt acceptée "
          + "ou rejetée.");
    }
    if (nouveau == StatutReclamation.ACCEPTEE && !estCorrigee(fuseau)) {
      throw new RegleMetierException(RECLAMATION_INVALIDE, "Acceptée seulement après une "
          + "réouverture postérieure au dépôt, suivie d'une nouvelle clôture.");
    }
    this.statut = nouveau;
    this.issue = issue.strip();
    this.dateCloture = Objects.requireNonNull(date, "date");
  }

  private boolean estCorrigee(ZoneId fuseau) {
    LocalDateTime reouverture = deliberation.getDateReouverture();
    return deliberation.getStatut() == StatutDeliberation.CLOTUREE && reouverture != null
        && !jourDans(reouverture, fuseau).isBefore(dateDepot)
        && deliberation.getDateCloture().isAfter(reouverture);
  }

  /** Jour, dans le fuseau de l'école, d'un horodatage UTC. */
  private static LocalDate jourDans(LocalDateTime utc, ZoneId fuseau) {
    return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(fuseau).toLocalDate();
  }

  private static void exigerMotif(String motif) {
    if (motif == null || motif.isBlank()) {
      throw new RegleMetierException(DecisionJury.MOTIF_OBLIGATOIRE, "Le motif est "
          + "obligatoire.");
    }
  }

  public String getNumero() {
    return numero;
  }

  public Deliberation getDeliberation() {
    return deliberation;
  }

  public InscriptionAnnuelle getInscriptionAnnuelle() {
    return inscriptionAnnuelle;
  }

  public ResultatEC getResultatEC() {
    return resultatEC;
  }

  public String getObjet() {
    return objet;
  }

  public String getMotif() {
    return motif;
  }

  public LocalDate getDateDepot() {
    return dateDepot;
  }

  public StatutReclamation getStatut() {
    return statut;
  }

  public String getIssue() {
    return issue;
  }

  public LocalDateTime getDateCloture() {
    return dateCloture;
  }

  /** Déposée par l'étudiant sur le portail (décision 0048), sans auteur parmi le personnel. */
  public boolean isDeposeeParEtudiant() {
    return deposeeParEtudiant;
  }

  public Long getEnregistreePar() {
    return enregistreePar;
  }

  public String getMotifDemande() {
    return motifDemande;
  }

  public LocalDateTime getDateDemande() {
    return dateDemande;
  }

  public Long getDemandeePar() {
    return demandeePar;
  }

  public String getMotifReouverture() {
    return motifReouverture;
  }

  public LocalDateTime getDateReouverture() {
    return dateReouverture;
  }

  public Long getAutoriseePar() {
    return autoriseePar;
  }
}
