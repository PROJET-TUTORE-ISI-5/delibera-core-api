package com.delibera.notification.service;

import com.delibera.notification.config.PushProprietes;
import com.delibera.notification.domaine.CanalPush;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Envoi par le service push d'Expo (application mobile) : 100 messages au plus par requête. Un
 * ticket {@code DeviceNotRegistered} retire le jeton.
 */
@Component
class EnvoyeurExpo implements EnvoyeurPush {

  static final int LOT_MAX = 100;

  private final RestClient client;
  private final JsonMapper json;

  @Autowired
  EnvoyeurExpo(PushProprietes proprietes, JsonMapper json) {
    this(client(proprietes), json);
  }

  EnvoyeurExpo(RestClient client, JsonMapper json) {
    this.client = client;
    this.json = json;
  }

  private static RestClient client(PushProprietes proprietes) {
    RestClient.Builder b = RestClient.builder().baseUrl(proprietes.expoUrl())
        .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE);
    if (proprietes.expoJeton() != null && !proprietes.expoJeton().isBlank()) {
      b.defaultHeader("Authorization", "Bearer " + proprietes.expoJeton());
    }
    return b.build();
  }

  @Override
  public CanalPush canal() {
    return CanalPush.EXPO;
  }

  @Override
  public Set<String> envoyer(List<MessagePush> messages) {
    Set<String> refuses = new HashSet<>();
    for (int debut = 0; debut < messages.size(); debut += LOT_MAX) {
      List<MessagePush> lot = messages.subList(debut, Math.min(messages.size(),
          debut + LOT_MAX));
      List<Map<String, Object>> corps = new ArrayList<>();
      for (MessagePush m : lot) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("to", m.jeton());
        message.put("title", m.titre());
        message.put("body", m.corps());
        message.put("sound", "default");
        message.put("data", m.donnees());
        corps.add(message);
      }
      String texte = client.post().contentType(MediaType.APPLICATION_JSON)
          .body(json.writeValueAsString(corps)).retrieve().body(String.class);
      JsonNode reponse = texte == null ? null : json.readTree(texte);
      JsonNode tickets = reponse == null ? null : reponse.get("data");
      if (tickets == null || !tickets.isArray()) {
        continue;
      }
      for (int i = 0; i < tickets.size() && i < lot.size(); i++) {
        JsonNode details = tickets.get(i).path("details");
        if ("DeviceNotRegistered".equals(details.path("error").asString(""))) {
          refuses.add(lot.get(i).jeton());
        }
      }
    }
    return refuses;
  }
}
