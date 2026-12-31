package com.delibera.documents.service;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Feuille imprimable des codes d'activation du portail étudiant (décision 0048), pour le module
 * M10. Rien n'est conservé : les codes en clair n'existent que dans ce PDF.
 */
@Component
public class FeuilleCodesAcces {

  private static final String MODELE = "codes-acces";

  private final RenduPdf rendu;

  FeuilleCodesAcces(RenduPdf rendu) {
    this.rendu = rendu;
  }

  /** Une ligne de la feuille. */
  public record Ligne(String matricule, String nom, String prenom, String code) {}

  /**
   * @param expireLe date d'expiration lisible, par exemple {@code 28/01/2027}
   */
  public record Feuille(String ecole, String sigle, String codeEcole, String annee, String niveau,
      String expireLe, List<Ligne> lignes) {}

  public byte[] pdf(Feuille feuille) {
    return rendu.pdf(RenduPdf.modele(MODELE, feuille.sigle()), Map.of("d", feuille));
  }
}
