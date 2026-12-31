package com.delibera.notification.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des notifications push (décision 0051), lus depuis {@code delibera.push.*}.
 *
 * @param actif {@code false} pour suspendre la tâche d'envoi (tests)
 * @param intervalle période de la tâche (10 s)
 * @param tailleLot notifications poussées au plus par passage
 * @param expoUrl service push d'Expo
 * @param expoJeton jeton d'accès Expo ({@code DELIBERA_PUSH_EXPO_JETON}), facultatif : exigé
 *     seulement si le projet Expo active la sécurité renforcée des envois
 * @param vapidClePublique clé publique VAPID, base64url brute ({@code DELIBERA_PUSH_VAPID_PUBLIQUE})
 * @param vapidClePrivee clé privée VAPID, base64url brute ({@code DELIBERA_PUSH_VAPID_PRIVEE})
 * @param vapidSujet contact de l'exploitant pour les services push ({@code mailto:} ou
 *     {@code https:}, {@code DELIBERA_PUSH_VAPID_SUJET}) ; sans les trois, pas de push web
 */
@Validated
@ConfigurationProperties(prefix = "delibera.push")
public record PushProprietes(
    @DefaultValue("true") boolean actif,
    @DefaultValue("10s") Duration intervalle,
    @Positive @DefaultValue("50") int tailleLot,
    @NotBlank @DefaultValue("https://exp.host/--/api/v2/push/send") String expoUrl,
    String expoJeton,
    String vapidClePublique,
    String vapidClePrivee,
    String vapidSujet) {

  /** Les trois réglages VAPID sont présents : le push web est possible. */
  public boolean webPushConfigure() {
    return present(vapidClePublique) && present(vapidClePrivee) && present(vapidSujet);
  }

  private static boolean present(String valeur) {
    return valeur != null && !valeur.isBlank();
  }
}
