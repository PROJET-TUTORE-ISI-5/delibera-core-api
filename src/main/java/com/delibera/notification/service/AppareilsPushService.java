package com.delibera.notification.service;

import com.delibera.notification.domaine.CanalPush;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Inscription des appareils aux notifications push (décision 0051) : chacun inscrit ou retire
 * son appareil depuis « Mon compte ». Rien n'est journalisé : c'est un réglage personnel.
 */
public interface AppareilsPushService {

  /**
   * Inscrit l'appareil du compte connecté ; un jeton déjà inscrit par un autre compte passe à
   * celui-ci (même appareil, autre personne). Jeton ou clés invalides : 422
   * {@code JETON_PUSH_INVALIDE}.
   */
  @PreAuthorize("isAuthenticated()")
  void inscrire(CanalPush canal, String jeton, String cleP256dh, String cleAuth, String libelle);

  /** Retire l'appareil du compte connecté ; sans effet s'il n'est pas inscrit pour lui. */
  @PreAuthorize("isAuthenticated()")
  void retirer(String jeton);
}
