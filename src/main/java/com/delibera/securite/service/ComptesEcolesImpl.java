package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.AffectationRole;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.SessionUtilisateur;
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
  private final AuditService audit;
  private final SecuriteProprietes proprietes;
  private final Clock horloge;

  @Autowired
  ComptesEcolesImpl(UtilisateurRepository utilisateurs, RoleRepository roles,
      AffectationRoleRepository affectations, SessionUtilisateurRepository sessions,
      JetonUtilisateurRepository jetons, EcoleService ecoles,
      EmissionLienActivation liensActivation, AuditService audit,
      SecuriteProprietes proprietes) {
    this(new UtilisateurServiceImpl.Depots(utilisateurs, roles, affectations, sessions, jetons),
        ecoles, liensActivation, audit, proprietes, Clock.systemUTC());
  }

  ComptesEcolesImpl(UtilisateurServiceImpl.Depots depots, EcoleService ecoles,
      EmissionLienActivation liensActivation, AuditService audit,
      SecuriteProprietes proprietes, Clock horloge) {
    this.utilisateurs = depots.utilisateurs();
    this.roles = depots.roles();
    this.affectations = depots.affectations();
    this.sessions = depots.sessions();
    this.jetons = depots.jetons();
    this.ecoles = ecoles;
    this.liensActivation = liensActivation;
    this.audit = audit;
    this.proprietes = proprietes;
    this.horloge = horloge;
  }

  @Override
  @Transactional
  public Long creerAdministrateurInitial(Long ecoleId, String email, String prenom, String nom) {
    Utilisateur administrateur = new Utilisateur(email, prenom, nom, ecoleId);
    exigerAdresseLibre(administrateur.getEmail());
    Role role = roles.findByCodeAndEcoleIdIsNull(ROLE_ADMIN_ECOLE).orElseThrow(() ->
        new IllegalStateException("Rôle prédéfini " + ROLE_ADMIN_ECOLE + " absent (V5)"));
    LocalDate aujourdhui = FuseauEcole.jour(ecoles, proprietes, ecoleId, horloge.instant());
    utilisateurs.save(administrateur);
    AffectationRole affectation =
        administrateur.affecter(role, TypePerimetre.ECOLE, null, aujourdhui, null);
    affectations.save(affectation);
    // Le compte appartient à l'école : ses entrées vont au journal de l'école.
    ContexteEcole.executerPour(ecoleId, () -> {
      audit.journaliser("COMPTE_CREE", ENTITE, administrateur.getId(), null,
          "Administrateur initial de l'école", null, null, identite(administrateur));
      audit.journaliser("ROLE_AFFECTE", ENTITE, administrateur.getId(), null,
          ROLE_ADMIN_ECOLE + " sur ECOLE", null, null, null);
      return null;
    });
    liensActivation.emettre(administrateur);
    return administrateur.getId();
  }

  @Override
  public void exigerAdresseLibre(String email) {
    if (utilisateurs.existsByEmail(Utilisateur.normaliserEmail(email))) {
      throw new ConflitException("EMAIL_DEJA_UTILISE",
          "Cette adresse e-mail est déjà utilisée par un autre compte.");
    }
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

  @Override
  public Optional<AdministrateurInitial> administrateurInitial(Long ecoleId) {
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    return utilisateurs.findFirstByEcoleIdOrderByIdAsc(ecoleId).map(u ->
        new AdministrateurInitial(u.getId(), u.getPrenom(), u.getNom(), u.getEmail(),
            statut(u, maintenant),
            u.getDerniereConnexion() == null ? null
                : u.getDerniereConnexion().toInstant(ZoneOffset.UTC),
            u.aSecretTotp()));
  }

  private static StatutCompte statut(Utilisateur u, LocalDateTime maintenant) {
    if (!u.isActif()) {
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
