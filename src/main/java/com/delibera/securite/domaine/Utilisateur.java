package com.delibera.securite.domaine;

import com.delibera.commun.entite.EntiteBase;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Compte d'un utilisateur (SPEC M1, section 5).
 *
 * <p>Un compte sans école est un administrateur de la plateforme. L'e-mail est unique sur toute la
 * plateforme et enregistré en minuscules (décision 0006). Tant que le mot de passe n'est pas
 * défini, le compte est en attente d'activation.
 */
@Entity
@Table(name = "utilisateur")
public class Utilisateur extends EntiteBase {

  private static final Pattern FORMAT_EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

  @Column(nullable = false, length = 254)
  private String email;

  @Column(nullable = false, length = 100)
  private String nom;

  @Column(nullable = false, length = 100)
  private String prenom;

  /** Empreinte BCrypt ; nulle tant que le compte n'est pas activé. */
  @Column(name = "mot_de_passe_hache", length = 100)
  private String motDePasseHache;

  @Column(nullable = false)
  private boolean actif;

  @Column(name = "doit_changer_mot_de_passe", nullable = false)
  private boolean doitChangerMotDePasse;

  /** Échecs consécutifs (mots de passe et codes TOTP faux). */
  @Column(name = "nb_echecs", nullable = false)
  private int nbEchecs;

  @Column(name = "verrouille_jusqua")
  private LocalDateTime verrouilleJusqua;

  @Column(name = "derniere_connexion")
  private LocalDateTime derniereConnexion;

  /** Secret TOTP chiffré en AES-256-GCM ({@code ChiffrementAes}). */
  @Column(name = "secret_totp_chiffre")
  private String secretTotpChiffre;

  /** Secret en cours d'enrôlement, qui ne remplace l'actuel qu'après confirmation. */
  @Column(name = "secret_totp_en_attente_chiffre")
  private String secretTotpEnAttenteChiffre;

  @Column(name = "totp_enregistre_le")
  private LocalDateTime totpEnregistreLe;

  @Column(name = "mot_de_passe_modifie_le")
  private LocalDateTime motDePasseModifieLe;

  /** Nul pour l'administrateur de la plateforme. Filtré explicitement (pas d'EntiteEcole). */
  @Column(name = "ecole_id", updatable = false)
  private Long ecoleId;

  @OneToMany(mappedBy = "utilisateur", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<AffectationRole> affectations = new ArrayList<>();

  /** Réservé à JPA. */
  protected Utilisateur() {}

  /**
   * Crée un compte actif, en attente d'activation (sans mot de passe).
   *
   * @param ecoleId école du compte ; nulle pour un administrateur de la plateforme
   */
  public Utilisateur(String email, String prenom, String nom, Long ecoleId) {
    this.email = normaliserEmail(email);
    this.prenom = obligatoire(prenom, "PRENOM_OBLIGATOIRE", "Le prénom est obligatoire.");
    this.nom = obligatoire(nom, "NOM_OBLIGATOIRE", "Le nom est obligatoire.");
    this.ecoleId = ecoleId;
    this.actif = true;
  }

  /**
   * Met l'e-mail sous la forme enregistrée : sans espaces autour, en minuscules.
   *
   * @throws RegleMetierException {@code EMAIL_INVALIDE} si l'adresse est absente ou mal formée
   */
  public static String normaliserEmail(String email) {
    String normalise = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    if (normalise.length() > 254 || !FORMAT_EMAIL.matcher(normalise).matches()) {
      throw new RegleMetierException("EMAIL_INVALIDE", "L'adresse e-mail n'est pas valide.");
    }
    return normalise;
  }

  /** Corrige l'identité du compte (CU12). */
  public void modifier(String email, String prenom, String nom) {
    this.email = normaliserEmail(email);
    this.prenom = obligatoire(prenom, "PRENOM_OBLIGATOIRE", "Le prénom est obligatoire.");
    this.nom = obligatoire(nom, "NOM_OBLIGATOIRE", "Le nom est obligatoire.");
  }

  // --- Verrouillage ---

  /** Indique si le compte est verrouillé à l'instant donné. */
  public boolean estVerrouille(LocalDateTime maintenant) {
    return verrouilleJusqua != null && maintenant.isBefore(verrouilleJusqua);
  }

  /**
   * Compte un échec (mot de passe ou code TOTP faux). Au {@code maxEchecs}-ième échec consécutif,
   * le compte est verrouillé pour {@code duree}. Après la fin d'un verrouillage, le compteur
   * repart de zéro.
   *
   * @return vrai si cet échec vient de verrouiller le compte
   */
  public boolean enregistrerEchec(int maxEchecs, Duration duree, LocalDateTime maintenant) {
    if (verrouilleJusqua != null && !estVerrouille(maintenant)) {
      deverrouiller();
    }
    nbEchecs++;
    if (nbEchecs >= maxEchecs && !estVerrouille(maintenant)) {
      verrouilleJusqua = maintenant.plus(duree);
      return true;
    }
    return false;
  }

  /** Remet le compteur d'échecs à zéro, après une connexion réussie. */
  public void reinitialiserEchecs() {
    nbEchecs = 0;
    verrouilleJusqua = null;
  }

  /** Lève le verrouillage avant son terme (CU12, administrateur). */
  public void deverrouiller() {
    nbEchecs = 0;
    verrouilleJusqua = null;
  }

  /** Nombre d'échecs encore permis avant le verrouillage. */
  public int tentativesRestantes(int maxEchecs) {
    return Math.max(0, maxEchecs - nbEchecs);
  }

  // --- Mot de passe et connexion ---

  /** Indique si le compte attend encore son activation (aucun mot de passe défini). */
  public boolean estEnAttenteActivation() {
    return motDePasseHache == null;
  }

  /** Enregistre une nouvelle empreinte BCrypt ; lève l'obligation de changer le mot de passe. */
  public void changerMotDePasse(String empreinte, LocalDateTime maintenant) {
    this.motDePasseHache = Objects.requireNonNull(empreinte, "empreinte");
    this.doitChangerMotDePasse = false;
    this.motDePasseModifieLe = maintenant;
  }

  /** Oblige le compte à changer son mot de passe à la prochaine connexion. */
  public void imposerChangementMotDePasse() {
    this.doitChangerMotDePasse = true;
  }

  /** Note la date d'une connexion réussie. */
  public void enregistrerConnexion(LocalDateTime maintenant) {
    this.derniereConnexion = maintenant;
  }

  // --- Activité du compte ---

  /** Désactive le compte (CU12). Le service révoque ses sessions. */
  public void desactiver() {
    this.actif = false;
  }

  /** Réactive le compte (CU12). */
  public void reactiver() {
    this.actif = true;
  }

  /** Indique si le compte est celui d'un administrateur de la plateforme (sans école). */
  public boolean estAdministrateurPlateforme() {
    return ecoleId == null;
  }

  // --- Double authentification ---

  /** Indique si une application d'authentification est enregistrée. */
  public boolean aSecretTotp() {
    return secretTotpChiffre != null;
  }

  /** Range le secret d'un enrôlement ou d'un changement d'application, déjà chiffré. */
  public void preparerSecretTotp(String secretChiffre) {
    this.secretTotpEnAttenteChiffre = Objects.requireNonNull(secretChiffre, "secretChiffre");
  }

  /**
   * Remplace le secret par celui en attente, après un code valide de la nouvelle application.
   *
   * @throws IllegalStateException s'il n'y a pas de secret en attente
   */
  public void confirmerSecretTotp(LocalDateTime maintenant) {
    if (secretTotpEnAttenteChiffre == null) {
      throw new IllegalStateException("Aucun secret TOTP en attente de confirmation");
    }
    this.secretTotpChiffre = secretTotpEnAttenteChiffre;
    this.secretTotpEnAttenteChiffre = null;
    this.totpEnregistreLe = maintenant;
  }

  /** Efface le secret TOTP (application perdue, CU12) : un nouvel enrôlement suivra. */
  public void reinitialiserDoubleAuthentification() {
    this.secretTotpChiffre = null;
    this.secretTotpEnAttenteChiffre = null;
    this.totpEnregistreLe = null;
  }

  // --- Affectations ---

  /**
   * Attribue un rôle sur un périmètre et une période (CU12). Le service vérifie, par M3, que le
   * cycle ou le niveau appartient à l'école.
   */
  public AffectationRole affecter(Role role, TypePerimetre typePerimetre, Long perimetreId,
      LocalDate dateDebut, LocalDate dateFin) {
    Objects.requireNonNull(role, "role");
    if (role.getEcoleId() != null && !role.getEcoleId().equals(ecoleId)) {
      throw new RegleMetierException("ROLE_HORS_ECOLE",
          "Ce rôle appartient à une autre école.");
    }
    if (role.accorde(Permission.ECOLE_GERER) != estAdministrateurPlateforme()) {
      throw new RegleMetierException("ROLE_INCOMPATIBLE", estAdministrateurPlateforme()
          ? "Un administrateur de la plateforme ne reçoit que le rôle de la plateforme."
          : "Le rôle de la plateforme ne s'attribue pas à un compte d'école.");
    }
    AffectationRole affectation =
        new AffectationRole(this, role, typePerimetre, perimetreId, dateDebut, dateFin);
    affectations.add(affectation);
    return affectation;
  }

  /** Retire une affectation (CU12). Le service révoque les sessions du compte. */
  public void retirerAffectation(AffectationRole affectation) {
    affectations.remove(affectation);
  }

  /** Affectations valables le jour donné. */
  public List<AffectationRole> affectationsValides(LocalDate jour) {
    return affectations.stream().filter(a -> a.estValide(jour)).toList();
  }

  private static String obligatoire(String valeur, String code, String message) {
    if (valeur == null || valeur.isBlank()) {
      throw new RegleMetierException(code, message);
    }
    return valeur.strip();
  }

  public String getEmail() {
    return email;
  }

  public String getNom() {
    return nom;
  }

  public String getPrenom() {
    return prenom;
  }

  public String getMotDePasseHache() {
    return motDePasseHache;
  }

  public boolean isActif() {
    return actif;
  }

  public boolean isDoitChangerMotDePasse() {
    return doitChangerMotDePasse;
  }

  public int getNbEchecs() {
    return nbEchecs;
  }

  public LocalDateTime getVerrouilleJusqua() {
    return verrouilleJusqua;
  }

  public LocalDateTime getDerniereConnexion() {
    return derniereConnexion;
  }

  public String getSecretTotpChiffre() {
    return secretTotpChiffre;
  }

  public String getSecretTotpEnAttenteChiffre() {
    return secretTotpEnAttenteChiffre;
  }

  public LocalDateTime getTotpEnregistreLe() {
    return totpEnregistreLe;
  }

  public LocalDateTime getMotDePasseModifieLe() {
    return motDePasseModifieLe;
  }

  public Long getEcoleId() {
    return ecoleId;
  }

  public List<AffectationRole> getAffectations() {
    return Collections.unmodifiableList(affectations);
  }
}
