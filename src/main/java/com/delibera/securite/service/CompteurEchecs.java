package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.notification.domaine.TypeCourriel;
import com.delibera.notification.service.DemandeCourriel;
import com.delibera.notification.service.NotificationService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.TypeJeton;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Échecs consécutifs d'un compte (CU00, BNF05) : mot de passe faux, code TOTP faux, à la
 * connexion comme dans « Mon compte ». Au 5e échec, le compte est verrouillé 15 min, son jeton
 * d'étape est révoqué, le verrouillage est journalisé et le titulaire reçoit le courriel
 * « Compte verrouillé ». Utilisé dans la transaction de l'appelant.
 */
final class CompteurEchecs {

  private final JetonUtilisateurRepository jetons;
  private final EcoleService ecoles;
  private final AuditService audit;
  private final NotificationService notifications;
  private final SecuriteProprietes proprietes;

  CompteurEchecs(JetonUtilisateurRepository jetons, EcoleService ecoles, AuditService audit,
      NotificationService notifications, SecuriteProprietes proprietes) {
    this.jetons = jetons;
    this.ecoles = ecoles;
    this.audit = audit;
    this.notifications = notifications;
    this.proprietes = proprietes;
  }

  /**
   * Compte un échec.
   *
   * @return vrai si cet échec vient de verrouiller le compte
   */
  boolean compter(Utilisateur utilisateur, LocalDateTime maintenant) {
    boolean verrouille = utilisateur.enregistrerEchec(proprietes.maxEchecs(),
        proprietes.dureeVerrouillage(), maintenant);
    if (verrouille) {
      jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateur.getId(),
          TypeJeton.ETAPE_CONNEXION).forEach(JetonUtilisateur::revoquer);
      ContexteEcole.executerPour(utilisateur.getEcoleId(), () -> {
        audit.journaliser("COMPTE_VERROUILLE", "Utilisateur", utilisateur.getId(), null,
            "Verrouillé jusqu'à " + utilisateur.getVerrouilleJusqua() + " UTC", null, null, null);
        return null;
      });
      envoyerCourrielVerrouillage(utilisateur, maintenant);
    }
    return verrouille;
  }

  /** Courriel « Compte verrouillé », un seul par verrouillage (CU00). */
  private void envoyerCourrielVerrouillage(Utilisateur utilisateur, LocalDateTime maintenant) {
    Optional<InfosEcole> ecole = ecoles.infos(utilisateur.getEcoleId());
    ZoneId zone = ZoneId.of(ecole.map(InfosEcole::fuseauHoraire)
        .orElse(proprietes.fuseauHorairePlateforme()));
    Map<String, Object> variables = new HashMap<>();
    variables.put("nomComplet", utilisateur.getPrenom() + " " + utilisateur.getNom());
    variables.put("email", utilisateur.getEmail());
    ecole.ifPresent(e -> {
      variables.put("nomEcole", e.nom());
      variables.put("sigleEcole", e.sigle());
    });
    variables.put("verrouilleLe", FormatDates.dateHeure(maintenant, zone));
    variables.put("heureFin", FormatDates.heure(utilisateur.getVerrouilleJusqua(), zone));
    variables.put("lienMotDePasseOublie", LiensClient.pour(proprietes,
        utilisateur.estAdministrateurPlateforme(), Optional.empty(), "/mot-de-passe-oublie"));
    ContexteEcole.executerPour(utilisateur.getEcoleId(), () -> {
      notifications.envoyer(new DemandeCourriel(utilisateur.getEmail(),
          TypeCourriel.COMPTE_VERROUILLE, variables));
      return null;
    });
  }
}
