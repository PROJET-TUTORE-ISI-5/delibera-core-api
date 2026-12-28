package com.delibera.securite.service;

import com.delibera.securite.domaine.TypePerimetre;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Vues des comptes d'une école pour l'administrateur (CU12). Instants en UTC. */
public final class CompteVue {

  private CompteVue() {}

  /**
   * Ligne de la liste des utilisateurs.
   *
   * @param roles libellés des rôles valables aujourd'hui
   * @param partage vrai si le compte est aussi rattaché à une autre école (décision 0044)
   */
  public record Resume(Long id, String prenom, String nom, String email, StatutCompte statut,
      Instant derniereConnexion, List<String> roles, boolean partage) {}

  /**
   * Fiche d'un compte ([Proposition] du SPEC, section 9, validée).
   *
   * @param nbEchecs échecs consécutifs depuis la dernière connexion réussie
   * @param verrouilleJusqua fin du verrouillage ; nulle si le compte n'est pas verrouillé
   * @param sessionsOuvertes sessions ni fermées ni expirées
   * @param totpEnregistreLe enregistrement de l'application d'authentification ; nul sans
   * @param affectations toutes les affectations, échues comprises
   * @param jurys jurys où l'utilisateur est désigné, clôturés compris (M7)
   * @param partage vrai si le compte est aussi rattaché à une autre école (décision 0044)
   */
  public record Fiche(Long id, String prenom, String nom, String email, StatutCompte statut,
      Instant creeLe, Instant derniereConnexion, int nbEchecs, Instant verrouilleJusqua,
      int sessionsOuvertes, boolean doubleAuthentificationExigee, Instant totpEnregistreLe,
      List<Affectation> affectations, List<DesignationJury> jurys, boolean partage) {}

  /**
   * Affectation d'un rôle sur un périmètre.
   *
   * @param perimetreLibelle nom de l'école, du cycle ou « niveau · cycle » ; nul si le cycle ou
   *     le niveau n'existe plus
   * @param valide vraie si l'affectation vaut aujourd'hui (fuseau de l'école)
   */
  public record Affectation(Long id, Long roleId, String roleCode, String roleLibelle,
      TypePerimetre typePerimetre, Long perimetreId, String perimetreLibelle,
      LocalDate dateDebut, LocalDate dateFin, boolean valide) {}

  /** Affectation demandée par l'administrateur ; {@code perimetreId} nul pour {@code ECOLE}. */
  public record NouvelleAffectation(Long roleId, TypePerimetre typePerimetre, Long perimetreId,
      LocalDate dateDebut, LocalDate dateFin) {}
}
