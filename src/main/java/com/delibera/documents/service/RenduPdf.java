package com.delibera.documents.service;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.svgsupport.BatikSVGDrawer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * Met en page les documents (décision 0025) : un modèle Thymeleaf (XHTML et CSS paginé) rendu en
 * PDF par OpenHTMLtoPDF. Le modèle de l'école, {@code modeles-documents/<sigle>/<nom>.html}, est
 * pris s'il existe ; sinon le modèle par défaut {@code modeles-documents/<nom>.html}, tiré des
 * maquettes Figma.
 */
@Component
class RenduPdf {

  private static final String DOSSIER = "modeles-documents/";

  private final SpringTemplateEngine moteur = new SpringTemplateEngine();

  RenduPdf() {
    ClassLoaderTemplateResolver resolveur = new ClassLoaderTemplateResolver();
    resolveur.setPrefix(DOSSIER);
    resolveur.setSuffix(".html");
    resolveur.setTemplateMode(TemplateMode.HTML);
    resolveur.setCharacterEncoding(StandardCharsets.UTF_8.name());
    resolveur.setCacheable(true);
    moteur.addTemplateResolver(resolveur);
  }

  /** Nom du modèle retenu pour cette école : le sien s'il existe, sinon celui par défaut. */
  static String modele(String nom, String sigleEcole) {
    if (sigleEcole != null && sigleEcole.matches("[A-Za-z0-9_-]+")
        && new ClassPathResource(DOSSIER + sigleEcole + "/" + nom + ".html").exists()) {
      return sigleEcole + "/" + nom;
    }
    return nom;
  }

  /** HTML du document, variables échappées par Thymeleaf. */
  String html(String modele, Map<String, Object> variables) {
    return moteur.process(modele, new Context(Locale.FRENCH, variables));
  }

  /** PDF du document. */
  byte[] pdf(String modele, Map<String, Object> variables) {
    String html = html(modele, variables);
    try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
      PdfRendererBuilder constructeur = new PdfRendererBuilder();
      constructeur.useFastMode();
      // Logo SVG de l'école (décision 0034), déjà nettoyé ; aucune ressource externe.
      constructeur.useSVGDrawer(new BatikSVGDrawer());
      constructeur.withHtmlContent(html, null);
      constructeur.toStream(sortie);
      constructeur.run();
      return sortie.toByteArray();
    } catch (IOException e) {
      throw new UncheckedIOException("Mise en page du document impossible.", e);
    }
  }
}
