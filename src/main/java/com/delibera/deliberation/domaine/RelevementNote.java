package com.delibera.deliberation.domaine;

import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.domaine.InscriptionPedagogique;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Relèvement d'une note d'EC par le jury (CU06) : il modifie le résultat d'EC d'une version de
 * situation, jamais une {@code Note} (BNF04). La situation est recalculée dans une nouvelle
 * version. Hausse seulement, jusqu'à 20, sur un EC non validé (décision 0021).
 */
@Entity
@Table(name = "relevement_note")
public class RelevementNote extends EntiteEcole {

  public static final String RELEVEMENT_INVALIDE = "RELEVEMENT_INVALIDE";
  private static final BigDecimal NOTE_MAX = BigDecimal.valueOf(20);

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "deliberation_id", nullable = false, updatable = false)
  private Deliberation deliberation;

  /** Résultat d'EC de la version relevée. */
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "resultat_ec_id", nullable = false, updatable = false)
  private ResultatEC resultatEC;

  /** Inscription à l'enseignement : retrouve le relèvement dans les versions suivantes. */
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "inscription_pedagogique_id", nullable = false, updatable = false)
  private InscriptionPedagogique inscriptionPedagogique;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "membre_jury_id", nullable = false, updatable = false)
  private MembreJury membre;

  @Column(name = "ancienne_valeur", precision = 4, scale = 2, updatable = false)
  private BigDecimal ancienneValeur;

  @Column(name = "nouvelle_valeur", nullable = false, precision = 4, scale = 2,
      updatable = false)
  private BigDecimal nouvelleValeur;

  @Column(nullable = false, length = 1000, updatable = false)
  private String motif;

  @Column(name = "date_relevement", nullable = false, updatable = false)
  private LocalDateTime dateRelevement;

  /** Réservé à JPA. */
  protected RelevementNote() {}

  /**
   * @throws RegleMetierException {@code MOTIF_OBLIGATOIRE}, {@code RELEVEMENT_INVALIDE} (EC
   *     validé, note non supérieure à la note retenue, au-delà de 20 ou à plus de deux décimales)
   */
  public RelevementNote(Deliberation deliberation, ResultatEC resultatEC, MembreJury membre,
      BigDecimal nouvelleValeur, String motif, LocalDateTime date) {
    if (motif == null || motif.isBlank()) {
      throw new RegleMetierException(DecisionJury.MOTIF_OBLIGATOIRE, "Le motif du relèvement "
          + "est obligatoire.");
    }
    if (resultatEC.isValide()) {
      throw new RegleMetierException(RELEVEMENT_INVALIDE, "L'EC "
          + resultatEC.getEc().getCodeEC() + " est déjà validé.");
    }
    BigDecimal actuelle = resultatEC.noteRetenue();
    if (nouvelleValeur == null || nouvelleValeur.scale() > 2
        && nouvelleValeur.stripTrailingZeros().scale() > 2
        || nouvelleValeur.compareTo(NOTE_MAX) > 0
        || actuelle != null && nouvelleValeur.compareTo(actuelle) <= 0) {
      throw new RegleMetierException(RELEVEMENT_INVALIDE, "La nouvelle note doit dépasser la "
          + "note retenue (" + (actuelle == null ? "aucune" : actuelle.toPlainString())
          + "), sans dépasser 20, avec deux décimales au plus.");
    }
    this.deliberation = Objects.requireNonNull(deliberation, "deliberation");
    this.resultatEC = resultatEC;
    this.inscriptionPedagogique = resultatEC.getInscriptionPedagogique();
    this.membre = Objects.requireNonNull(membre, "membre");
    this.ancienneValeur = actuelle;
    this.nouvelleValeur = nouvelleValeur.setScale(2);
    this.motif = motif.strip();
    this.dateRelevement = Objects.requireNonNull(date, "date");
  }

  public Deliberation getDeliberation() {
    return deliberation;
  }

  public ResultatEC getResultatEC() {
    return resultatEC;
  }

  public InscriptionPedagogique getInscriptionPedagogique() {
    return inscriptionPedagogique;
  }

  public MembreJury getMembre() {
    return membre;
  }

  public BigDecimal getAncienneValeur() {
    return ancienneValeur;
  }

  public BigDecimal getNouvelleValeur() {
    return nouvelleValeur;
  }

  public String getMotif() {
    return motif;
  }

  public LocalDateTime getDateRelevement() {
    return dateRelevement;
  }
}
