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
import java.util.Optional;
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

  /**
   * École d'origine, qui a créé le compte ; nulle pour l'administrateur de la plateforme. Elle ne
   * limite plus l'accès : ce sont les rattachements (décision 0044). Filtrée explicitement.
   */
  @Column(name = "ecole_id", updatable = false)
  private Long ecoleId;

  /** Dernière école utilisée, où s'ouvre la prochaine session (décision 0044). */
  @Column(name = "derniere_ecole_id")
  private Long derniereEcoleId;

  @OneToMany(mappedBy = "utilisateur", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<AffectationRole> affectations = new ArrayList<>();

  @OneToMany(mappedBy = "utilisateur", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<RattachementEcole> rattachements = new ArrayList<>();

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
    this.derniereEcoleId = ecoleId;
    this.actif = true;
    if (ecoleId != null) {
      rattachements.add(new RattachementEcole(this, ecoleId, StatutRattachement.ACTIF, null));
    }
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
    rattachement(ecoleId).ifPresent(r -> r.activer(false));
  }

  /** Réactive le compte (CU12). */
  public void reactiver() {
    this.actif = true;
    rattachement(ecoleId).ifPresent(r -> r.activer(true));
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
    return affecterDans(ecoleId, role, typePerimetre, perimetreId, dateDebut, dateFin);
  }

  /**
   * Attribue un rôle valable dans une école où le compte est rattaché, même sur invitation
   * (décision 0044). Le service vérifie le périmètre par M3.
   */
  public AffectationRole affecterDans(Long ecole, Role role, TypePerimetre typePerimetre,
      Long perimetreId, LocalDate dateDebut, LocalDate dateFin) {
    Objects.requireNonNull(role, "role");
    if (ecole != null && rattachement(ecole).isEmpty()
        || role.getEcoleId() != null && !role.getEcoleId().equals(ecole)) {
      throw new RegleMetierException("ROLE_HORS_ECOLE",
          "Ce rôle appartient à une autre école.");
    }
    if (role.accorde(Permission.ECOLE_GERER) != estAdministrateurPlateforme()) {
      throw new RegleMetierException("ROLE_INCOMPATIBLE", estAdministrateurPlateforme()
          ? "Un administrateur de la plateforme ne reçoit que le rôle de la plateforme."
          : "Le rôle de la plateforme ne s'attribue pas à un compte d'école.");
    }
    AffectationRole affectation =
        new AffectationRole(this, role, ecole, typePerimetre, perimetreId, dateDebut, dateFin);
    affectations.add(affectation);
    return affectation;
  }

  /** Retire une affectation (CU12). Le service révoque les sessions du compte. */
  public void retirerAffectation(AffectationRole affectation) {
    affectations.remove(affectation);
  }

  /** Affectations valables le jour donné, dans l'école d'origine. */
  public List<AffectationRole> affectationsValides(LocalDate jour) {
    return affectationsValides(jour, ecoleId);
  }

  /** Affectations valables le jour donné dans une école (décision 0044). */
  public List<AffectationRole> affectationsValides(LocalDate jour, Long ecole) {
    return affectations.stream().filter(a -> a.vautDans(ecole) && a.estValide(jour)).toList();
  }

  // --- Rattachements (décision 0044) ---

  /** Rattachement à une école, quel que soit son état. */
  public Optional<RattachementEcole> rattachement(Long ecole) {
    return ecole == null ? Optional.empty()
        : rattachements.stream().filter(r -> r.getEcoleId().equals(ecole)).findFirst();
  }

  /**
   * Invite le compte dans une autre école (décision 0044) : l'école n'est pas accessible tant que
   * l'invitation n'est pas acceptée.
   *
   * @throws RegleMetierException {@code DEJA_RATTACHE} si le compte est déjà rattaché à l'école
   */
  public RattachementEcole inviter(Long ecole, LocalDateTime maintenant) {
    Objects.requireNonNull(ecole, "ecole");
    if (estAdministrateurPlateforme()) {
      throw new RegleMetierException("ROLE_INCOMPATIBLE",
          "Un administrateur de la plateforme ne se rattache à aucune école.");
    }
    if (rattachement(ecole).isPresent()) {
      throw new RegleMetierException("DEJA_RATTACHE", "Ce compte est déjà rattaché à l'école.");
    }
    RattachementEcole invitation =
        new RattachementEcole(this, ecole, StatutRattachement.INVITE, maintenant);
    rattachements.add(invitation);
    return invitation;
  }

  /**
   * Accepte l'invitation d'une école (décision 0044).
   *
   * @throws RegleMetierException {@code INVITATION_INTROUVABLE} sans invitation en attente
   */
  public void accepterInvitation(Long ecole, LocalDateTime maintenant) {
    rattachement(ecole)
        .filter(r -> r.getStatut() == StatutRattachement.INVITE)
        .orElseThrow(() -> new RegleMetierException("INVITATION_INTROUVABLE",
            "Aucune invitation de cette école n'est en attente."))
        .accepter(maintenant);
  }

  /**
   * Désactive le compte dans une école seulement (décision 0044). Le compte reste actif tant
   * qu'un autre de ses rattachements l'est.
   */
  public void desactiverDans(Long ecole) {
    rattachement(ecole).ifPresent(r -> r.activer(false));
    this.actif = rattachements.stream().anyMatch(RattachementEcole::isActif);
  }

  /** Réactive le compte dans une école (décision 0044). */
  public void reactiverDans(Long ecole) {
    rattachement(ecole).ifPresent(r -> {
      r.activer(true);
      this.actif = true;
    });
  }

  /** Indique si le compte est actif dans l'école (compte et rattachement actifs). */
  public boolean estActifDans(Long ecole) {
    return actif && rattachement(ecole).filter(RattachementEcole::isActif).isPresent();
  }

  /** Indique si le compte est rattaché à une autre école que celle-ci, même sur invitation. */
  public boolean estPartageHors(Long ecole) {
    return rattachements.stream().anyMatch(r -> !r.getEcoleId().equals(ecole));
  }

  /**
   * Retient l'école où travaille la session (décision 0044) : la prochaine connexion s'y ouvrira.
   *
   * @throws RegleMetierException {@code ECOLE_INACCESSIBLE} si l'école n'est pas accessible
   */
  public void choisirEcole(Long ecole) {
    if (!peutTravaillerDans(ecole)) {
      throw new RegleMetierException("ECOLE_INACCESSIBLE",
          "Ce compte n'a pas accès à cette école.");
    }
    this.derniereEcoleId = ecole;
  }

  /**
   * Retire le compte d'une école : son rattachement et ses rôles dans cette école (décision 0044).
   * Le compte et ses autres écoles ne changent pas.
   *
   * @throws RegleMetierException {@code DERNIER_RATTACHEMENT} si c'est sa seule école : il se
   *     désactive alors, il ne se retire pas
   */
  public void retirerDe(Long ecole) {
    RattachementEcole rattachement = rattachement(ecole)
        .orElseThrow(() -> new RegleMetierException("RATTACHEMENT_INTROUVABLE",
            "Ce compte n'est pas rattaché à cette école."));
    if (rattachements.size() == 1) {
      throw new RegleMetierException("DERNIER_RATTACHEMENT", "C'est la seule école de ce "
          + "compte : désactivez-le au lieu de le retirer.");
    }
    rattachements.remove(rattachement);
    affectations.removeIf(a -> a.vautDans(ecole));
    if (ecole.equals(derniereEcoleId)) {
      derniereEcoleId = rattachements.stream().filter(RattachementEcole::estUtilisable)
          .map(RattachementEcole::getEcoleId).findFirst().orElse(null);
    }
  }

  /** Indique si l'école est accessible : rattachement accepté et actif. */
  public boolean peutTravaillerDans(Long ecole) {
    return rattachement(ecole).filter(RattachementEcole::estUtilisable).isPresent();
  }

  public List<RattachementEcole> getRattachements() {
    return Collections.unmodifiableList(rattachements);
  }

  public Long getDerniereEcoleId() {
    return derniereEcoleId;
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
