package com.delibera.notification.domaine;

/**
 * Types de courriels envoyés par la plateforme (SPEC M10, section 2). Chaque type a son objet et
 * ses deux modèles Thymeleaf, {@code modeles-courriel/<modele>.html} et {@code .txt}.
 *
 * <p>{@code DESIGNATION_JURY} viendra avec CU17.
 */
public enum TypeCourriel {
  /** Variables : {@code prenom}, {@code nomEcole} (facultatif), {@code lien}, {@code validite}. */
  ACTIVATION("Activez votre compte Délibéra", "activation"),
  /** Variables : {@code prenom}, {@code lien}, {@code validite}. */
  REINITIALISATION("Réinitialisation de votre mot de passe Délibéra", "reinitialisation"),
  /**
   * Variables : {@code prenom}, {@code verrouilleLe}, {@code finVerrouillage} (déjà mises en forme
   * dans le fuseau de l'école), {@code lienMotDePasseOublie}.
   */
  COMPTE_VERROUILLE("Votre compte Délibéra est verrouillé", "compte-verrouille");

  private final String objet;
  private final String modele;

  TypeCourriel(String objet, String modele) {
    this.objet = objet;
    this.modele = modele;
  }

  public String objet() {
    return objet;
  }

  public String modele() {
    return modele;
  }
}
