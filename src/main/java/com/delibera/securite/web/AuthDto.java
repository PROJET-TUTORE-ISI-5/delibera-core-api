package com.delibera.securite.web;

import com.delibera.securite.domaine.EtapeConnexion;
import com.delibera.securite.service.IdentiteConnexion;
import com.delibera.securite.service.ResultatConnexion;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;

/** Corps des requêtes et des réponses de {@code /api/v1/auth}. */
final class AuthDto {

  private AuthDto() {}

  /** {@code POST /auth/connexion}. */
  record ConnexionRequete(@NotBlank String email, @NotBlank String motDePasse) {

    @Override
    public String toString() {
      return "ConnexionRequete[…]";
    }
  }

  /** {@code POST /auth/activation} : jeton du lien et mot de passe choisi. */
  record ActivationRequete(String jeton, String motDePasse) {

    @Override
    public String toString() {
      return "ActivationRequete[…]";
    }
  }

  /** {@code POST /auth/mot-de-passe-oublie}. */
  record MotDePasseOublieRequete(String email) {

    @Override
    public String toString() {
      return "MotDePasseOublieRequete[…]";
    }
  }

  /** {@code POST /auth/reinitialisation} : jeton du lien et nouveau mot de passe. */
  record ReinitialisationRequete(String jeton, String nouveauMotDePasse) {

    @Override
    public String toString() {
      return "ReinitialisationRequete[…]";
    }
  }

  /** {@code POST /auth/reinitialisation/contexte} : jeton du lien. */
  record ContexteReinitialisationRequete(String jeton) {

    @Override
    public String toString() {
      return "ContexteReinitialisationRequete[…]";
    }
  }

  /** Réponse de {@code POST /auth/reinitialisation/contexte} : adresse du compte du lien. */
  record ContexteReinitialisationReponse(String email) {

    @Override
    public String toString() {
      return "ContexteReinitialisationReponse[…]";
    }
  }

  /** {@code POST /auth/code} et {@code /auth/enrolement/confirmation}. */
  record CodeRequete(String jetonEtape, String code) {

    @Override
    public String toString() {
      return "CodeRequete[…]";
    }
  }

  /** {@code POST /auth/mot-de-passe-initial}. */
  record MotDePasseInitialRequete(String jetonEtape, String nouveauMotDePasse) {

    @Override
    public String toString() {
      return "MotDePasseInitialRequete[…]";
    }
  }

  /** {@code POST /auth/enrolement}. */
  record JetonEtapeRequete(String jetonEtape) {

    @Override
    public String toString() {
      return "JetonEtapeRequete[…]";
    }
  }

  /**
   * Jeton d'accès, à garder en mémoire seulement. Le jeton de renouvellement n'est jamais dans un
   * corps de réponse : il est dans le cookie {@code delibera_renouvellement}.
   */
  record JetonsReponse(String jetonAcces, long expireDans) {}

  /**
   * Résultat d'une étape de la connexion : {@code SESSION_OUVERTE} avec {@code session}, ou
   * {@code ETAPE_REQUISE} avec {@code etape} et {@code jetonEtape}.
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  record ConnexionReponse(String statut, JetonsReponse session, EtapeConnexion etape,
      String jetonEtape, Long jetonEtapeExpireDans, IdentiteConnexion identite,
      Integer tentativesRestantes) {

    static ConnexionReponse de(ResultatConnexion resultat) {
      if (resultat.estOuverte()) {
        return new ConnexionReponse("SESSION_OUVERTE", new JetonsReponse(
            resultat.session().jetonAcces(), resultat.session().expireDans()), null, null, null,
            resultat.identite(), null);
      }
      return new ConnexionReponse("ETAPE_REQUISE", null, resultat.etape(),
          resultat.jetonEtape(), resultat.jetonEtapeExpireDans(), resultat.identite(),
          resultat.tentativesRestantes());
    }
  }
}
