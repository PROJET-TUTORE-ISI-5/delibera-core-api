package com.delibera.ecole.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Contrôle et nettoyage du logo (décision 0034). */
class ControleLogoTest {

  static byte[] png(int largeur, int hauteur) {
    try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
      ImageIO.write(new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB), "png",
          sortie);
      return sortie.toByteArray();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  static byte[] svg(String contenu) {
    return contenu.getBytes(StandardCharsets.UTF_8);
  }

  private static String code(Runnable action) {
    try {
      action.run();
      return null;
    } catch (RegleMetierException e) {
      return e.getCode();
    }
  }

  @Test
  void unPngCarreEstAccepteTelQuel() {
    byte[] png = png(64, 64);
    Logo logo = ControleLogo.controler(png);
    assertThat(logo.type()).isEqualTo(Logo.PNG);
    assertThat(logo.contenu()).isEqualTo(png);
  }

  @Test
  void unFichierInvalideTropGrosOuNonCarreEstRefuse() {
    assertThat(code(() -> ControleLogo.controler(png(64, 32)))).isEqualTo("LOGO_NON_CARRE");
    assertThat(code(() -> ControleLogo.controler(new byte[ControleLogo.TAILLE_MAX + 1])))
        .isEqualTo("LOGO_TROP_VOLUMINEUX");
    assertThat(code(() -> ControleLogo.controler("GIF89a...".getBytes(StandardCharsets.UTF_8))))
        .isEqualTo("LOGO_FORMAT_INVALIDE");
    assertThat(code(() -> ControleLogo.controler(new byte[0]))).isEqualTo("LOGO_FORMAT_INVALIDE");
    // Un PNG tronqué (en-tête seul) ne passe pas
    byte[] tronque = java.util.Arrays.copyOf(png(64, 64), 40);
    assertThat(code(() -> ControleLogo.controler(tronque))).isEqualTo("LOGO_FORMAT_INVALIDE");
    // Un fichier qui se dit SVG mais n'est pas du SVG
    assertThat(code(() -> ControleLogo.controler(svg("<html><body/></html>"))))
        .isEqualTo("LOGO_FORMAT_INVALIDE");
  }

  @Test
  void unPngImmenseEstRefuseSansEtreDecode() {
    byte[] png = png(1, 1);
    // Largeur et hauteur de l'en-tête IHDR passées à 50 000 px
    for (int i : new int[] {16, 20}) {
      png[i] = 0;
      png[i + 1] = 0;
      png[i + 2] = (byte) 0xC3;
      png[i + 3] = 0x50;
    }
    assertThat(code(() -> ControleLogo.controler(png))).isEqualTo("LOGO_TROP_VOLUMINEUX");
  }

  @Test
  void unSvgCarreEstNettoyeDeSesScriptsEtDeSesRessourcesExternes() {
    String depose = """
        <svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink"
             viewBox="0 0 100 100" onload="alert(1)">
          <script>alert(2)</script>
          <style>@import url(https://exemple.test/x.css);</style>
          <defs><linearGradient id="g"><stop offset="0" stop-color="#2f5ae5"/></linearGradient>
          </defs>
          <rect id="fond" width="100" height="100" fill="url(#g)" onclick="alert(3)"/>
          <circle cx="50" cy="50" r="20" fill="url(https://exemple.test/f)"
                  style="fill:red;background:url(https://exemple.test/b)"/>
          <a xlink:href="javascript:alert(4)"><path d="M0 0L10 10"/></a>
          <image xlink:href="https://exemple.test/i.png" width="10" height="10"/>
          <foreignObject><div xmlns="http://www.w3.org/1999/xhtml">x</div></foreignObject>
          <use xlink:href="#fond"/>
          <use xlink:href="https://exemple.test/s.svg#a"/>
          <text x="10" y="90">SJI</text>
        </svg>
        """;
    Logo logo = ControleLogo.controler(svg(depose));
    String propre = new String(logo.contenu(), StandardCharsets.UTF_8);

    assertThat(logo.type()).isEqualTo(Logo.SVG);
    assertThat(propre).contains("viewBox=\"0 0 100 100\"").contains("fill=\"url(#g)\"")
        .contains("<text").contains("SJI").contains("xlink:href=\"#fond\"")
        .doesNotContain("script").doesNotContain("onload").doesNotContain("onclick")
        .doesNotContain("alert").doesNotContain("exemple.test").doesNotContain("<style")
        .doesNotContain("<image").doesNotContain("foreignObject").doesNotContain("<a ")
        .doesNotContain("javascript");
    // Le SVG nettoyé se lit et se rend
    assertThat(ControleLogo.enPng(logo, 32)).isNotEmpty();
  }

  @Test
  void unSvgNonCarreOuAvecDtdEstRefuse() {
    assertThat(code(() -> ControleLogo.controler(svg(
        "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 200 100\"/>"))))
        .isEqualTo("LOGO_NON_CARRE");
    assertThat(code(() -> ControleLogo.controler(svg(
        "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"40\" height=\"40\"/>")))).isNull();
    assertThat(code(() -> ControleLogo.controler(svg(
        "<svg xmlns=\"http://www.w3.org/2000/svg\"/>")))).isEqualTo("LOGO_NON_CARRE");
    // Entité externe (XXE) : la DTD est refusée avant toute résolution
    assertThat(code(() -> ControleLogo.controler(svg("""
        <?xml version="1.0"?>
        <!DOCTYPE svg [<!ENTITY x SYSTEM "file:///etc/passwd">]>
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 10 10"><text>&x;</text></svg>
        """)))).isEqualTo("LOGO_FORMAT_INVALIDE");
  }

  @Test
  void unSvgEstRenduEnPngCarrePourLesCourriels() throws IOException {
    Logo logo = ControleLogo.controler(svg(
        "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 10 10\">"
            + "<rect width=\"10\" height=\"10\" fill=\"#2f5ae5\"/></svg>"));
    BufferedImage image = ImageIO.read(new ByteArrayInputStream(ControleLogo.enPng(logo, 72)));
    assertThat(image.getWidth()).isEqualTo(72);
    assertThat(image.getHeight()).isEqualTo(72);
    byte[] png = png(16, 16);
    assertThat(ControleLogo.enPng(new Logo(png, Logo.PNG), 72)).isEqualTo(png);
  }

  @Test
  void leNomDuFichierPerdSonChemin() {
    assertThat(LogosEcole.nom("C:\\Users\\x\\logo.svg")).isEqualTo("logo.svg");
    assertThat(LogosEcole.nom("../../etc/logo.png")).isEqualTo("logo.png");
    assertThat(LogosEcole.nom(null)).isEqualTo("logo");
  }

  @Test
  void leContenuNEstPasPartage() {
    byte[] png = png(8, 8);
    Logo logo = new Logo(png, Logo.PNG);
    png[0] = 0;
    assertThatThrownBy(() -> {
      throw new IllegalStateException(String.valueOf(logo.contenu()[0]));
    }).hasMessage(String.valueOf((byte) 0x89));
  }
}
