package com.delibera.calcul.domaine;

import java.util.List;

/** Numérotation des rangs, à partir de 1, dans l'ordre de la liste. */
public final class Classement {

  private Classement() {}

  public static List<OptionRelevement> options(List<OptionRelevement> triees) {
    for (int i = 0; i < triees.size(); i++) {
      triees.get(i).classer(i + 1);
    }
    return List.copyOf(triees);
  }
}
