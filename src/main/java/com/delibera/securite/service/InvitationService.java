package com.delibera.securite.service;

import java.time.Instant;

/**
 * Réponse d'un compte à l'invitation d'une école (décision 0044), par le lien reçu par e-mail.
 * Le jeton prouve l'accès à la boîte du compte ; aucune connexion n'est demandée.
 */
public interface InvitationService {

  /** Ce que la page d'invitation affiche. Les instants sont en UTC. */
  record ContexteInvitation(String prenom, String nom, String email, String nomEcole,
      String sigleEcole, Instant expireLe) {}

  /**
   * Lit l'invitation sans la consommer.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code INVITATION_INVALIDE} si le
   *     lien est inconnu, déjà utilisé ou expiré
   */
  ContexteInvitation contexte(String jeton);

  /**
   * Accepte l'invitation : l'école devient accessible et apparaît dans le sélecteur.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code INVITATION_INVALIDE}
   */
  ContexteInvitation accepter(String jeton);

  /**
   * Refuse l'invitation : le rattachement et les rôles préparés sont retirés ; le compte ne change
   * pas.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code INVITATION_INVALIDE}
   */
  ContexteInvitation refuser(String jeton);
}
