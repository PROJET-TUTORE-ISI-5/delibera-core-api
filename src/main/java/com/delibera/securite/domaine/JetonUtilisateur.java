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
 * Jeton à usage unique : activation, réinitialisation ou étape de connexion (SPEC M1, sections 5
 * et 6). Seule l'empreinte SHA-256 est stockée ; le jeton en clair n'est jamais enregistré.
 */
@Entity
@Table(name = "jeton_utilisateur")
public class JetonUtilisateur extends EntiteBase {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "utilisateur_id", nullable = false, updatable = false)
  private Utilisateur utilisateur;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false, length = 20)
  private TypeJeton type;

  /** SHA-256 du jeton, en hexadécimal. */
  @Column(nullable = false, updatable = false, length = 64)
  private String empreinte;

  @Column(name = "expire_le", nullable = false, updatable = false)
  private LocalDateTime expireLe;

  /** Étape ouverte par un jeton {@code ETAPE_CONNEXION} ; nulle pour les autres types. */
  @Enumerated(EnumType.STRING)
  @Column(updatable = false, length = 30)
  private EtapeConnexion etape;

  /** Étape CODE_EMAIL : SHA-256 du code envoyé, salé par l'empreinte du jeton (décision 0038). */
  @Column(name = "empreinte_code", updatable = false, length = 64)
  private String empreinteCode;

  /** Étape CODE_EMAIL : heure d'envoi du code, pour le délai avant un renvoi. */
  @Column(name = "code_envoye_le", updatable = false)
  private LocalDateTime codeEnvoyeLe;

  /** École qui invite, pour un jeton {@code INVITATION} (décision 0044) ; nulle sinon. */
  @Column(name = "ecole_id", updatable = false)
  private Long ecoleId;

  /** Vrai une fois le jeton consommé ou révoqué. */
  @Column(nullable = false)
  private boolean utilise;

  /** Réservé à JPA. */
  protected JetonUtilisateur() {}

  public JetonUtilisateur(Utilisateur utilisateur, TypeJeton type, String empreinte,
      LocalDateTime expireLe) {
    this.utilisateur = Objects.requireNonNull(utilisateur, "utilisateur");
    this.type = Objects.requireNonNull(type, "type");
    this.empreinte = Objects.requireNonNull(empreinte, "empreinte");
    this.expireLe = Objects.requireNonNull(expireLe, "expireLe");
    if (type == TypeJeton.ETAPE_CONNEXION) {
      throw new IllegalArgumentException("Un jeton d'étape se crée par JetonUtilisateur.etape");
    }
  }

  private JetonUtilisateur(Utilisateur utilisateur, EtapeConnexion etape, String empreinte,
      LocalDateTime expireLe) {
    this.utilisateur = Objects.requireNonNull(utilisateur, "utilisateur");
    this.type = TypeJeton.ETAPE_CONNEXION;
    this.etape = Objects.requireNonNull(etape, "etape");
    this.empreinte = Objects.requireNonNull(empreinte, "empreinte");
    this.expireLe = Objects.requireNonNull(expireLe, "expireLe");
  }

  /** Crée le jeton du lien d'acceptation d'une invitation dans une école (décision 0044). */
  public static JetonUtilisateur invitation(Utilisateur utilisateur, Long ecoleId,
      String empreinte, LocalDateTime expireLe) {
    JetonUtilisateur jeton = new JetonUtilisateur(utilisateur, TypeJeton.INVITATION, empreinte,
        expireLe);
    jeton.ecoleId = Objects.requireNonNull(ecoleId, "ecoleId");
    return jeton;
  }

  public Long getEcoleId() {
    return ecoleId;
  }

  /** Crée un jeton d'étape de connexion, qui n'ouvre que l'étape donnée (décision 0001). */
  public static JetonUtilisateur etape(Utilisateur utilisateur, EtapeConnexion etape,
      String empreinte, LocalDateTime expireLe) {
    return new JetonUtilisateur(utilisateur, etape, empreinte, expireLe);
  }

  /**
   * Crée le jeton de l'étape CODE_EMAIL, qui porte l'empreinte du code envoyé (décision 0038).
   */
  public static JetonUtilisateur codeEmail(Utilisateur utilisateur, String empreinte,
      LocalDateTime expireLe, String empreinteCode, LocalDateTime envoyeLe) {
    JetonUtilisateur jeton = new JetonUtilisateur(utilisateur, EtapeConnexion.CODE_EMAIL,
        empreinte, expireLe);
    jeton.empreinteCode = Objects.requireNonNull(empreinteCode, "empreinteCode");
    jeton.codeEnvoyeLe = Objects.requireNonNull(envoyeLe, "envoyeLe");
    return jeton;
  }

  /** Indique si le jeton peut encore servir : ni utilisé, ni expiré. */
  public boolean estValide(LocalDateTime maintenant) {
    return !utilise && maintenant.isBefore(expireLe);
  }

  /**
   * Consomme le jeton.
   *
   * @throws IllegalStateException s'il a déjà servi
   */
  public void consommer() {
    if (utilise) {
      throw new IllegalStateException("Jeton déjà utilisé");
    }
    utilise = true;
  }

  /** Rend le jeton inutilisable sans l'avoir consommé (nouveau lien, verrouillage). */
  public void revoquer() {
    utilise = true;
  }

  public Utilisateur getUtilisateur() {
    return utilisateur;
  }

  public TypeJeton getType() {
    return type;
  }

  public String getEmpreinte() {
    return empreinte;
  }

  public EtapeConnexion getEtape() {
    return etape;
  }

  public LocalDateTime getExpireLe() {
    return expireLe;
  }

  public String getEmpreinteCode() {
    return empreinteCode;
  }

  public LocalDateTime getCodeEnvoyeLe() {
    return codeEnvoyeLe;
  }

  public boolean isUtilise() {
    return utilise;
  }
}
