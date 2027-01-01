package com.delibera.securite.service;

import com.delibera.securite.domaine.TypePerimetre;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Compte de l'utilisateur connecté ({@code GET /api/v1/moi}) : menu du client, « Vos accès » et
 * « Mon compte ». Les instants sont en UTC.
 *
 * @param ecole école active de la session (décision 0044) ; nulle pour l'administrateur de la
 *     plateforme
 * @param roles affectations valables aujourd'hui, dans le fuseau de l'école
 * @param permissions codes accordés par ces affectations, sans tenir compte du périmètre (pour
 *     afficher le menu ; chaque requête reste contrôlée par le serveur)
 * @param jurys jurys où l'utilisateur est désigné, clôturés compris (M7)
 * @param autresEcoles autres écoles accessibles, par nom, vers lesquelles changer (décision 0044)
 */
public record CompteCourant(Long id, String prenom, String nom, String email, Instant creeLe,
    Ecole ecole, boolean administrateurPlateforme, List<Affectation> roles,
    List<String> permissions, List<DesignationJury> jurys, Instant motDePasseModifieLe,
    DoubleAuthentification doubleAuthentification, List<Ecole> autresEcoles) {

  /**
   * École du compte.
   *
   * @param code code de l'école, qui donne son adresse (décision 0053)
   * @param adresse adresse de son espace web ({@code https://<code>.delibera.space}) ; nulle sans
   *     modèle d'adresse configuré ou pour un ancien code qui ne peut pas servir d'adresse
   */
  public record Ecole(Long id, String nom, String sigle, String code, String adresse) {}

  /** Rôle affecté sur un périmètre, avec ses dates de validité (fin nulle : sans limite). */
  public record Affectation(String code, String libelle, Perimetre perimetre,
      LocalDate dateDebut, LocalDate dateFin) {}

  /**
   * Périmètre d'une affectation.
   *
   * @param id nul pour {@code ECOLE}
   * @param libelle nom de l'école, du cycle, ou « Ing 3 · Ingénieur » pour un niveau ; nul si le
   *     cycle ou le niveau n'existe plus
   */
  public record Perimetre(TypePerimetre type, Long id, String libelle) {}

  /**
   * @param exigee l'école exige la double authentification (jamais pour l'administrateur de la
   *     plateforme)
   * @param enregistreeLe confirmation de l'application d'authentification ; nulle sans application
   */
  public record DoubleAuthentification(boolean exigee, Instant enregistreeLe) {}
}
