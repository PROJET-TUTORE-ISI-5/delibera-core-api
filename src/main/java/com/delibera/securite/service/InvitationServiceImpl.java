package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.StatutRattachement;
import com.delibera.securite.domaine.TypeJeton;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link InvitationService}. */
@Service
@Transactional
class InvitationServiceImpl implements InvitationService {

  private static final String ENTITE = "Utilisateur";

  private final JetonUtilisateurRepository jetons;
  private final EcoleService ecoles;
  private final AuditService audit;
  private final Clock horloge;

  @Autowired
  InvitationServiceImpl(JetonUtilisateurRepository jetons, EcoleService ecoles,
      AuditService audit) {
    this(jetons, ecoles, audit, Clock.systemUTC());
  }

  InvitationServiceImpl(JetonUtilisateurRepository jetons, EcoleService ecoles,
      AuditService audit, Clock horloge) {
    this.jetons = jetons;
    this.ecoles = ecoles;
    this.audit = audit;
    this.horloge = horloge;
  }

  @Override
  @Transactional(readOnly = true)
  public ContexteInvitation contexte(String jeton) {
    return contexte(invitation(jeton));
  }

  @Override
  public ContexteInvitation accepter(String jeton) {
    JetonUtilisateur invitation = invitation(jeton);
    Utilisateur utilisateur = invitation.getUtilisateur();
    utilisateur.accepterInvitation(invitation.getEcoleId(), maintenant());
    invitation.consommer();
    journaliser(invitation, "INVITATION_ACCEPTEE");
    return contexte(invitation);
  }

  @Override
  public ContexteInvitation refuser(String jeton) {
    JetonUtilisateur invitation = invitation(jeton);
    ContexteInvitation contexte = contexte(invitation);
    invitation.getUtilisateur().retirerDe(invitation.getEcoleId());
    invitation.consommer();
    journaliser(invitation, "INVITATION_REFUSEE");
    return contexte;
  }

  /** Jeton d'invitation valable, dont l'invitation attend encore une réponse. */
  private JetonUtilisateur invitation(String jeton) {
    if (jeton == null || jeton.isBlank()) {
      throw invalide();
    }
    return jetons.findByEmpreinteAndType(JetonsAleatoires.empreinte(jeton), TypeJeton.INVITATION)
        .filter(j -> j.estValide(maintenant()))
        .filter(j -> j.getUtilisateur().rattachement(j.getEcoleId())
            .filter(r -> r.getStatut() == StatutRattachement.INVITE).isPresent())
        .orElseThrow(InvitationServiceImpl::invalide);
  }

  private ContexteInvitation contexte(JetonUtilisateur invitation) {
    Utilisateur utilisateur = invitation.getUtilisateur();
    Optional<InfosEcole> ecole = ecoles.infos(invitation.getEcoleId());
    return new ContexteInvitation(utilisateur.getPrenom(), utilisateur.getNom(),
        utilisateur.getEmail(), ecole.map(InfosEcole::nom).orElse(null),
        ecole.map(InfosEcole::sigle).orElse(null),
        invitation.getExpireLe().toInstant(ZoneOffset.UTC));
  }

  /** Journal de l'école qui invite, au nom du compte invité. */
  private void journaliser(JetonUtilisateur invitation, String action) {
    Utilisateur utilisateur = invitation.getUtilisateur();
    ContexteEcole.executerPour(invitation.getEcoleId(), () -> {
      audit.journaliserPour(utilisateur.getId(), action, ENTITE, utilisateur.getId(), null);
      return null;
    });
  }

  private static RegleMetierException invalide() {
    return new RegleMetierException("INVITATION_INVALIDE",
        "Ce lien d'invitation n'est plus valable. Demandez à l'école de vous en renvoyer un.");
  }

  private LocalDateTime maintenant() {
    return LocalDateTime.now(horloge);
  }
}
