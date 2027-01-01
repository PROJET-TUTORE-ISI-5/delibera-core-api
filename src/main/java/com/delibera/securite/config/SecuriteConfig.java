package com.delibera.securite.config;

import com.delibera.securite.service.EchecAuthentificationException;
import com.delibera.securite.service.SessionsEtudiants;
import com.delibera.securite.service.VerificationSession;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Configuration de Spring Security (module M1).
 *
 * <p>L'API est sans état : chaque requête porte un jeton JWT dans l'en-tête
 * {@code Authorization}. Toutes les routes exigent un jeton valide, sauf la connexion, la
 * documentation de l'API et l'état de santé. Le contrôle fin (permission, périmètre, jury) se fait
 * dans les services par {@code @PreAuthorize} (algorithme A8).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecuriteConfig {

  private static final String[] ROUTES_PUBLIQUES = {
    "/api/v1/auth/**",
    "/api/v1/vitrine/**",
    "/v3/api-docs/**",
    "/swagger-ui/**",
    "/swagger-ui.html",
    "/actuator/health/**",
    "/actuator/info"
  };

  @Bean
  SecurityFilterChain chaineDeSecurite(HttpSecurity http, VerificationSession verification,
      ObjectProvider<SessionsEtudiants> etudiants, JsonMapper json) throws Exception {
    http
        // Le jeton d'accès est envoyé dans l'en-tête. Seul le cookie de renouvellement
        // (SameSite=Strict, Path=/api/v1/auth) est un cookie, et ses deux routes vérifient
        // l'en-tête Origin (décision 0004) : la protection CSRF de Spring est donc inutile.
        .csrf(AbstractHttpConfigurer::disable)
        .cors(Customizer.withDefaults())
        .sessionManagement(session ->
            session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(autorisations -> autorisations
            .requestMatchers(ROUTES_PUBLIQUES).permitAll()
            .anyRequest().authenticated())
        .oauth2ResourceServer(serveur -> serveur.jwt(Customizer.withDefaults()))
        // A8 : session ouverte, compte et école actifs, puis école de la requête.
        .addFilterAfter(new VerificationSessionFilter(verification,
            // Sans le portail (tranches de test web), tout jeton étudiant est refusé.
            etudiants.getIfAvailable(() -> (session, compte) -> {
              throw EchecAuthentificationException.sessionRevoquee();
            }), json),
            BearerTokenAuthenticationFilter.class)
        .addFilterAfter(new ContexteEcoleFilter(), VerificationSessionFilter.class);
    return http.build();
  }

  @Bean
  JwtDecoder jwtDecoder(SecuriteProprietes proprietes) {
    return NimbusJwtDecoder.withSecretKey(cleDeSignature(proprietes))
        .macAlgorithm(MacAlgorithm.HS256)
        .build();
  }

  @Bean
  JwtEncoder jwtEncoder(SecuriteProprietes proprietes) {
    return NimbusJwtEncoder.withSecretKey(cleDeSignature(proprietes))
        .algorithm(MacAlgorithm.HS256)
        .build();
  }

  /** Seules les empreintes BCrypt des mots de passe sont stockées. */
  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  CorsConfigurationSource corsConfigurationSource(SecuriteProprietes proprietes) {
    CorsConfiguration configuration = new CorsConfiguration();
    // Origines exactes ou motifs (https://*.delibera.space : adresses des écoles, décision 0053)
    configuration.setAllowedOriginPatterns(proprietes.originesAutorisees());
    configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    configuration.setExposedHeaders(List.of("Location", "Content-Disposition"));
    // Cookie de renouvellement (décision 0004) : jamais avec l'origine « * ».
    configuration.setAllowCredentials(true);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", configuration);
    return source;
  }

  private static SecretKey cleDeSignature(SecuriteProprietes proprietes) {
    byte[] secret = proprietes.jwtSecret().getBytes(StandardCharsets.UTF_8);
    return new SecretKeySpec(secret, "HmacSHA256");
  }
}
