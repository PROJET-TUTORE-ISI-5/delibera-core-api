package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteBase;

/** Comparaison d'entités du référentiel, sûre pour les proxys Hibernate. */
final class Entites {

  private Entites() {}

  /**
   * Même objet, ou même identifiant lu par {@code getId()} : un proxy Hibernate n'a pas ses champs
   * renseignés, et deux objets pas encore enregistrés ne sont égaux qu'à eux-mêmes.
   */
  static boolean meme(EntiteBase a, EntiteBase b) {
    if (a == b) {
      return true;
    }
    if (a == null || b == null) {
      return false;
    }
    Long id = a.getId();
    return id != null && id.equals(b.getId());
  }
}
