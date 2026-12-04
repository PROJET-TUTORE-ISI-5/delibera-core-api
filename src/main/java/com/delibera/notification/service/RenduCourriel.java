package com.delibera.notification.service;

import com.delibera.notification.domaine.TypeCourriel;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * Produit le corps HTML et le corps texte d'un courriel à partir des modèles Thymeleaf de
 * {@code src/main/resources/modeles-courriel/}. Les variables sont échappées par Thymeleaf.
 *
 * <p>Moteur propre au module (expressions SpEL), distinct de celui que Spring Boot prépare pour
 * des pages web.
 */
@Component
class RenduCourriel {

  /** Corps d'un courriel, envoyés ensemble en {@code multipart/alternative}. */
  record Corps(String texte, String html) {}

  private final SpringTemplateEngine moteur = new SpringTemplateEngine();

  RenduCourriel() {
    moteur.addTemplateResolver(resolveur(TemplateMode.HTML, "*.html", 1));
    moteur.addTemplateResolver(resolveur(TemplateMode.TEXT, "*.txt", 2));
  }

  Corps rendre(TypeCourriel type, Map<String, Object> variables) {
    Context contexte = new Context(Locale.FRENCH, variables);
    return new Corps(
        moteur.process(type.modele() + ".txt", contexte),
        moteur.process(type.modele() + ".html", contexte));
  }

  private static ClassLoaderTemplateResolver resolveur(TemplateMode mode, String motif,
      int ordre) {
    ClassLoaderTemplateResolver resolveur = new ClassLoaderTemplateResolver();
    resolveur.setPrefix("modeles-courriel/");
    resolveur.setTemplateMode(mode);
    resolveur.setResolvablePatterns(Set.of(motif));
    resolveur.setCharacterEncoding(StandardCharsets.UTF_8.name());
    resolveur.setCheckExistence(true);
    resolveur.setCacheable(true);
    resolveur.setOrder(ordre);
    return resolveur;
  }
}
