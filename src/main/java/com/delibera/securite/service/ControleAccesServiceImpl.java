package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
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
  private final Clock horloge;

  @Autowired
  ControleAccesServiceImpl(UtilisateurRepository utilisateurs, EcoleService ecoles,
      AuditService audit, SecuriteProprietes proprietes) {
    this(utilisateurs, ecoles, audit, proprietes, Clock.systemUTC());
  }

  ControleAccesServiceImpl(UtilisateurRepository utilisateurs, EcoleService ecoles,
      AuditService audit, SecuriteProprietes proprietes, Clock horloge) {
    this.utilisateurs = utilisateurs;
    this.ecoles = ecoles;
    this.audit = audit;
    this.proprietes = proprietes;
    this.horloge = horloge;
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

  /** École de l'utilisateur pour une cible sans école. */
  private static Cible completer(Cible cible, Utilisateur utilisateur) {
    return cible == null ? Cible.ecole(utilisateur.getEcoleId())
        : cible.ecoleId() == null ? new Cible(utilisateur.getEcoleId(), cible.cycleId(),
            cible.niveauId(), cible.deliberationId())
        : cible;
  }

  private boolean autorise(Utilisateur utilisateur, String permission, Cible cible) {
    if (utilisateur.estAdministrateurPlateforme()) {
      // La plateforme ne voit aucune donnée académique (BNF13) : elle gère les écoles et consulte
      // le journal de la plateforme, jamais une cible qui appartient à une école.
      if (!Permission.ECOLE_GERER.equals(permission)
          && !(Permission.AUDIT_CONSULTER.equals(permission) && cible.ecoleId() == null)) {
        return false;
      }
    } else if (!utilisateur.getEcoleId().equals(cible.ecoleId())) {
      return false; // Isolation des écoles (BNF12).
    }
    LocalDate jour = FuseauEcole.jour(ecoles, proprietes, utilisateur.getEcoleId(),
        horloge.instant());
    for (AffectationRole affectation : utilisateur.affectationsValides(jour)) {
      if (affectation.getRole().accorde(permission) && affectation.couvre(cible)) {
        return true;
      }
    }
    // Qualité de membre ou de président du jury (permissionsJury) : avec le module M7.
    return false;
  }

  private void refuser(Utilisateur utilisateur, String permission, Cible cible) {
    audit.journaliserHorsTransaction("REFUS_ACCES", "Utilisateur", utilisateur.getId(),
        cible.deliberationId(), "Permission " + permission + " refusée sur " + decrire(cible),
        null, null, null);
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
