package com.delibera.securite.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres de sécurité (BNF05), lus depuis {@code delibera.securite.*}.
 *
 * @param jwtSecret secret de signature des jetons (HS256), au moins 32 caractères, fourni par la
 *     variable d'environnement {@code DELIBERA_JWT_SECRET}
 * @param dureeJetonAcces validité du jeton d'accès JWT (15 min)
 * @param inactiviteMax durée d'inactivité qui ferme une session (30 min)
 * @param dureeMaxSession durée maximale d'une session depuis son ouverture (12 h, décision 0004)
 * @param delaiRenouvellementConcurrent délai pendant lequel le jeton de renouvellement précédent
 *     est un renouvellement concurrent, et non un réemploi (10 s)
 * @param dureeJetonEtape validité d'un jeton d'étape de connexion (5 min, décision 0001)
 * @param maxEchecs échecs consécutifs qui verrouillent le compte (5)
 * @param dureeVerrouillage durée du verrouillage (15 min)
 * @param originesAutorisees origines du client web autorisées à appeler l'API (CORS, cookie)
 * @param urlClient adresse du client web, pour les liens envoyés par courriel
 * @param fuseauHorairePlateforme fuseau des dates envoyées à un compte sans école
 * @param motDePasse politique de mot de passe
 */
@Validated
@ConfigurationProperties(prefix = "delibera.securite")
public record SecuriteProprietes(
    @NotBlank @Size(min = 32) String jwtSecret,
    @NotNull @DefaultValue("15m") Duration dureeJetonAcces,
    @NotNull @DefaultValue("30m") Duration inactiviteMax,
    @NotNull @DefaultValue("12h") Duration dureeMaxSession,
    @NotNull @DefaultValue("10s") Duration delaiRenouvellementConcurrent,
    @NotNull @DefaultValue("5m") Duration dureeJetonEtape,
    @Min(1) @DefaultValue("5") int maxEchecs,
    @NotNull @DefaultValue("15m") Duration dureeVerrouillage,
    @DefaultValue List<String> originesAutorisees,
    @NotBlank @DefaultValue("http://localhost:5173") String urlClient,
    @NotBlank @DefaultValue("Africa/Douala") String fuseauHorairePlateforme,
    @Valid @NotNull @DefaultValue MotDePasse motDePasse) {

  /**
   * Règles du mot de passe (SPEC M1, section 6).
   *
   * @param longueurMin longueur minimale, en caractères (10)
   * @param longueurMax longueur maximale, en caractères (64) ; 72 octets en UTF-8 au plus
   */
  public record MotDePasse(
      @Min(1) @DefaultValue("10") int longueurMin,
      @Min(1) @DefaultValue("64") int longueurMax,
      @DefaultValue("true") boolean majuscule,
      @DefaultValue("true") boolean minuscule,
      @DefaultValue("true") boolean chiffre) {}
}
