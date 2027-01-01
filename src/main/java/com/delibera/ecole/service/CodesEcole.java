package com.delibera.ecole.service;

import com.delibera.commun.erreur.RegleMetierException;
import java.util.Locale;
import java.util.Set;

/**
 * Code d'une école, qui donne aussi l'adresse de son espace web : {@code <code>.delibera.space},
 * en minuscules (décision 0053). Un nom d'hôte n'admet que des lettres, des chiffres et « - »,
 * sans « - » au début ni à la fin.
 */
public final class CodesEcole {

  /** Format d'un nouveau code : de 2 à 20 lettres, chiffres ou « - ». */
  public static final String FORMAT = "[A-Za-z0-9][A-Za-z0-9-]{0,18}[A-Za-z0-9]";

  /** Codes réservés aux adresses de la plateforme. */
  public static final Set<String> RESERVES = Set.of("WWW", "API", "UI", "APP", "ADMIN", "MAIL");

  private CodesEcole() {}

  /** Code tel qu'il est enregistré : sans espaces autour, en majuscules. */
  public static String normaliser(String code) {
    return code == null ? "" : code.strip().toUpperCase(Locale.ROOT);
  }

  /** Vrai si le code peut servir d'adresse ; faux pour un ancien code avec « _ » ou réservé. */
  public static boolean utilisableEnAdresse(String code) {
    return code != null && code.matches(FORMAT)
        && !RESERVES.contains(code.toUpperCase(Locale.ROOT));
  }

  /** Sous-domaine de l'école : son code en minuscules. */
  public static String sousDomaine(String code) {
    return code.toLowerCase(Locale.ROOT);
  }

  /**
   * Vérifie un nouveau code, déjà normalisé.
   *
   * @throws RegleMetierException {@code CODE_ECOLE_INVALIDE} ou {@code CODE_ECOLE_RESERVE}
   */
  static void exigerUtilisable(String code) {
    if (!code.matches(FORMAT)) {
      throw new RegleMetierException("CODE_ECOLE_INVALIDE",
          "Le code compte de 2 à 20 lettres, chiffres ou « - », sans « - » au début ni à la fin.");
    }
    if (RESERVES.contains(code)) {
      throw new RegleMetierException("CODE_ECOLE_RESERVE",
          "Le code " + code + " est réservé aux adresses de la plateforme.");
    }
  }
}
