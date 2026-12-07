package com.delibera.securite.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.securite.service.RoleService;
import java.util.List;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Refus de {@code @PreAuthorize} journalisés (REFUS_ACCES). */
class JournalRefusAccesTest {

  private final AuditService audit = mock(AuditService.class);
  private final JournalRefusAcces journal = new JournalRefusAcces(audit);

  @Test
  void leRefusDUnUtilisateurConnecteEstJournaliseAvecLaMethodeVisee() throws Exception {
    // Étant donné un refus sur RoleService.creer pour le compte 21
    MethodInvocation appel = mock(MethodInvocation.class);
    when(appel.getMethod()).thenReturn(
        RoleService.class.getMethod("creer", String.class, String.class, List.class));
    Jwt jwt = Jwt.withTokenValue("x").header("alg", "HS256").subject("21").build();

    // Quand
    journal.journaliser(new AuthorizationDeniedEvent<>(() -> new JwtAuthenticationToken(jwt),
        appel, new AuthorizationDecision(false)));

    // Alors
    verify(audit).journaliserHorsTransaction(eq("REFUS_ACCES"), eq("Utilisateur"), eq(21L),
        isNull(), eq("Permission absente : RoleService.creer"), isNull(), isNull(), isNull());
  }

  @Test
  void uneRequeteAnonymeNEstPasJournalisee() {
    journal.journaliser(new AuthorizationDeniedEvent<>(() -> new AnonymousAuthenticationToken(
        "cle", "anonyme", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))),
        new Object(), new AuthorizationDecision(false)));

    verify(audit, never()).journaliserHorsTransaction(anyString(), anyString(), any(), any(),
        anyString(), any(), any(), any());
  }

  @Test
  void unePanneDuJournalNeTransformePasLeRefusEnErreur() {
    doThrow(new IllegalStateException("base indisponible")).when(audit)
        .journaliserHorsTransaction(anyString(), anyString(), any(), any(), anyString(), any(),
            any(), any());
    Jwt jwt = Jwt.withTokenValue("x").header("alg", "HS256").subject("21").build();

    assertThatCode(() -> journal.journaliser(new AuthorizationDeniedEvent<>(
        () -> new JwtAuthenticationToken(jwt), new Object(), new AuthorizationDecision(false))))
        .doesNotThrowAnyException();
  }
}
