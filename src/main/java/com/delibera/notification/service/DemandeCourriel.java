package com.delibera.notification.service;

import com.delibera.notification.domaine.TypeCourriel;
import java.util.Map;
import java.util.Objects;

/**
 * Demande d'envoi d'un courriel (décision 0005).
 *
 * @param destinataire adresse e-mail du destinataire
 * @param type type de courriel : fixe l'objet et les modèles
 * @param variables variables du modèle (voir {@link TypeCourriel}) ; valeurs simples (texte,
 *     nombres), dates déjà mises en forme. Jamais de note ni de décision.
 */
public record DemandeCourriel(String destinataire, TypeCourriel type, Map<String, Object> variables) {

  public DemandeCourriel {
    Objects.requireNonNull(destinataire, "destinataire");
    Objects.requireNonNull(type, "type");
    variables = variables == null ? Map.of() : Map.copyOf(variables);
  }
}
