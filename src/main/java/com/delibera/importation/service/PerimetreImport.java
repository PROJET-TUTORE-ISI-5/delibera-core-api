package com.delibera.importation.service;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.util.HashMap;
import java.util.Map;

/**
 * Périmètre d'import (A8) pour un fichier : la permission du type de données ({@code
 * DONNEES_IMPORTER}, {@code RATTRAPAGE_SAISIR}) est vérifiée sur le niveau des données, une fois
 * par niveau. Un refus est journalisé ({@code REFUS_ACCES}) par
 * {@link ControleAccesService} ; il ne fait que signaler les lignes concernées.
 */
final class PerimetreImport {

  private final ControleAccesService acces;
  private final String permission;
  private final Map<Long, Boolean> autorises = new HashMap<>();

  /** Périmètre de {@code DONNEES_IMPORTER}. */
  PerimetreImport(ControleAccesService acces) {
    this(acces, TypeDonneesImport.Permissions.DONNEES_IMPORTER);
  }

  PerimetreImport(ControleAccesService acces, String permission) {
    this.acces = acces;
    this.permission = permission;
  }

  /** Signale la ligne si le niveau est hors du périmètre ; ne fait rien pour un niveau nul. */
  void controler(Niveau niveau, String colonne, ControleLigne controle) {
    if (niveau != null && !autorises.computeIfAbsent(niveau.getId(), id -> autorise(niveau))) {
      controle.anomalie(colonne, CodesAnomalie.HORS_PERIMETRE, "Le niveau " + niveau.getCode()
          + " est hors de votre périmètre d'import.");
    }
  }

  private boolean autorise(Niveau niveau) {
    try {
      acces.verifier(permission,
          Cible.niveau(null, niveau.getCycle().getId(), niveau.getId()));
      return true;
    } catch (AccesRefuseException e) {
      return false;
    }
  }
}
