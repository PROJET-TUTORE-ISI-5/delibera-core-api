package com.delibera.securite.web;

import com.delibera.securite.domaine.EtapeConnexion;
import com.delibera.securite.service.IdentiteConnexion;
import com.delibera.securite.service.JetonsSession;
import com.delibera.securite.service.ResultatConnexion;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Réponses et requêtes propres à {@code /api/v1/auth/mobile} (décision 0008) : le jeton de
 * renouvellement voyage dans le corps. Les autres requêtes sont celles de {@link AuthDto}.
 */
final class AuthMobileDto {

  private AuthMobileDto() {}

  /** {@code POST /auth/mobile/renouvellement} et {@code /auth/mobile/deconnexion}. */
  record JetonRenouvellementRequete(String jetonRenouvellement) {

    @Override
    public String toString() {
      return "JetonRenouvellementRequete[…]";
    }
  }

  /**
   * Jetons d'une session mobile.
   *
   * @param expireDans validité du jeton d'accès, en secondes
   * @param sessionExpireDans temps restant avant la fin de la session (12 h au plus), en secondes
   */
  record JetonsMobileReponse(String jetonAcces, long expireDans, String jetonRenouvellement,
      long sessionExpireDans) {

    static JetonsMobileReponse de(JetonsSession jetons) {
      return new JetonsMobileReponse(jetons.jetonAcces(), jetons.expireDans(),
          jetons.jetonRenouvellement(), Math.max(0, jetons.dureeCookie().toSeconds()));
    }

    @Override
    public String toString() {
      return "JetonsMobileReponse[expireDans=" + expireDans + "]";
    }
  }

  /** Comme {@link AuthDto.ConnexionReponse}, avec les jetons mobiles quand la session s'ouvre. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  record ConnexionMobileReponse(String statut, JetonsMobileReponse session, EtapeConnexion etape,
      String jetonEtape, Long jetonEtapeExpireDans, IdentiteConnexion identite,
      Integer tentativesRestantes) {

    static ConnexionMobileReponse de(ResultatConnexion resultat) {
      if (resultat.estOuverte()) {
        return new ConnexionMobileReponse("SESSION_OUVERTE",
            JetonsMobileReponse.de(resultat.session()), null, null, null, resultat.identite(),
            null);
      }
      return new ConnexionMobileReponse("ETAPE_REQUISE", null, resultat.etape(),
          resultat.jetonEtape(), resultat.jetonEtapeExpireDans(), resultat.identite(),
          resultat.tentativesRestantes());
    }
  }
}
