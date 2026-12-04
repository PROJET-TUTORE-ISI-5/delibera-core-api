package com.delibera.notification.domaine;

import com.delibera.commun.entite.EntiteBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Courriel de la file d'envoi (module M10, décision 0005).
 *
 * <p>Hérite de {@link EntiteBase}, et non de {@code EntiteEcole} : l'amorçage de l'administrateur
 * de la plateforme envoie un courriel sans école. Les variables du modèle, qui contiennent les
 * liens à jeton, sont chiffrées, puis effacées dès l'envoi réussi ou l'abandon : la ligne reste
 * comme trace, sans contenu.
 */
@Entity
@Table(name = "courriel")
public class Courriel extends EntiteBase {

  private static final int ERREUR_MAX = 255;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false, length = 30)
  private TypeCourriel type;

  @Column(nullable = false, updatable = false, length = 254)
  private String destinataire;

  @Column(name = "variables_chiffrees", columnDefinition = "text")
  private String variablesChiffrees;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StatutCourriel statut;

  @Column(name = "nb_tentatives", nullable = false)
  private int nbTentatives;

  /** UTC ; nulle quand le courriel n'est plus en attente. */
  @Column(name = "prochaine_tentative")
  private LocalDateTime prochaineTentative;

  /** UTC ; nulle tant que le courriel n'est pas parti. */
  @Column(name = "envoye_le")
  private LocalDateTime envoyeLe;

  /** Type d'erreur SMTP seulement, sans adresse ni contenu. */
  @Column(name = "derniere_erreur", length = ERREUR_MAX)
  private String derniereErreur;

  @Column(name = "ecole_id", updatable = false)
  private Long ecoleId;

  /** Réservé à JPA. */
  protected Courriel() {}

  /** Met un courriel en attente, à envoyer dès maintenant. */
  public Courriel(TypeCourriel type, String destinataire, String variablesChiffrees, Long ecoleId,
      LocalDateTime maintenant) {
    this.type = Objects.requireNonNull(type, "type");
    this.destinataire = Objects.requireNonNull(destinataire, "destinataire");
    this.variablesChiffrees = Objects.requireNonNull(variablesChiffrees, "variablesChiffrees");
    this.ecoleId = ecoleId;
    this.statut = StatutCourriel.EN_ATTENTE;
    this.prochaineTentative = Objects.requireNonNull(maintenant, "maintenant");
  }

  /** Le courriel est parti : ses variables sont effacées. */
  public void marquerEnvoye(LocalDateTime maintenant) {
    nbTentatives++;
    statut = StatutCourriel.ENVOYE;
    envoyeLe = maintenant;
    prochaineTentative = null;
    variablesChiffrees = null;
  }

  /**
   * Enregistre un échec d'envoi. Après l'échec n° k, la tentative suivante a lieu après
   * {@code delais[k-1]} ; quand les délais sont épuisés, le courriel est abandonné et ses variables
   * sont effacées.
   *
   * @return {@code true} si le courriel est abandonné
   */
  public boolean enregistrerEchec(LocalDateTime maintenant, String erreur, List<Duration> delais) {
    nbTentatives++;
    derniereErreur = erreur == null || erreur.length() <= ERREUR_MAX
        ? erreur
        : erreur.substring(0, ERREUR_MAX);
    if (nbTentatives > delais.size()) {
      statut = StatutCourriel.ABANDONNE;
      prochaineTentative = null;
      variablesChiffrees = null;
      return true;
    }
    prochaineTentative = maintenant.plus(delais.get(nbTentatives - 1));
    return false;
  }

  public TypeCourriel getType() {
    return type;
  }

  public String getDestinataire() {
    return destinataire;
  }

  public String getVariablesChiffrees() {
    return variablesChiffrees;
  }

  public StatutCourriel getStatut() {
    return statut;
  }

  public int getNbTentatives() {
    return nbTentatives;
  }

  public LocalDateTime getProchaineTentative() {
    return prochaineTentative;
  }

  public LocalDateTime getEnvoyeLe() {
    return envoyeLe;
  }

  public String getDerniereErreur() {
    return derniereErreur;
  }

  public Long getEcoleId() {
    return ecoleId;
  }
}
