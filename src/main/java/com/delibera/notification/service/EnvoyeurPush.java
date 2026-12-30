package com.delibera.notification.service;

import com.delibera.notification.domaine.CanalPush;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Envoi des messages push d'un canal (décision 0051). */
interface EnvoyeurPush {

  CanalPush canal();

  /**
   * Envoie les messages ; rend les jetons que le service refuse définitivement (appareil
   * désinscrit), à retirer. Une panne du service lève une exception : rien n'est retiré.
   */
  Set<String> envoyer(List<MessagePush> messages);

  /** Message pour un appareil : titre et texte de la notification, et ses repères. */
  record MessagePush(String jeton, String cleP256dh, String cleAuth, String titre, String corps,
      Map<String, Object> donnees) {}
}
