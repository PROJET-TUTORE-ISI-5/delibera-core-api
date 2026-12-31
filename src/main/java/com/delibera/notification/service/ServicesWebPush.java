package com.delibera.notification.service;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/**
 * Services push des navigateurs admis (décision 0051). Une adresse d'abonnement est fournie par
 * le client : l'API ne poste que vers ces services, jamais vers une adresse quelconque (SSRF).
 */
final class ServicesWebPush {

  /** Hôte exact, ou suffixe commençant par un point. */
  private static final List<String> HOTES = List.of(
      "fcm.googleapis.com",
      "updates.push.services.mozilla.com",
      ".push.services.mozilla.com",
      ".notify.windows.com",
      "web.push.apple.com",
      ".push.apple.com");

  private ServicesWebPush() {}

  static boolean admis(String adresse) {
    try {
      URI uri = URI.create(adresse);
      if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
        return false;
      }
      String hote = uri.getHost().toLowerCase(Locale.ROOT);
      return HOTES.stream().anyMatch(h -> h.startsWith(".") ? hote.endsWith(h) : hote.equals(h));
    } catch (IllegalArgumentException malFormee) {
      return false;
    }
  }
}
