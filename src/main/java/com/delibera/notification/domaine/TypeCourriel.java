package com.delibera.notification.domaine;

/**
 * Types de courriels envoyés par la plateforme (SPEC M10, section 2 ; maquettes Figma « Modèles
 * des e-mails »). Chaque type a trois modèles Thymeleaf dans {@code modeles-courriel/} :
 * {@code <modele>.objet.txt} (objet), {@code <modele>.html} et {@code <modele>.txt}.
 *
 * <p>Variables communes : {@code nomComplet}, {@code email} (adresse du compte, rappelée dans le
 * message), {@code nomEcole} et {@code sigleEcole} (facultatifs : absents pour un compte de la
 * plateforme). Les dates et heures sont fournies déjà mises en forme dans le fuseau de l'école,
 * par exemple « 4 décembre 2026 à 10 h 12 » ou « 10 h 42 ».
 */
public enum TypeCourriel {
  /** Variables propres : {@code lien}, {@code dateLimite}, {@code doubleAuthentification}. */
  ACTIVATION("activation"),
  /** Variables propres : {@code lien}, {@code demandeLe}, {@code heureLimite}. */
  REINITIALISATION("reinitialisation"),
  /**
   * Code de connexion d'un compte sans application d'authentification (décision 0038). Variables
   * propres : {@code code}, {@code demandeLe}, {@code heureLimite}.
   */
  CODE_CONNEXION("code-connexion"),
  /** Variables propres : {@code verrouilleLe}, {@code heureFin}, {@code lienMotDePasseOublie}. */
  COMPTE_VERROUILLE("compte-verrouille"),
  /**
   * Désignation dans un jury (CU17). Variables propres : {@code qualite} (« président » ou
   * « membre »), {@code president} (booléen), {@code niveau}, {@code annee}, {@code lien}.
   */
  DESIGNATION_JURY("designation-jury"),
  /**
   * Invitation d'un compte existant dans une autre école (décision 0044). {@code nomEcole} et
   * {@code sigleEcole} désignent l'école qui invite. Variables propres : {@code lien},
   * {@code dateLimite}.
   */
  INVITATION_ECOLE("invitation-ecole");

  private final String modele;

  TypeCourriel(String modele) {
    this.modele = modele;
  }

  public String modele() {
    return modele;
  }
}
