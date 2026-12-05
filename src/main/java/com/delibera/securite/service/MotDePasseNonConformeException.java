package com.delibera.securite.service;

import com.delibera.commun.erreur.ExceptionMetier;
import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * Le mot de passe choisi ne respecte pas la politique (422). La réponse liste les règles non
 * respectées ({@code reglesNonRespectees}), pour que le client les coche comme sur les maquettes.
 */
public class MotDePasseNonConformeException extends ExceptionMetier {

  public MotDePasseNonConformeException(List<String> reglesNonRespectees) {
    super(HttpStatus.UNPROCESSABLE_CONTENT, "Mot de passe non conforme",
        "MOT_DE_PASSE_NON_CONFORME", "Le mot de passe ne respecte pas toutes les règles.");
    ajouterPropriete("reglesNonRespectees", List.copyOf(reglesNonRespectees));
  }
}
