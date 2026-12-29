package com.delibera.securite.config;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.ExceptionMetier;
import com.delibera.securite.service.EchecAuthentificationException;
import com.delibera.securite.service.EmetteurJetonAcces;
import com.delibera.securite.service.SessionsEtudiants;
import com.delibera.securite.service.VerificationSession;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Refuse (401) toute requête dont le jeton d'accès appartient à une session qui n'est plus
 * ouverte, ou dont le compte ou l'école n'est plus actif. Un jeton d'accès sans session
 * ({@code sid}) est refusé.
 *
 * <p>Une fois la session vérifiée, l'authentification reçoit comme autorités les codes des
 * permissions du compte, relus en base (algorithme A8, CU16) : {@code @PreAuthorize} les compare
 * à la permission exigée. Les autorités éventuellement présentes dans le jeton sont ignorées.
 *
 * <p>Les routes {@code /api/v1/auth/**} ne sont pas vérifiées : on peut se déconnecter ou se
 * reconnecter avec un jeton d'accès dont la session a expiré. Ajouté par {@link SecuriteConfig},
 * pas déclaré comme bean.
 */
public class VerificationSessionFilter extends OncePerRequestFilter {

  private static final String ROUTES_AUTH = "/api/v1/auth/";

  private final VerificationSession verification;
  private final SessionsEtudiants etudiants;
  private final JsonMapper json;

  public VerificationSessionFilter(VerificationSession verification,
      SessionsEtudiants etudiants, JsonMapper json) {
    this.verification = verification;
    this.etudiants = etudiants;
    this.json = json;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse,
      FilterChain chaine) throws ServletException, IOException {
    if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken j
        && !requete.getRequestURI().startsWith(requete.getContextPath() + ROUTES_AUTH)) {
      try {
        // Décision 0048 : un jeton étudiant ne sert que sur le portail, et inversement.
        boolean routeEtudiant = requete.getRequestURI()
            .startsWith(requete.getContextPath() + SessionsEtudiants.ROUTES);
        boolean jetonEtudiant = SessionsEtudiants.TYPE.equals(
            j.getToken().getClaims().get(SessionsEtudiants.CLAIM_TYPE));
        if (routeEtudiant != jetonEtudiant) {
          throw new AccesRefuseException(jetonEtudiant
              ? "Cette page n'est pas accessible depuis le portail étudiant."
              : "Cette page est réservée au portail étudiant.");
        }
        Set<String> autorites = jetonEtudiant ? verifierEtudiant(j) : verifier(j);
        SecurityContextHolder.getContext().setAuthentication(avecPermissions(j, autorites));
      } catch (EchecAuthentificationException | AccesRefuseException refus) {
        SecurityContextHolder.clearContext();
        ecrire(requete, reponse, refus);
        return;
      }
    }
    chaine.doFilter(requete, reponse);
  }

  private static JwtAuthenticationToken avecPermissions(JwtAuthenticationToken jeton,
      Set<String> permissions) {
    List<GrantedAuthority> autorites = permissions.stream()
        .sorted()
        .<GrantedAuthority>map(SimpleGrantedAuthority::new)
        .toList();
    return new JwtAuthenticationToken(jeton.getToken(), autorites, jeton.getName());
  }

  private Set<String> verifierEtudiant(JwtAuthenticationToken jeton) {
    Object session = jeton.getToken().getClaims().get(EmetteurJetonAcces.CLAIM_SESSION);
    String sujet = jeton.getToken().getSubject();
    if (!(session instanceof Number sessionId) || sujet == null
        || !sujet.startsWith(SessionsEtudiants.PREFIXE_SUJET)) {
      throw EchecAuthentificationException.sessionRevoquee();
    }
    long compteId;
    try {
      compteId = Long.parseLong(sujet.substring(SessionsEtudiants.PREFIXE_SUJET.length()));
    } catch (NumberFormatException e) {
      throw EchecAuthentificationException.sessionRevoquee();
    }
    etudiants.verifier(sessionId.longValue(), compteId);
    return Set.of(SessionsEtudiants.AUTORITE);
  }

  private Set<String> verifier(JwtAuthenticationToken jeton) {
    Object session = jeton.getToken().getClaims().get(EmetteurJetonAcces.CLAIM_SESSION);
    if (!(session instanceof Number sessionId)) {
      throw EchecAuthentificationException.sessionRevoquee();
    }
    long utilisateurId;
    try {
      utilisateurId = Long.parseLong(jeton.getToken().getSubject());
    } catch (NumberFormatException | NullPointerException e) {
      throw EchecAuthentificationException.sessionRevoquee();
    }
    Set<String> permissions =
        verification.verifier(sessionId.longValue(), utilisateurId);
    return permissions == null ? Set.of() : permissions;
  }

  /** Corps RFC 9457, comme ceux de {@code GestionnaireErreurs}. */
  private void ecrire(HttpServletRequest requete, HttpServletResponse reponse,
      ExceptionMetier refus) throws IOException {
    Map<String, Object> corps = new LinkedHashMap<>();
    corps.put("type", "about:blank");
    corps.put("title", refus.getTitre());
    corps.put("status", refus.getStatut().value());
    corps.put("detail", refus.getMessage());
    corps.put("instance", requete.getRequestURI());
    corps.put("code", refus.getCode());
    corps.putAll(refus.getProprietes());
    reponse.setStatus(refus.getStatut().value());
    reponse.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    reponse.setCharacterEncoding(StandardCharsets.UTF_8.name());
    reponse.getWriter().write(json.writeValueAsString(corps));
  }
}
