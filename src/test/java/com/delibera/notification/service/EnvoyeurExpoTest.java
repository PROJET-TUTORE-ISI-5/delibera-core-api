package com.delibera.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.delibera.notification.service.EnvoyeurPush.MessagePush;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

class EnvoyeurExpoTest {

  private static final String URL = "https://expo.exemple.test/push";

  private MockRestServiceServer serveur;
  private EnvoyeurExpo envoyeur;

  @BeforeEach
  void preparer() {
    RestClient.Builder fabrique = RestClient.builder().baseUrl(URL);
    serveur = MockRestServiceServer.bindTo(fabrique).build();
    envoyeur = new EnvoyeurExpo(fabrique.build(), JsonMapper.builder().build());
  }

  @Test
  void envoieTitreTexteEtRepereEtRetireLesAppareilsDesinscrits() {
    // Étant donné deux appareils, dont un qu'Expo ne connaît plus
    serveur.expect(requestTo(URL)).andExpect(method(HttpMethod.POST))
        .andExpect(content().json("""
            [{"to":"ExponentPushToken[a]","title":"Séance ouverte","body":"Texte",
              "sound":"default","data":{"deliberationId":12}},
             {"to":"ExponentPushToken[b]"}]"""))
        .andRespond(withSuccess("""
            {"data":[{"status":"ok","id":"1"},
                     {"status":"error","message":"absent",
                      "details":{"error":"DeviceNotRegistered"}}]}""",
            MediaType.APPLICATION_JSON));

    // Alors le jeton refusé est rendu, à retirer
    assertThat(envoyeur.envoyer(List.of(message("ExponentPushToken[a]"),
        message("ExponentPushToken[b]")))).containsExactly("ExponentPushToken[b]");
    serveur.verify();
  }

  @Test
  void decoupeLesEnvoisParCentEtLaisseRemonterUnePanne() {
    serveur.expect(requestTo(URL)).andRespond(withSuccess("{\"data\":[]}",
        MediaType.APPLICATION_JSON));
    serveur.expect(requestTo(URL)).andRespond(withServerError());

    List<MessagePush> messages = IntStream.range(0, EnvoyeurExpo.LOT_MAX + 1)
        .mapToObj(i -> message("ExponentPushToken[" + i + "]")).toList();
    assertThatThrownBy(() -> envoyeur.envoyer(messages)).isInstanceOf(RuntimeException.class);
    serveur.verify();
  }

  private static MessagePush message(String jeton) {
    return new MessagePush(jeton, null, null, "Séance ouverte", "Texte",
        Map.of("deliberationId", 12));
  }
}
