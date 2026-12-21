package com.delibera.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.delibera.notification.domaine.TypeCourriel;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Rendu des modèles, d'après les maquettes Figma « Modèles des e-mails (HTML et texte brut) ». */
class RenduCourrielTest {

  private final RenduCourriel rendu = new RenduCourriel();

  private static Map<String, Object> variables() {
    Map<String, Object> variables = new HashMap<>();
    variables.put("nomComplet", "Joseph Nana");
    variables.put("email", "j.nana@sji.test");
    variables.put("nomEcole", "Saint Jean Ingénieur");
    variables.put("sigleEcole", "SJI");
    variables.put("lien", "https://delibera.cm/app/activation?jeton=8f3ca91d");
    variables.put("dateLimite", "1er décembre 2026 à 9 h 14");
    variables.put("doubleAuthentification", true);
    variables.put("demandeLe", "4 décembre 2026 à 10 h 12");
    variables.put("heureLimite", "10 h 42");
    variables.put("verrouilleLe", "4 décembre 2026 à 10 h 27");
    variables.put("heureFin", "10 h 42");
    variables.put("lienMotDePasseOublie", "https://delibera.cm/app/mot-de-passe-oublie");
    variables.put("qualite", "membre");
    variables.put("president", false);
    variables.put("niveau", "Ingénieur 1 (ING1)");
    variables.put("annee", "2026-2027");
    return variables;
  }

  @Test
  void laDesignationDansUnJuryDonneLaQualiteEtLesDroitsDuPresident() {
    Map<String, Object> variables = variables();
    variables.put("qualite", "président");
    variables.put("president", true);
    variables.put("lien", "https://delibera.cm/app/deliberations/7");

    RenduCourriel.Corps corps = rendu.rendre(TypeCourriel.DESIGNATION_JURY, variables);

    assertThat(corps.objet())
        .isEqualTo("Vous êtes désigné président du jury de Ingénieur 1 (ING1), 2026-2027");
    assertThat(corps.html()).contains("href=\"https://delibera.cm/app/deliberations/7\"")
        .contains("ouvrir la séance, valider la délibération");
    assertThat(corps.texte())
        .contains("Vous êtes désigné président du jury de la délibération Ingénieur 1 (ING1), "
            + "année 2026-2027.")
        .contains("ouvrir la séance, valider la délibération et autoriser une réouverture")
        .contains("https://delibera.cm/app/deliberations/7");
  }

  @ParameterizedTest
  @EnumSource(TypeCourriel.class)
  void chaqueTypeAUnObjetUnHtmlEtUnTexteSansExpressionRestante(TypeCourriel type) {
    RenduCourriel.Corps corps = rendu.rendre(type, variables());

    assertThat(corps.objet()).isNotBlank().doesNotContain("[[").doesNotContain("\n");
    assertThat(corps.html()).contains("<html").contains("Bonjour").contains("Joseph Nana")
        .contains("j.nana@sji.test").contains("Saint Jean Ingénieur").contains(">SJI<")
        .doesNotContain("${").doesNotContain(" th:");
    assertThat(corps.texte()).contains("Bonjour Joseph Nana,").doesNotContain("<")
        .doesNotContain("[[").doesNotContain("[#")
        .contains("Message automatique envoyé par Délibéra pour Saint Jean Ingénieur.");
  }

  @Test
  void lActivationReprendLaMaquette() {
    RenduCourriel.Corps corps = rendu.rendre(TypeCourriel.ACTIVATION, variables());

    assertThat(corps.objet()).isEqualTo("Activez votre compte Délibéra – Saint Jean Ingénieur");
    assertThat(corps.html()).contains("Activez votre compte")
        .contains("href=\"https://delibera.cm/app/activation?jeton=8f3ca91d\"")
        .contains("Activer mon compte")
        .contains("Lien valable 72 heures, jusqu’au <span>1er décembre 2026 à 9 h 14</span>")
        .contains("exige la double authentification");
    assertThat(corps.texte())
        .contains("L’administrateur de Saint Jean Ingénieur a créé votre compte Délibéra "
            + "(j.nana@sji.test).")
        .contains("https://delibera.cm/app/activation?jeton=8f3ca91d")
        .contains("Ce lien est valable 72 heures, jusqu’au 1er décembre 2026 à 9 h 14")
        .contains("Saint Jean Ingénieur exige la double authentification");
  }

  @Test
  void sansDoubleAuthentificationLeParagrapheDisparait() {
    Map<String, Object> variables = variables();
    variables.put("doubleAuthentification", false);

    RenduCourriel.Corps corps = rendu.rendre(TypeCourriel.ACTIVATION, variables);

    assertThat(corps.html()).doesNotContain("double authentification");
    assertThat(corps.texte()).doesNotContain("double authentification");
  }

  @Test
  void sansEcoleLeCourrielEstCeluiDeLaPlateforme() {
    Map<String, Object> variables = variables();
    variables.remove("nomEcole");
    variables.remove("sigleEcole");
    variables.put("doubleAuthentification", false);

    RenduCourriel.Corps corps = rendu.rendre(TypeCourriel.ACTIVATION, variables);

    assertThat(corps.objet()).isEqualTo("Activez votre compte Délibéra");
    assertThat(corps.html()).contains("Votre compte Délibéra (<span>j.nana@sji.test</span>) a été créé.")
        .contains("Message automatique envoyé par Délibéra. Ne répondez pas");
    assertThat(corps.texte()).contains("Votre compte Délibéra (j.nana@sji.test) a été créé.")
        .contains("Message automatique envoyé par Délibéra. Ne répondez pas")
        .doesNotContain("pour null");
    assertThat(RenduCourriel.nomExpediteur(variables)).isEqualTo("Délibéra");
  }

  @Test
  void laReinitialisationEtLeVerrouillageReprennentLesMaquettes() {
    RenduCourriel.Corps reinitialisation = rendu.rendre(TypeCourriel.REINITIALISATION, variables());
    RenduCourriel.Corps verrouillage = rendu.rendre(TypeCourriel.COMPTE_VERROUILLE, variables());

    assertThat(reinitialisation.objet()).isEqualTo("Réinitialisation de votre mot de passe Délibéra");
    assertThat(reinitialisation.texte())
        .contains("le 4 décembre 2026 à 10 h 12.")
        .contains("Ce lien est valable 30 minutes, jusqu’à 10 h 42, et ne sert qu’une fois.");
    assertThat(verrouillage.objet()).isEqualTo("Votre compte Délibéra est verrouillé pour 15 minutes");
    assertThat(verrouillage.texte())
        .contains("a été verrouillé le 4 décembre 2026 à 10 h 27. Il se déverrouillera tout seul "
            + "à 10 h 42")
        .contains("https://delibera.cm/app/mot-de-passe-oublie");
    assertThat(verrouillage.html()).contains("Mot de passe oublié ?").contains("C’était vous ?");
  }

  @Test
  void leNomDExpediteurPorteLEcole() {
    assertThat(RenduCourriel.nomExpediteur(variables()))
        .isEqualTo("Délibéra pour Saint Jean Ingénieur");
  }

  @Test
  void unNomContenantUnScriptEstEchappeDansLeHtml() {
    Map<String, Object> variables = variables();
    variables.put("nomComplet", "<script>alert(1)</script>");

    RenduCourriel.Corps corps = rendu.rendre(TypeCourriel.REINITIALISATION, variables);

    assertThat(corps.html()).doesNotContain("<script>").contains("&lt;script&gt;");
  }
}
