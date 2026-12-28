package com.delibera.securite.domaine;

import java.time.Duration;

/** Types de jetons à usage unique remis à un utilisateur (SPEC M1, sections 5 et 6). */
public enum TypeJeton {
  /** Lien d'activation du compte : 72 h. */
  ACTIVATION(Duration.ofHours(72)),
  /** Lien de réinitialisation du mot de passe : 30 min. */
  REINITIALISATION(Duration.ofMinutes(30)),
  /** Jeton d'étape de la connexion (décision 0001) : 5 min par défaut, configurable. */
  ETAPE_CONNEXION(Duration.ofMinutes(5)),
  /** Lien d'acceptation d'une invitation dans une autre école (décision 0044) : 7 jours. */
  INVITATION(Duration.ofDays(7));

  private final Duration validiteParDefaut;

  TypeJeton(Duration validiteParDefaut) {
    this.validiteParDefaut = validiteParDefaut;
  }

  public Duration validiteParDefaut() {
    return validiteParDefaut;
  }
}
