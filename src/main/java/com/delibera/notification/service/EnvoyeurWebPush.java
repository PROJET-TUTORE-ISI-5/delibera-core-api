package com.delibera.notification.service;

import com.delibera.notification.config.PushProprietes;
import com.delibera.notification.domaine.CanalPush;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Envoi Web Push (navigateurs, décision 0051) : message chiffré pour l'abonnement, signé VAPID.
 * Une réponse 404 ou 410 retire l'abonnement. Sans configuration VAPID, rien ne part.
 */
@Component
class EnvoyeurWebPush implements EnvoyeurPush {

  /** Durée de vie du message chez le service push s'il ne peut le remettre aussitôt. */
  static final String TTL = String.valueOf(Duration.ofHours(24).toSeconds());

  private final PushProprietes proprietes;
  private final JsonMapper json;
  private final HttpClient http;
  private final Clock horloge;

  @Autowired
  EnvoyeurWebPush(PushProprietes proprietes, JsonMapper json) {
    this(proprietes, json, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NEVER).build(), Clock.systemUTC());
  }

  EnvoyeurWebPush(PushProprietes proprietes, JsonMapper json, HttpClient http, Clock horloge) {
    this.proprietes = proprietes;
    this.json = json;
    this.http = http;
    this.horloge = horloge;
  }

  @Override
  public CanalPush canal() {
    return CanalPush.WEB;
  }

  @Override
  public Set<String> envoyer(List<MessagePush> messages) {
    Set<String> refuses = new HashSet<>();
    if (!proprietes.webPushConfigure()) {
      return refuses;
    }
    for (MessagePush m : messages) {
      if (!ServicesWebPush.admis(m.jeton())) {
        refuses.add(m.jeton());
        continue;
      }
      try {
        int statut = poster(m);
        if (statut == 404 || statut == 410) {
          refuses.add(m.jeton());
        }
      } catch (java.io.IOException | java.security.GeneralSecurityException e) {
        throw new IllegalStateException("Envoi Web Push impossible", e);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException("Envoi Web Push interrompu", e);
      }
    }
    return refuses;
  }

  private int poster(MessagePush m) throws java.io.IOException, InterruptedException,
      java.security.GeneralSecurityException {
    Map<String, Object> charge = new LinkedHashMap<>();
    charge.put("titre", m.titre());
    charge.put("corps", m.corps());
    charge.putAll(m.donnees());
    byte[] corps = ChiffrementWebPush.chiffrer(json.writeValueAsBytes(charge), m.cleP256dh(),
        m.cleAuth());
    HttpRequest requete = HttpRequest.newBuilder(URI.create(m.jeton()))
        .timeout(Duration.ofSeconds(10))
        .header("Content-Encoding", "aes128gcm")
        .header("Content-Type", "application/octet-stream")
        .header("TTL", TTL)
        .header("Urgency", "normal")
        .header("Authorization", ChiffrementWebPush.autorisation(m.jeton(),
            proprietes.vapidClePublique(), proprietes.vapidClePrivee(),
            proprietes.vapidSujet(), horloge.instant()))
        .POST(HttpRequest.BodyPublishers.ofByteArray(corps))
        .build();
    return http.send(requete, HttpResponse.BodyHandlers.discarding()).statusCode();
  }
}
