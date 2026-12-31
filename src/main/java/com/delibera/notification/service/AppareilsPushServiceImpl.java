package com.delibera.notification.service;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.notification.domaine.AppareilPush;
import com.delibera.notification.domaine.CanalPush;
import com.delibera.notification.repository.AppareilPushRepository;
import java.util.regex.Pattern;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link AppareilsPushService}. */
@Service
@Transactional
class AppareilsPushServiceImpl implements AppareilsPushService {

  /** Jeton délivré par Expo à une application (« ExponentPushToken[…] »). */
  private static final Pattern JETON_EXPO =
      Pattern.compile("^Expo(nent)?PushToken\\[[A-Za-z0-9_-]{10,200}]$");

  private final AppareilPushRepository appareils;

  AppareilsPushServiceImpl(AppareilPushRepository appareils) {
    this.appareils = appareils;
  }

  @Override
  public void inscrire(CanalPush canal, String jeton, String cleP256dh, String cleAuth,
      String libelle) {
    verifier(canal, jeton, cleP256dh, cleAuth);
    Long utilisateur = connecte();
    String nom = libelle == null || libelle.isBlank() ? null
        : libelle.strip().substring(0, Math.min(libelle.strip().length(),
            AppareilPush.LIBELLE_MAX));
    appareils.findByJeton(jeton).ifPresentOrElse(
        a -> a.inscrire(utilisateur, canal, cleP256dh, cleAuth, nom),
        () -> appareils.save(new AppareilPush(utilisateur, canal, jeton, cleP256dh, cleAuth,
            nom)));
  }

  @Override
  public void retirer(String jeton) {
    if (jeton != null && !jeton.isBlank()) {
      appareils.retirer(jeton, connecte());
    }
  }

  private static void verifier(CanalPush canal, String jeton, String cleP256dh,
      String cleAuth) {
    boolean valide = canal != null && jeton != null
        && jeton.length() <= AppareilPush.JETON_MAX
        && switch (canal) {
          case EXPO -> JETON_EXPO.matcher(jeton).matches();
          case WEB -> ServicesWebPush.admis(jeton) && cle(cleP256dh, 200)
              && cle(cleAuth, 100);
        };
    if (!valide) {
      throw new RegleMetierException("JETON_PUSH_INVALIDE",
          "Cet appareil n'a pas transmis d'abonnement push valide.");
    }
  }

  private static boolean cle(String cle, int max) {
    return cle != null && !cle.isBlank() && cle.length() <= max
        && cle.matches("[A-Za-z0-9_=-]+");
  }

  private static Long connecte() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    try {
      return Long.valueOf(auth.getName());
    } catch (NullPointerException | NumberFormatException sansCompte) {
      throw new AccesRefuseException("Aucun utilisateur connecté.");
    }
  }
}
