package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.AffectationRole;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.domaine.Permission;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.UtilisateurRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ControleAccesService} (algorithme A8). */
@Service
@Transactional(readOnly = true)
class ControleAccesServiceImpl implements ControleAccesService {

  private final UtilisateurRepository utilisateurs;
  private final EcoleService ecoles;
  private final AuditService audit;
  private final SecuriteProprietes proprietes;
  private static final Logger LOG = LoggerFactory.getLogger(ControleAccesServiceImpl.class);

  private final Clock horloge;
  private final AppartenanceJury jurys;

  @Autowired
  ControleAccesServiceImpl(UtilisateurRepository utilisateurs, EcoleService ecoles,
      AuditService audit, SecuriteProprietes proprietes, AppartenanceJury jurys) {
    this(utilisateurs, ecoles, audit, proprietes, Clock.systemUTC(), jurys);
  }

  /** Sans jury (tests des rôles et des périmètres). */
  ControleAccesServiceImpl(UtilisateurRepository utilisateurs, EcoleService ecoles,
      AuditService audit, SecuriteProprietes proprietes, Clock horloge) {
    this(utilisateurs, ecoles, audit, proprietes, horloge, (u, d) -> Optional.empty());
  }

  ControleAccesServiceImpl(UtilisateurRepository utilisateurs, EcoleService ecoles,
      AuditService audit, SecuriteProprietes proprietes, Clock horloge,
      AppartenanceJury jurys) {
    this.utilisateurs = utilisateurs;
    this.ecoles = ecoles;
    this.audit = audit;
    this.proprietes = proprietes;
    this.horloge = horloge;
    this.jurys = jurys;
  }

  @Override
  public void verifier(String permission, Cible cible) {
    Objects.requireNonNull(permission, "permission");
    Utilisateur utilisateur = utilisateurConnecte()
        .orElseThrow(() -> new AccesRefuseException("Aucun utilisateur connecté."));
    Cible visee = completer(cible, utilisateur);
    if (!autorise(utilisateur, permission, visee)) {
      refuser(utilisateur, permission, visee);
    }
  }

  @Override
  public boolean estAutorise(String permission, Cible cible) {
    Objects.requireNonNull(permission, "permission");
    return utilisateurConnecte()
        .map(u -> autorise(u, permission, completer(cible, u)))
        .orElse(false);
  }

  @Override
  public java.util.List<Long> titulaires(String permission, Cible cible) {
    Objects.requireNonNull(permission, "permission");
    Long ecole = Objects.requireNonNull(cible.ecoleId(), "ecoleId");
    LocalDate jour = FuseauEcole.jour(ecoles, proprietes, ecole, horloge.instant());
    return utilisateurs.rattachesParNom(ecole).stream()
        .filter(u -> u.isActif() && u.peutTravaillerDans(ecole))
        .filter(u -> u.affectationsValides(jour, ecole).stream()
            .anyMatch(a -> a.getRole().accorde(permission) && a.couvre(cible)))
        .map(Utilisateur::getId)
        .toList();
  }

  /** École active pour une cible sans école. */
  private static Cible completer(Cible cible, Utilisateur utilisateur) {
    Long ecole = ecoleActive(utilisateur);
    return cible == null ? Cible.ecole(ecole)
        : cible.ecoleId() == null ? new Cible(ecole, cible.cycleId(),
            cible.niveauId(), cible.deliberationId())
        : cible;
  }

  /**
   * École active de la requête, portée par le jeton (décision 0044) ; à défaut, l'école d'origine.
   * Nulle pour l'administrateur de la plateforme.
   */
  private static Long ecoleActive(Utilisateur utilisateur) {
    if (utilisateur.estAdministrateurPlateforme()) {
      return null;
    }
    return ContexteEcole.ecoleCourante()
        .filter(e -> e != ContexteEcole.AUCUNE_ECOLE)
        .orElse(utilisateur.getEcoleId());
  }

  private boolean autorise(Utilisateur utilisateur, String permission, Cible cible) {
    if (utilisateur.estAdministrateurPlateforme()) {
      // La plateforme ne voit aucune donnée académique (BNF13) : elle gère les écoles et consulte
      // le journal de la plateforme, jamais une cible qui appartient à une école.
      if (!Permission.ECOLE_GERER.equals(permission)
          && !(Permission.AUDIT_CONSULTER.equals(permission) && cible.ecoleId() == null)) {
        return false;
      }
    } else if (!Objects.equals(ecoleActive(utilisateur), cible.ecoleId())
        || !utilisateur.peutTravaillerDans(cible.ecoleId())) {
      return false; // Isolation des écoles (BNF12), école active seulement (0044).
    }
    Long ecole = ecoleActive(utilisateur);
    LocalDate jour = FuseauEcole.jour(ecoles, proprietes, ecole, horloge.instant());
    for (AffectationRole affectation : utilisateur.affectationsValides(jour, ecole)) {
      if (affectation.getRole().accorde(permission) && affectation.couvre(cible)) {
        return true;
      }
    }
    // Qualité de membre ou de président du jury de cette délibération (permissionsJury)
    return cible.deliberationId() != null
        && jurys.qualite(utilisateur.getId(), cible.deliberationId())
            .filter(q -> q.accorde(permission))
            .isPresent();
  }

  private void refuser(Utilisateur utilisateur, String permission, Cible cible) {
    try {
      audit.journaliserHorsTransaction("REFUS_ACCES", "Utilisateur", utilisateur.getId(),
          cible.deliberationId(), "Permission " + permission + " refusée sur " + decrire(cible),
          null, null, null);
    } catch (RuntimeException panneDuJournal) {
      // Comme JournalRefusAcces : une panne du journal ne transforme pas un refus en erreur 500
      LOG.error("Refus d'accès de l'utilisateur {} non journalisé ({} sur {})",
          utilisateur.getId(), permission, decrire(cible), panneDuJournal);
    }
    throw new AccesRefuseException(
        "Vous n'avez pas la permission d'effectuer cette action sur cet objet.");
  }

  private static String decrire(Cible cible) {
    StringBuilder texte = new StringBuilder("école ").append(cible.ecoleId());
    if (cible.cycleId() != null) {
      texte.append(", cycle ").append(cible.cycleId());
    }
    if (cible.niveauId() != null) {
      texte.append(", niveau ").append(cible.niveauId());
    }
    if (cible.deliberationId() != null) {
      texte.append(", délibération ").append(cible.deliberationId());
    }
    return texte.toString();
  }

  private Optional<Utilisateur> utilisateurConnecte() {
    Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
    if (authentification == null) {
      return Optional.empty();
    }
    try {
      return utilisateurs.findById(Long.valueOf(authentification.getName()));
    } catch (NumberFormatException pasUnCompte) {
      return Optional.empty();
    }
  }
}
