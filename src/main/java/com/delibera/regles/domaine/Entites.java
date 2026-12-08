package com.delibera.regles.domaine;

import com.delibera.commun.entite.EntiteBase;

/** Comparaison d'entités, sûre pour les proxys Hibernate. */
final class Entites {

  private Entites() {}

  /** Même objet, ou même identifiant lu par {@code getId()} ; deux absents sont égaux. */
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

  /** Identifiant, ou {@code null}. */
  static Long id(EntiteBase entite) {
    return entite == null ? null : entite.getId();
  }
}
