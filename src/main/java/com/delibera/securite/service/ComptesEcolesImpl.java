package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.AffectationRole;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.StatutRattachement;
import com.delibera.securite.domaine.TypeJeton;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.AffectationRoleRepository;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ComptesEcoles} (CU15). */
@Service
@Transactional(readOnly = true)
class ComptesEcolesImpl implements ComptesEcoles {

  /** Rôle prédéfini du premier administrateur d'une école (V5). */
  static final String ROLE_ADMIN_ECOLE = "ADMIN_ECOLE";
  private static final String ENTITE = "Utilisateur";

  private final UtilisateurRepository utilisateurs;
  private final RoleRepository roles;
  private final AffectationRoleRepository affectations;
  private final SessionUtilisateurRepository sessions;
  private final JetonUtilisateurRepository jetons;
  private final EcoleService ecoles;
  private final EmissionLienActivation liensActivation;
  private final EmissionInvitation invitations;
  private final AuditService audit;
  private final SecuriteProprietes proprietes;
  private final Clock horloge;

  @Autowired
  ComptesEcolesImpl(UtilisateurRepository utilisateurs, RoleRepository roles,
      AffectationRoleRepository affectations, SessionUtilisateurRepository sessions,
      JetonUtilisateurRepository jetons, EcoleService ecoles,
      EmissionLienActivation liensActivation, EmissionInvitation invitations, AuditService audit,
      SecuriteProprietes proprietes) {
    this(new UtilisateurServiceImpl.Depots(utilisateurs, roles, affectations, sessions, jetons),
        ecoles, liensActivation, invitations, audit, proprietes, Clock.systemUTC());
  }

  ComptesEcolesImpl(UtilisateurServiceImpl.Depots depots, EcoleService ecoles,
      EmissionLienActivation liensActivation, EmissionInvitation invitations, AuditService audit,
      SecuriteProprietes proprietes, Clock horloge) {
    this.utilisateurs = depots.utilisateurs();
    this.roles = depots.roles();
    this.affectations = depots.affectations();
    this.sessions = depots.sessions();
    this.jetons = depots.jetons();
    this.ecoles = ecoles;
    this.liensActivation = liensActivation;
    this.invitations = invitations;
    this.audit = audit;
    this.proprietes = proprietes;
    this.horloge = horloge;
  }

  @Override
  @Transactional
  public Long creerAdministrateurInitial(Long ecoleId, String email, String prenom, String nom) {
    return inviterAdministrateur(ecoleId, email, prenom, nom).id();
  }

  @Override
  public void exigerAdresseAdministrateur(String email) {
    utilisateurs.findByEmail(Utilisateur.normaliserEmail(email))
        .filter(Utilisateur::estAdministrateurPlateforme)
        .ifPresent(u -> {
          throw adresseDeLaPlateforme();
        });
  }

  @Override
  public List<AdministrateurEcole> administrateurs(Long ecoleId) {
    LocalDate jour = jour(ecoleId);
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    return utilisateurs.porteursDuRole(ecoleId, ROLE_ADMIN_ECOLE).stream()
        .filter(u -> estAdministrateur(u, ecoleId, jour))
        .map(u -> vue(u, ecoleId, maintenant))
        .toList();
  }

  @Override
  @Transactional
  public AdministrateurEcole inviterAdministrateur(Long ecoleId, String email, String prenom,
      String nom) {
    Utilisateur nouveau = new Utilisateur(email, prenom, nom, ecoleId);
    Optional<Utilisateur> existant = utilisateurs.findByEmail(nouveau.getEmail());
    Utilisateur administrateur = existant.isPresent()
        ? inviter(existant.get(), ecoleId)
        : creer(nouveau, ecoleId);
    return vue(administrateur, ecoleId, LocalDateTime.now(horloge));
  }

  @Override
  @Transactional
  public AdministrateurEcole remplacerAdministrateur(Long ecoleId, Long utilisateurId,
      String email, String prenom, String nom) {
    Utilisateur cible = administrateur(ecoleId, utilisateurId);
    if (estInvite(cible, ecoleId)) {
      cible.retirerDe(ecoleId);
      invitations.revoquer(cible, ecoleId);
      journaliser(ecoleId, "INVITATION_RETIREE", cible, "Administrateur remplacé", null, null);
      return inviterAdministrateur(ecoleId, email, prenom, nom);
    }
    exigerEnAttente(cible, ecoleId);
    if (cible.estPartageHors(ecoleId)) {
      // Changer l'adresse d'un compte partagé donnerait la main sur l'autre école (0044)
      throw new RegleMetierException("COMPTE_PARTAGE", "Ce compte est aussi rattaché à une "
          + "autre école : invitez un autre administrateur.");
    }
    Utilisateur corrige = new Utilisateur(email, prenom, nom, ecoleId);
    Optional<Utilisateur> autre = utilisateurs.findByEmail(corrige.getEmail())
        .filter(u -> !u.getId().equals(cible.getId()));
    if (autre.isPresent()) {
      exigerInvitable(autre.get(), ecoleId);
      supprimer(cible, ecoleId);
      return inviterAdministrateur(ecoleId, email, prenom, nom);
    }
    Map<String, Object> avant = identite(cible);
    cible.modifier(corrige.getEmail(), corrige.getPrenom(), corrige.getNom());
    journaliser(ecoleId, "COMPTE_MODIFIE", cible, "Administrateur en attente corrigé", avant,
        identite(cible));
    liensActivation.emettre(cible); // annule le lien envoyé à l'ancienne adresse
    return vue(cible, ecoleId, LocalDateTime.now(horloge));
  }

  @Override
  @Transactional
  public AdministrateurEcole renvoyerLienAdministrateur(Long ecoleId, Long utilisateurId) {
    Utilisateur cible = administrateur(ecoleId, utilisateurId);
    if (estInvite(cible, ecoleId)) {
      invitations.emettre(cible, ecoleId);
      journaliser(ecoleId, "INVITATION_RENVOYEE", cible, null, null, null);
    } else {
      exigerEnAttente(cible, ecoleId);
      liensActivation.emettre(cible);
      journaliser(ecoleId, "LIEN_ACTIVATION_RENVOYE", cible, null, null, null);
    }
    return vue(cible, ecoleId, LocalDateTime.now(horloge));
  }

  /** Nouveau compte de l'école, avec son lien d'activation. */
  private Utilisateur creer(Utilisateur administrateur, Long ecoleId) {
    utilisateurs.save(administrateur);
    affectations.save(administrateur.affecter(roleAdministrateur(), TypePerimetre.ECOLE, null,
        jour(ecoleId), null));
    journaliser(ecoleId, "COMPTE_CREE", administrateur, "Administrateur de l'école", null,
        identite(administrateur));
    journaliser(ecoleId, "ROLE_AFFECTE", administrateur, ROLE_ADMIN_ECOLE + " sur ECOLE", null,
        null);
    liensActivation.emettre(administrateur);
    return administrateur;
  }

  /** Compte d'une autre école, invité avec le rôle préparé (décision 0044). */
  private Utilisateur inviter(Utilisateur compte, Long ecoleId) {
    exigerInvitable(compte, ecoleId);
    compte.inviter(ecoleId, LocalDateTime.now(horloge));
    utilisateurs.save(compte);
    affectations.save(compte.affecterDans(ecoleId, roleAdministrateur(), TypePerimetre.ECOLE,
        null, jour(ecoleId), null));
    journaliser(ecoleId, "INVITATION_ENVOYEE", compte, "Administrateur de l'école", null, null);
    journaliser(ecoleId, "ROLE_AFFECTE", compte, ROLE_ADMIN_ECOLE + " sur ECOLE", null, null);
    invitations.emettre(compte, ecoleId);
    return compte;
  }

  private static void exigerInvitable(Utilisateur compte, Long ecoleId) {
    if (compte.estAdministrateurPlateforme()) {
      throw adresseDeLaPlateforme();
    }
    if (compte.rattachement(ecoleId).isPresent()) {
      throw new ConflitException("COMPTE_DEJA_DANS_L_ECOLE", "Ce compte est déjà dans l'école : "
          + "son administrateur lui attribue le rôle depuis l'écran Utilisateurs.");
    }
  }

  /**
   * Supprime un compte jamais activé de l'école (décision 0045) : il n'a ni mot de passe ni
   * session, et l'adresse erronée redevient libre.
   */
  private void supprimer(Utilisateur compte, Long ecoleId) {
    journaliser(ecoleId, "COMPTE_SUPPRIME", compte, "Administrateur en attente remplacé",
        identite(compte), null);
    jetons.deleteByUtilisateurId(compte.getId());
    utilisateurs.delete(compte);
    utilisateurs.flush(); // libère l'adresse avant l'invitation qui suit
  }

  private Utilisateur administrateur(Long ecoleId, Long utilisateurId) {
    LocalDate jour = jour(ecoleId);
    return utilisateurs.rattacheParId(utilisateurId, ecoleId)
        .filter(u -> estAdministrateur(u, ecoleId, jour))
        .orElseThrow(() -> new RessourceIntrouvableException("Administrateur de l'école",
            utilisateurId));
  }

  private static void exigerEnAttente(Utilisateur compte, Long ecoleId) {
    if (!enAttente(compte, ecoleId)) {
      throw new ConflitException("ADMINISTRATEUR_DEJA_ACTIF", "Cet administrateur a déjà "
          + "rejoint l'école : c'est elle qui gère désormais son compte.");
    }
  }

  /** N'a pas encore rejoint l'école : invitation non acceptée, ou compte de l'école non activé. */
  private static boolean enAttente(Utilisateur compte, Long ecoleId) {
    return estInvite(compte, ecoleId)
        || ecoleId.equals(compte.getEcoleId()) && compte.estEnAttenteActivation();
  }

  private static boolean estInvite(Utilisateur compte, Long ecoleId) {
    return compte.rattachement(ecoleId)
        .filter(r -> r.getStatut() == StatutRattachement.INVITE).isPresent();
  }

  private static boolean estAdministrateur(Utilisateur compte, Long ecoleId, LocalDate jour) {
    return compte.affectationsValides(jour, ecoleId).stream()
        .anyMatch(a -> a.getRole().getEcoleId() == null
            && ROLE_ADMIN_ECOLE.equals(a.getRole().getCode()));
  }

  private Role roleAdministrateur() {
    return roles.findByCodeAndEcoleIdIsNull(ROLE_ADMIN_ECOLE).orElseThrow(() ->
        new IllegalStateException("Rôle prédéfini " + ROLE_ADMIN_ECOLE + " absent (V5)"));
  }

  private LocalDate jour(Long ecoleId) {
    return FuseauEcole.jour(ecoles, proprietes, ecoleId, horloge.instant());
  }

  /** Le compte appartient à l'école : ses entrées vont au journal de l'école. */
  private void journaliser(Long ecoleId, String action, Utilisateur compte, String resume,
      Map<String, Object> avant, Map<String, Object> apres) {
    ContexteEcole.executerPour(ecoleId, () -> {
      audit.journaliser(action, ENTITE, compte.getId(), null, resume, null, avant, apres);
      return null;
    });
  }

  private static ConflitException adresseDeLaPlateforme() {
    return new ConflitException("EMAIL_DEJA_UTILISE",
        "Cette adresse e-mail est déjà utilisée par un autre compte.");
  }

  @Override
  @Transactional
  public int revoquerSessions(Long ecoleId) {
    List<SessionUtilisateur> ouvertes = sessions.nonRevoqueesDeLEcole(ecoleId);
    ouvertes.forEach(SessionUtilisateur::revoquer);
    jetons.findByUtilisateurEcoleIdAndTypeAndUtiliseFalse(ecoleId, TypeJeton.ETAPE_CONNEXION)
        .forEach(JetonUtilisateur::revoquer);
    return ouvertes.size();
  }

  @Override
  public Map<Long, NombreComptes> comptesParEcole() {
    Map<Long, long[]> compteurs = new HashMap<>();
    for (Object[] ligne : utilisateurs.compterParEcole()) {
      long[] c = compteurs.computeIfAbsent((Long) ligne[0], k -> new long[3]);
      boolean actif = (Boolean) ligne[1];
      boolean active = (Boolean) ligne[2];
      long nombre = ((Number) ligne[3]).longValue();
      c[!actif ? 2 : active ? 0 : 1] += nombre;
    }
    Map<Long, NombreComptes> resultat = new HashMap<>();
    compteurs.forEach((ecole, c) -> resultat.put(ecole, new NombreComptes(c[0], c[1], c[2])));
    return resultat;
  }

  @Override
  public NombreComptes comptes(Long ecoleId) {
    return comptesParEcole().getOrDefault(ecoleId, NombreComptes.AUCUN);
  }

  @Override
  public long nombreComptesActifsEcoleCourante() {
    Long ecoleId = ContexteEcole.ecoleCourante().orElseThrow(() ->
        new AccesRefuseException("Réservé aux comptes d'une école."));
    NombreComptes n = comptes(ecoleId);
    return n.actifs() + n.enAttenteActivation();
  }

  private static AdministrateurEcole vue(Utilisateur u, Long ecoleId, LocalDateTime maintenant) {
    boolean invite = estInvite(u, ecoleId);
    return new AdministrateurEcole(u.getId(), u.getPrenom(), u.getNom(), u.getEmail(),
        statut(u, ecoleId, maintenant),
        invite || u.getDerniereConnexion() == null ? null
            : u.getDerniereConnexion().toInstant(ZoneOffset.UTC),
        !invite && u.aSecretTotp(), enAttente(u, ecoleId));
  }

  private static StatutCompte statut(Utilisateur u, Long ecoleId, LocalDateTime maintenant) {
    if (estInvite(u, ecoleId)) {
      return StatutCompte.INVITATION_ENVOYEE;
    }
    if (!u.estActifDans(ecoleId)) {
      return StatutCompte.DESACTIVE;
    }
    if (u.estEnAttenteActivation()) {
      return StatutCompte.EN_ATTENTE_ACTIVATION;
    }
    return u.estVerrouille(maintenant) ? StatutCompte.VERROUILLE : StatutCompte.ACTIF;
  }

  private static Map<String, Object> identite(Utilisateur u) {
    Map<String, Object> identite = new LinkedHashMap<>();
    identite.put("email", u.getEmail());
    identite.put("prenom", u.getPrenom());
    identite.put("nom", u.getNom());
    identite.put("role", ROLE_ADMIN_ECOLE);
    return identite;
  }
}
