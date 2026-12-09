package com.delibera.audit.service;

import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.audit.domaine.JournalAudit;
import com.delibera.commun.isolation.ContexteEcole;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

/** Implémentation de {@link AuditService}. */
@Service
class AuditServiceImpl implements AuditService {

  private final JournalAuditRepository journal;
  private final JsonMapper json;
  private final Clock horloge;

  @Autowired
  AuditServiceImpl(JournalAuditRepository journal, JsonMapper json) {
    this(journal, json, Clock.systemUTC());
  }

  AuditServiceImpl(JournalAuditRepository journal, JsonMapper json, Clock horloge) {
    this.journal = journal;
    this.json = json;
    this.horloge = horloge;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void journaliser(String action, String entite, Long entiteId, Object avant,
      Object apres) {
    ecrire(utilisateurCourant(), action, entite, entiteId, null, null, null, avant, apres);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void journaliser(String action, String entite, Long entiteId, Long deliberationId,
      String resume, String motif, Object avant, Object apres) {
    ecrire(utilisateurCourant(), action, entite, entiteId, deliberationId, resume, motif, avant,
        apres);
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void journaliserHorsTransaction(String action, String entite, Long entiteId,
      Long deliberationId, String resume, String motif, Object avant, Object apres) {
    ecrire(utilisateurCourant(), action, entite, entiteId, deliberationId, resume, motif, avant,
        apres);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void journaliserPour(Long auteurId, String action, String entite, Long entiteId,
      String resume) {
    ecrire(auteurId, action, entite, entiteId, null, resume, null, null, null);
  }

  private void ecrire(Long auteurId, String action, String entite, Long entiteId,
      Long deliberationId, String resume, String motif, Object avant, Object apres) {
    JournalAudit entree = JournalAudit.action(action, LocalDateTime.now(horloge))
        .objet(entite, entiteId)
        .deliberation(deliberationId)
        .resume(resume)
        .motif(motif)
        .valeurs(enJson(avant), enJson(apres))
        .auteur(auteurId, ContexteEcole.ecoleCourante().orElse(null), adresseIp())
        .construire();
    journal.save(entree);
  }

  private String enJson(Object valeur) {
    return valeur == null ? null : json.writeValueAsString(valeur);
  }

  /** Identifiant de l'utilisateur connecté : revendication {@code sub} du jeton (M1). */
  private static Long utilisateurCourant() {
    Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
    if (authentification != null && authentification.getPrincipal() instanceof Jwt jeton) {
      try {
        return Long.valueOf(jeton.getSubject());
      } catch (NumberFormatException e) {
        return null;
      }
    }
    return null;
  }

  /** Adresse du client ; derrière Nginx, {@code forward-headers-strategy} la rétablit en prod. */
  private static String adresseIp() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributs) {
      HttpServletRequest requete = attributs.getRequest();
      return requete.getRemoteAddr();
    }
    return null;
  }
}
