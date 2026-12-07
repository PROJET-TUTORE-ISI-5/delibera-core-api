package com.delibera.securite.config;

import com.delibera.audit.service.AuditService;
import org.aopalliance.intercept.MethodInvocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.security.authorization.AuthorizationEventPublisher;
import org.springframework.security.authorization.SpringAuthorizationEventPublisher;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Journalise les refus de {@code @PreAuthorize} : permission absente, 403 (BNF13, algorithme A8,
 * action {@code REFUS_ACCES}). Le journal est écrit dans une transaction séparée, il reste même
 * si celle de la requête est annulée.
 *
 * <p>Seuls les refus d'un utilisateur connecté sont journalisés : une requête sans jeton reçoit
 * 401 avant tout contrôle de permission. Les refus de périmètre sont journalisés par
 * {@code ControleAccesService}.
 *
 * <p>Si le journal ne peut pas être écrit, l'erreur est consignée dans les journaux du serveur et
 * la réponse reste 403 : une panne du journal ne doit pas transformer un refus en erreur 500.
 */
@Configuration
class JournalRefusAcces {

  private static final Logger LOG = LoggerFactory.getLogger(JournalRefusAcces.class);

  private final AuditService audit;

  JournalRefusAcces(AuditService audit) {
    this.audit = audit;
  }

  /** Spring Security ne publie les événements d'autorisation qu'avec ce bean. */
  @Bean
  AuthorizationEventPublisher publicateurAutorisations(ApplicationEventPublisher publicateur) {
    return new SpringAuthorizationEventPublisher(publicateur);
  }

  @EventListener
  void journaliser(AuthorizationDeniedEvent<?> refus) {
    Authentication authentification = refus.getAuthentication().get();
    if (!(authentification instanceof JwtAuthenticationToken jeton)) {
      return;
    }
    Long utilisateurId;
    try {
      utilisateurId = Long.valueOf(jeton.getName());
    } catch (NumberFormatException pasUnCompte) {
      return;
    }
    String objet = refus.getSource() instanceof MethodInvocation appel
        ? appel.getMethod().getDeclaringClass().getSimpleName() + "."
            + appel.getMethod().getName()
        : "requête";
    try {
      audit.journaliserHorsTransaction("REFUS_ACCES", "Utilisateur", utilisateurId, null,
          "Permission absente : " + objet, null, null, null);
    } catch (RuntimeException panneDuJournal) {
      LOG.error("Refus d'accès de l'utilisateur {} non journalisé ({})", utilisateurId, objet,
          panneDuJournal);
    }
  }
}
