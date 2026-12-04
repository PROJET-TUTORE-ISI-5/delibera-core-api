package com.delibera.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.delibera.notification.domaine.TypeCourriel;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class RenduCourrielTest {

  private final RenduCourriel rendu = new RenduCourriel();

  private static Map<String, Object> variables() {
    Map<String, Object> variables = new HashMap<>();
    variables.put("prenom", "Paul");
    variables.put("nomEcole", "Saint-Jean Ingénieur");
    variables.put("lien", "https://delibera.cm/activation?jeton=abc123");
    variables.put("validite", "72 heures");
    variables.put("verrouilleLe", "4 décembre 2026 à 10 h 00");
    variables.put("finVerrouillage", "4 décembre 2026 à 10 h 15");
    variables.put("lienMotDePasseOublie", "https://delibera.cm/mot-de-passe-oublie");
    return variables;
  }

  @ParameterizedTest
  @EnumSource(TypeCourriel.class)
  void chaqueTypeAUnModeleHtmlEtUnModeleTexte(TypeCourriel type) {
    RenduCourriel.Corps corps = rendu.rendre(type, variables());

    assertThat(corps.html()).contains("<html").contains("Paul").doesNotContain("${");
    assertThat(corps.texte()).contains("Paul").doesNotContain("<").doesNotContain("[[");
  }

  @Test
  void lActivationContientLeLienEtLEcole() {
    RenduCourriel.Corps corps = rendu.rendre(TypeCourriel.ACTIVATION, variables());

    assertThat(corps.html()).contains("href=\"https://delibera.cm/activation?jeton=abc123\"")
        .contains("Saint-Jean Ingénieur").contains("72 heures");
    assertThat(corps.texte()).contains("https://delibera.cm/activation?jeton=abc123")
        .contains("Saint-Jean Ingénieur");
  }

  @Test
  void lActivationSansEcoleNeLaMentionnePas() {
    Map<String, Object> variables = variables();
    variables.remove("nomEcole");

    RenduCourriel.Corps corps = rendu.rendre(TypeCourriel.ACTIVATION, variables);

    assertThat(corps.html()).contains("Un compte Délibéra vient d'être créé pour vous.");
    assertThat(corps.texte()).contains("Un compte Délibéra vient d'être créé pour vous.");
  }

  @Test
  void unPrenomContenantUnScriptEstEchappeDansLeHtml() {
    Map<String, Object> variables = variables();
    variables.put("prenom", "<script>alert(1)</script>");

    RenduCourriel.Corps corps = rendu.rendre(TypeCourriel.REINITIALISATION, variables);

    assertThat(corps.html()).doesNotContain("<script>").contains("&lt;script&gt;");
  }
}
