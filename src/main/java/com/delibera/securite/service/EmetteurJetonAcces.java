package com.delibera.securite.service;

import com.delibera.securite.config.ContexteEcoleFilter;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.Utilisateur;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Émet les jetons d'accès JWT (HS256, 15 min) : {@code sub} (utilisateur), {@code ecole} (école active
 * de la session, décision 0044 ; absente pour l'administrateur de la plateforme) et {@code sid} (session). Un jeton n'est jamais valable
 * au-delà de la fin de sa session.
 */
@Component
public class EmetteurJetonAcces {

  /** Revendication qui porte l'identifiant de la session. */
  public static final String CLAIM_SESSION = "sid";

  private final JwtEncoder encodeur;
  private final SecuriteProprietes proprietes;

  public EmetteurJetonAcces(JwtEncoder encodeur, SecuriteProprietes proprietes) {
    this.encodeur = encodeur;
    this.proprietes = proprietes;
  }

  /** Jeton d'accès émis, et sa validité en secondes. */
  public record JetonAcces(String valeur, long expireDans) {}

  public JetonAcces emettre(Utilisateur utilisateur, SessionUtilisateur session,
      Instant maintenant) {
    Instant finSession =
        session.finAuPlusTard(proprietes.dureeMaxSession()).toInstant(ZoneOffset.UTC);
    Instant fin = maintenant.plus(proprietes.dureeJetonAcces());
    if (fin.isAfter(finSession)) {
      fin = finSession;
    }
    JwtClaimsSet.Builder revendications = JwtClaimsSet.builder()
        .subject(utilisateur.getId().toString())
        .issuedAt(maintenant)
        .expiresAt(fin)
        .claim(CLAIM_SESSION, session.getId());
    if (session.getEcoleId() != null) {
      revendications.claim(ContexteEcoleFilter.CLAIM_ECOLE, session.getEcoleId());
    }
    String valeur = encodeur.encode(JwtEncoderParameters.from(
        JwsHeader.with(MacAlgorithm.HS256).build(), revendications.build())).getTokenValue();
    return new JetonAcces(valeur, Duration.between(maintenant, fin).toSeconds());
  }
}
