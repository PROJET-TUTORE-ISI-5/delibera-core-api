package com.delibera.securite.service;

import com.delibera.securite.domaine.Cible;

/**
 * Contrôle d'accès d'une requête, au-delà de la permission (algorithme A8, SPEC M1 section 8) :
 * école de la cible, périmètre des affectations et, plus tard, qualité de membre du jury.
 *
 * <p>Les modules l'appellent depuis leurs services, après {@code @PreAuthorize}, quand l'objet
 * visé appartient à un cycle, un niveau ou une délibération. Appel interne : aucune route ne
 * l'expose, d'où l'absence de {@code @PreAuthorize}.
 */
public interface ControleAccesService {

  /**
   * Vérifie que l'utilisateur connecté a la permission sur la cible.
   *
   * <p>Refuse si le compte n'a pas d'école et que la permission n'est pas {@code ECOLE_GERER}
   * (BNF13), si la cible appartient à une autre école (BNF12), ou si aucune affectation valable
   * aujourd'hui n'accorde la permission sur un périmètre qui couvre la cible. Chaque refus est
   * journalisé ({@code REFUS_ACCES}), même si la transaction de l'appelant est annulée.
   *
   * @param cible objet visé ; {@code ecoleId} nul vaut l'école de l'utilisateur
   * @throws com.delibera.commun.erreur.AccesRefuseException {@code ACCES_REFUSE} (403)
   */
  void verifier(String permission, Cible cible);

  /**
   * Comme {@link #verifier}, sans exception ni journal : pour filtrer une liste aux objets que
   * l'utilisateur connecté peut voir. Faux sans utilisateur connecté.
   */
  boolean estAutorise(String permission, Cible cible);

  /**
   * Comptes actifs de l'école de la cible dont un rôle valable aujourd'hui accorde la permission
   * sur un périmètre qui la couvre (sans les qualités de jury) : pour prévenir, par exemple, les
   * gestionnaires d'un niveau (décision 0048).
   *
   * @param cible avec son école
   */
  java.util.List<Long> titulaires(String permission, Cible cible);
}
