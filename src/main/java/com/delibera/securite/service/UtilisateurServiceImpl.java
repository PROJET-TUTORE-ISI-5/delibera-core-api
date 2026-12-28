package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.AffectationRole;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.Permission;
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
import com.delibera.securite.service.CompteVue.Affectation;
import com.delibera.securite.service.CompteVue.Fiche;
import com.delibera.securite.service.CompteVue.NouvelleAffectation;
import com.delibera.securite.service.CompteVue.Resume;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link UtilisateurService} (CU12). */
@Service
@Transactional(readOnly = true)
class UtilisateurServiceImpl implements UtilisateurService {

  private static final String ENTITE = "Utilisateur";

  private final UtilisateurRepository utilisateurs;
  private final RoleRepository roles;
  private final AffectationRoleRepository affectations;
  private final SessionUtilisateurRepository sessions;
  private final JetonUtilisateurRepository jetons;
  private final EcoleService ecoles;
  private final ReferentielService referentiel;
  private final EmissionLienActivation liensActivation;
  private final EmissionInvitation invitations;
  private final AuditService audit;
  private final SecuriteProprietes proprietes;
  private final AppartenanceJury jurys;
  private final Clock horloge;

  /** Dépôts du module dont la gestion des comptes se sert. */
  record Depots(UtilisateurRepository utilisateurs, RoleRepository roles,
      AffectationRoleRepository affectations, SessionUtilisateurRepository sessions,
      JetonUtilisateurRepository jetons) {}

  @Autowired
  UtilisateurServiceImpl(UtilisateurRepository utilisateurs, RoleRepository roles,
      AffectationRoleRepository affectations, SessionUtilisateurRepository sessions,
      JetonUtilisateurRepository jetons, EcoleService ecoles, ReferentielService referentiel,
      EmissionLienActivation liensActivation, EmissionInvitation invitations, AuditService audit,
      SecuriteProprietes proprietes, AppartenanceJury jurys) {
    this(new Depots(utilisateurs, roles, affectations, sessions, jetons), jurys, ecoles,
        referentiel, liensActivation, invitations, audit, proprietes, Clock.systemUTC());
  }

  UtilisateurServiceImpl(Depots depots, AppartenanceJury jurys, EcoleService ecoles,
      ReferentielService referentiel, EmissionLienActivation liensActivation,
      EmissionInvitation invitations, AuditService audit, SecuriteProprietes proprietes,
      Clock horloge) {
    this.utilisateurs = depots.utilisateurs();
    this.roles = depots.roles();
    this.affectations = depots.affectations();
    this.sessions = depots.sessions();
    this.jetons = depots.jetons();
    this.jurys = jurys;
    this.ecoles = ecoles;
    this.referentiel = referentiel;
    this.liensActivation = liensActivation;
    this.invitations = invitations;
    this.audit = audit;
    this.proprietes = proprietes;
    this.horloge = horloge;
  }

  // --- Lecture ---

  @Override
  public Page<Resume> lister(String recherche, StatutCompte statut, Pageable page) {
    Long ecoleId = ecole();
    LocalDate jour = jour(ecoleId);
    LocalDateTime maintenant = maintenant();
    boolean sansTexte = recherche == null || recherche.isBlank();
    String motif = sansTexte ? "%" : "%" + recherche.strip().toLowerCase(Locale.ROOT) + "%";
    Page<Utilisateur> comptes = statut != null
        ? utilisateurs.filtrer(ecoleId, motif, statut.name(), maintenant, page)
        : sansTexte
            ? utilisateurs.rattaches(ecoleId, page)
            : utilisateurs.rechercher(ecoleId, motif, page);
    return comptes.map(u -> new Resume(u.getId(), u.getPrenom(), u.getNom(), u.getEmail(),
        statut(u, maintenant, ecoleId),
        estInvite(u, ecoleId) ? null : instant(u.getDerniereConnexion()),
        u.affectationsValides(jour, ecoleId).stream()
            .map(a -> a.getRole().getLibelle())
            .distinct()
            .sorted()
            .toList(),
        u.estPartageHors(ecoleId)));
  }

  @Override
  public Fiche fiche(Long utilisateurId) {
    return fiche(compte(utilisateurId));
  }

  // --- Création et identité ---

  @Override
  @Transactional
  public Fiche creer(String email, String prenom, String nom,
      List<NouvelleAffectation> nouvelles) {
    Long ecoleId = ecole();
    Utilisateur utilisateur = new Utilisateur(email, prenom, nom, ecoleId);
    Optional<Utilisateur> existant = utilisateurs.findByEmail(utilisateur.getEmail());
    if (existant.isPresent() && !existant.get().estAdministrateurPlateforme()
        && existant.get().rattachement(ecoleId).isEmpty()) {
      return inviter(existant.get(), ecoleId, nouvelles);
    }
    exigerEmailLibre(utilisateur.getEmail(), null);
    utilisateurs.save(utilisateur);
    journaliser("COMPTE_CREE", utilisateur, null, identite(utilisateur));
    if (nouvelles != null) {
      nouvelles.forEach(nouvelle -> affecter(utilisateur, nouvelle));
    }
    liensActivation.emettre(utilisateur);
    return fiche(utilisateur);
  }

  /**
   * Invite un compte d'une autre école au lieu d'en créer un (décision 0044) : son identité ne
   * change pas, ses rôles dans l'école peuvent être préparés, et l'école ne lui est accessible
   * qu'après acceptation.
   */
  private Fiche inviter(Utilisateur utilisateur, Long ecoleId,
      List<NouvelleAffectation> nouvelles) {
    utilisateur.inviter(ecoleId, maintenant());
    utilisateurs.save(utilisateur);
    journaliser("INVITATION_ENVOYEE", utilisateur, null);
    if (nouvelles != null) {
      nouvelles.forEach(nouvelle -> affecter(utilisateur, nouvelle));
    }
    invitations.emettre(utilisateur, ecoleId);
    return fiche(utilisateur);
  }

  @Override
  @Transactional
  public void retirerDeLEcole(Long utilisateurId) {
    Utilisateur utilisateur = compte(utilisateurId);
    Long ecole = ecole();
    boolean invite = utilisateur.rattachement(ecole)
        .filter(r -> r.getStatut() == StatutRattachement.INVITE).isPresent();
    utilisateur.retirerDe(ecole);
    invitations.revoquer(utilisateur, ecole);
    int fermees = revoquerSessionsDans(utilisateur, ecole);
    journaliser(invite ? "INVITATION_RETIREE" : "COMPTE_RETIRE", utilisateur,
        fermees + " session(s) fermée(s)");
  }

  /** Les actions sur un compte invité attendent son acceptation (décision 0044). */
  private void exigerRattachementAccepte(Utilisateur utilisateur) {
    if (estInvite(utilisateur, ecole())) {
      throw new ConflitException("INVITATION_EN_ATTENTE",
          "Ce compte n'a pas encore accepté l'invitation de l'école.");
    }
  }

  private static boolean estInvite(Utilisateur utilisateur, Long ecole) {
    return utilisateur.rattachement(ecole)
        .filter(r -> r.getStatut() == StatutRattachement.INVITE).isPresent();
  }

  @Override
  @Transactional
  public Fiche modifier(Long utilisateurId, String email, String prenom, String nom) {
    Utilisateur utilisateur = compte(utilisateurId);
    exigerRattachementAccepte(utilisateur);
    if (utilisateur.estPartageHors(ecole())) {
      // Changer l'e-mail d'un compte partagé donnerait la main sur les autres écoles (0044)
      throw new RegleMetierException("COMPTE_PARTAGE", "Ce compte est aussi rattaché à une "
          + "autre école : la personne modifie elle-même son identité.");
    }
    Map<String, Object> avant = identite(utilisateur);
    String nouvelEmail =
        email == null ? utilisateur.getEmail() : Utilisateur.normaliserEmail(email);
    exigerEmailLibre(nouvelEmail, utilisateur.getId());
    utilisateur.modifier(nouvelEmail, prenom == null ? utilisateur.getPrenom() : prenom,
        nom == null ? utilisateur.getNom() : nom);
    Map<String, Object> apres = identite(utilisateur);
    if (!avant.equals(apres)) {
      journaliser("COMPTE_MODIFIE", utilisateur, avant, apres);
    }
    return fiche(utilisateur);
  }

  // --- État du compte ---

  @Override
  @Transactional
  public Fiche desactiver(Long utilisateurId) {
    Utilisateur utilisateur = compte(utilisateurId);
    exigerRattachementAccepte(utilisateur);
    Long ecole = ecole();
    if (utilisateur.estActifDans(ecole)) {
      utilisateur.desactiverDans(ecole);
      int fermees = revoquerSessionsDans(utilisateur, ecole);
      jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateur.getId(),
          TypeJeton.ETAPE_CONNEXION).forEach(JetonUtilisateur::revoquer);
      journaliser("COMPTE_DESACTIVE", utilisateur, fermees + " session(s) fermée(s)");
    }
    return fiche(utilisateur);
  }

  @Override
  @Transactional
  public Fiche reactiver(Long utilisateurId) {
    Utilisateur utilisateur = compte(utilisateurId);
    exigerRattachementAccepte(utilisateur);
    Long ecole = ecole();
    if (!utilisateur.estActifDans(ecole)) {
      utilisateur.reactiverDans(ecole);
      journaliser("COMPTE_REACTIVE", utilisateur, null);
    }
    return fiche(utilisateur);
  }

  @Override
  @Transactional
  public Fiche deverrouiller(Long utilisateurId) {
    Utilisateur utilisateur = compte(utilisateurId);
    exigerRattachementAccepte(utilisateur);
    if (!utilisateur.estVerrouille(maintenant())) {
      throw new ConflitException("COMPTE_NON_VERROUILLE", "Ce compte n'est pas verrouillé.");
    }
    utilisateur.deverrouiller();
    journaliser("COMPTE_DEVERROUILLE", utilisateur, null);
    return fiche(utilisateur);
  }

  @Override
  @Transactional
  public Fiche reinitialiserDoubleAuthentification(Long utilisateurId) {
    Utilisateur utilisateur = compte(utilisateurId);
    exigerRattachementAccepte(utilisateur);
    utilisateur.reinitialiserDoubleAuthentification();
    int fermees = revoquerSessions(utilisateur);
    journaliser("DOUBLE_AUTHENTIFICATION_REINITIALISEE", utilisateur,
        fermees + " session(s) fermée(s)");
    return fiche(utilisateur);
  }

  @Override
  @Transactional
  public void renvoyerLienActivation(Long utilisateurId) {
    Utilisateur utilisateur = compte(utilisateurId);
    if (estInvite(utilisateur, ecole())) {
      invitations.emettre(utilisateur, ecole());
      journaliser("INVITATION_RENVOYEE", utilisateur, null);
      return;
    }
    if (!utilisateur.estEnAttenteActivation()) {
      throw new ConflitException("COMPTE_DEJA_ACTIVE", "Ce compte est déjà activé.");
    }
    liensActivation.emettre(utilisateur);
    journaliser("LIEN_ACTIVATION_RENVOYE", utilisateur, null);
  }

  // --- Affectations ---

  @Override
  @Transactional
  public Affectation affecterRole(Long utilisateurId, NouvelleAffectation nouvelle) {
    Utilisateur utilisateur = compte(utilisateurId);
    AffectationRole affectation = affecter(utilisateur, nouvelle);
    return affectation(affectation, ecoles.infos(ecole()), jour(ecole()));
  }

  @Override
  @Transactional
  public void retirerAffectation(Long utilisateurId, Long affectationId) {
    Utilisateur utilisateur = compte(utilisateurId);
    Long ecole = ecole();
    AffectationRole affectation = utilisateur.getAffectations().stream()
        .filter(a -> a.vautDans(ecole) && a.getId().equals(affectationId))
        .findFirst()
        .orElseThrow(() -> new RessourceIntrouvableException("Affectation", affectationId));
    Map<String, Object> avant = etat(affectation);
    utilisateur.retirerAffectation(affectation);
    int fermees = revoquerSessionsDans(utilisateur, ecole);
    audit.journaliser("ROLE_RETIRE", ENTITE, utilisateur.getId(), null,
        affectation.getRole().getCode() + " retiré ; " + fermees + " session(s) fermée(s)",
        null, avant, null);
  }

  /** Vérifie le rôle et le périmètre, puis crée l'affectation (CU12, décision 0002). */
  private AffectationRole affecter(Utilisateur utilisateur, NouvelleAffectation nouvelle) {
    if (nouvelle == null || nouvelle.roleId() == null) {
      throw new RegleMetierException("ROLE_OBLIGATOIRE", "Choisissez le rôle à attribuer.");
    }
    Long ecole = ecole();
    Role role = roles.visibleParId(nouvelle.roleId(), ecole)
        .filter(r -> !r.accorde(Permission.ECOLE_GERER))
        .orElseThrow(() -> new RessourceIntrouvableException("Rôle", nouvelle.roleId()));
    exigerPerimetreDeLEcole(nouvelle.typePerimetre(), nouvelle.perimetreId());
    AffectationRole affectation = utilisateur.affecterDans(ecole, role, nouvelle.typePerimetre(),
        nouvelle.perimetreId(), nouvelle.dateDebut(), nouvelle.dateFin());
    affectations.save(affectation);
    audit.journaliser("ROLE_AFFECTE", ENTITE, utilisateur.getId(), null,
        role.getCode() + " sur " + nouvelle.typePerimetre()
            + (nouvelle.perimetreId() == null ? "" : " " + nouvelle.perimetreId()),
        null, null, etat(affectation));
    return affectation;
  }

  /** Le cycle ou le niveau visé existe dans l'école courante (filtre d'isolation de M3). */
  private void exigerPerimetreDeLEcole(TypePerimetre type, Long perimetreId) {
    if (type == null || perimetreId == null || type == TypePerimetre.ECOLE) {
      return; // La cohérence type / identifiant est vérifiée par AffectationRole.
    }
    boolean existe = type == TypePerimetre.CYCLE
        ? referentiel.cycle(perimetreId).isPresent()
        : referentiel.niveau(perimetreId).isPresent();
    if (!existe) {
      throw new RegleMetierException("PERIMETRE_INTROUVABLE",
          "Le " + (type == TypePerimetre.CYCLE ? "cycle" : "niveau") + " " + perimetreId
              + " n'existe pas dans votre école.");
    }
  }

  // --- Outils ---

  /** École de l'administrateur connecté ; un compte sans école ne gère pas de comptes. */
  private static Long ecole() {
    return ContexteEcole.ecoleCourante().orElseThrow(() ->
        new AccesRefuseException("Les comptes se gèrent depuis un compte d'école."));
  }

  /** Compte de l'école de l'administrateur ; 404 pour un compte d'une autre école. */
  private Utilisateur compte(Long utilisateurId) {
    return utilisateurs.rattacheParId(utilisateurId, ecole())
        .orElseThrow(() -> new RessourceIntrouvableException("Utilisateur", utilisateurId));
  }

  private void exigerEmailLibre(String email, Long sauf) {
    utilisateurs.findByEmail(email)
        .filter(existant -> !existant.getId().equals(sauf))
        .ifPresent(existant -> {
          throw new ConflitException("EMAIL_DEJA_UTILISE",
              "Cette adresse e-mail est déjà utilisée par un autre compte.");
        });
  }

  /** Révoque les sessions ouvertes sur une école seulement (décision 0044). */
  private int revoquerSessionsDans(Utilisateur utilisateur, Long ecole) {
    List<SessionUtilisateur> ouvertes =
        sessions.findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(
            utilisateur.getId()).stream()
            .filter(s -> ecole.equals(s.getEcoleId()))
            .toList();
    ouvertes.forEach(SessionUtilisateur::revoquer);
    return ouvertes.size();
  }

  /** Révoque les sessions ouvertes et les jetons d'étape du compte (effet immédiat). */
  private int revoquerSessions(Utilisateur utilisateur) {
    List<SessionUtilisateur> ouvertes =
        sessions.findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(
            utilisateur.getId());
    ouvertes.forEach(SessionUtilisateur::revoquer);
    jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateur.getId(),
        TypeJeton.ETAPE_CONNEXION).forEach(JetonUtilisateur::revoquer);
    return ouvertes.size();
  }

  private Fiche fiche(Utilisateur utilisateur) {
    LocalDateTime maintenant = maintenant();
    Long ecoleId = ecole();
    Optional<InfosEcole> ecole = ecoles.infos(ecoleId);
    LocalDate jour = jour(ecoleId);
    int sessionsOuvertes = (int) sessions
        .findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(utilisateur.getId())
        .stream()
        .filter(s -> s.estActive(maintenant, proprietes.inactiviteMax(),
            proprietes.dureeMaxSession()))
        .count();
    // Seules les affectations de cette école (décision 0044)
    List<Affectation> liste = utilisateur.getAffectations().stream()
        .filter(a -> a.vautDans(ecoleId))
        .sorted(Comparator.comparing(AffectationRole::getDateDebut).reversed())
        .map(a -> affectation(a, ecole, jour))
        .toList();
    if (estInvite(utilisateur, ecoleId)) {
      // Invité : l'école ne voit que son nom, son e-mail et les rôles préparés (décision 0044)
      return new Fiche(utilisateur.getId(), utilisateur.getPrenom(), utilisateur.getNom(),
          utilisateur.getEmail(), StatutCompte.INVITATION_ENVOYEE, null, null, 0, null, 0,
          ecole.map(InfosEcole::doubleAuthentification).orElse(false), null, liste, List.of(),
          true);
    }
    return new Fiche(utilisateur.getId(), utilisateur.getPrenom(), utilisateur.getNom(),
        utilisateur.getEmail(), statut(utilisateur, maintenant, ecoleId),
        instant(utilisateur.getCreeLe()), instant(utilisateur.getDerniereConnexion()),
        utilisateur.getNbEchecs(),
        utilisateur.estVerrouille(maintenant) ? instant(utilisateur.getVerrouilleJusqua()) : null,
        sessionsOuvertes, ecole.map(InfosEcole::doubleAuthentification).orElse(false),
        instant(utilisateur.getTotpEnregistreLe()), liste,
        jurys.designations(utilisateur.getId()), utilisateur.estPartageHors(ecoleId));
  }

  private Affectation affectation(AffectationRole a, Optional<InfosEcole> ecole,
      LocalDate jour) {
    return new Affectation(a.getId(), a.getRole().getId(), a.getRole().getCode(),
        a.getRole().getLibelle(), a.getTypePerimetre(), a.getPerimetreId(),
        LibellesPerimetres.libelle(referentiel, a, ecole), a.getDateDebut(), a.getDateFin(),
        a.estValide(jour));
  }

  /** État du compte dans l'école : désactivé s'il l'est dans cette école (décision 0044). */
  private static StatutCompte statut(Utilisateur utilisateur, LocalDateTime maintenant,
      Long ecole) {
    if (estInvite(utilisateur, ecole)) {
      return StatutCompte.INVITATION_ENVOYEE;
    }
    if (!utilisateur.estActifDans(ecole)) {
      return StatutCompte.DESACTIVE;
    }
    if (utilisateur.estEnAttenteActivation()) {
      return StatutCompte.EN_ATTENTE_ACTIVATION;
    }
    return utilisateur.estVerrouille(maintenant) ? StatutCompte.VERROUILLE : StatutCompte.ACTIF;
  }

  private void journaliser(String action, Utilisateur utilisateur, String resume) {
    audit.journaliser(action, ENTITE, utilisateur.getId(), null, resume, null, null, null);
  }

  private void journaliser(String action, Utilisateur utilisateur, Map<String, Object> avant,
      Map<String, Object> apres) {
    audit.journaliser(action, ENTITE, utilisateur.getId(), null, null, null, avant, apres);
  }

  private static Map<String, Object> identite(Utilisateur utilisateur) {
    Map<String, Object> identite = new LinkedHashMap<>();
    identite.put("email", utilisateur.getEmail());
    identite.put("prenom", utilisateur.getPrenom());
    identite.put("nom", utilisateur.getNom());
    return identite;
  }

  private static Map<String, Object> etat(AffectationRole affectation) {
    Map<String, Object> etat = new LinkedHashMap<>();
    etat.put("role", affectation.getRole().getCode());
    etat.put("typePerimetre", affectation.getTypePerimetre());
    etat.put("perimetreId", affectation.getPerimetreId());
    etat.put("dateDebut", affectation.getDateDebut());
    etat.put("dateFin", affectation.getDateFin());
    return etat;
  }

  private LocalDate jour(Long ecoleId) {
    return FuseauEcole.jour(ecoles, proprietes, ecoleId, horloge.instant());
  }

  private LocalDateTime maintenant() {
    return LocalDateTime.now(horloge);
  }

  private static Instant instant(LocalDateTime utc) {
    return utc == null ? null : utc.toInstant(ZoneOffset.UTC);
  }
}
