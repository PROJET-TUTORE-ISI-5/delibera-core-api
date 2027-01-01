package com.delibera.securite.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Adresse IP et appareil de la requête en cours ; nuls hors d'une requête HTTP. */
final class ContexteRequete {

  private ContexteRequete() {}

  /** Adresse du client ; derrière Nginx, {@code forward-headers-strategy} la corrige. */
  static String adresseIp() {
    HttpServletRequest requete = requete();
    return requete == null ? null : requete.getRemoteAddr();
  }

  /** En-tête {@code User-Agent}, pour la liste des sessions de « Mon compte ». */
  static String appareil() {
    HttpServletRequest requete = requete();
    return requete == null ? null : requete.getHeader("User-Agent");
  }

  /** En-tête {@code Origin}, sans barre finale (décision 0054) ; vide sans requête ni en-tête. */
  static String origine() {
    HttpServletRequest requete = requete();
    String origine = requete == null ? null : requete.getHeader("Origin");
    if (origine == null) {
      return "";
    }
    origine = origine.trim();
    return origine.endsWith("/") ? origine.substring(0, origine.length() - 1) : origine;
  }

  private static HttpServletRequest requete() {
    return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a
        ? a.getRequest() : null;
  }
}
