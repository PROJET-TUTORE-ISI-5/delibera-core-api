package com.delibera.audit.service;

import com.delibera.audit.domaine.JournalAudit;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;

/** Classeur XLSX du journal (SPEC, section 9) : une feuille, une ligne par entrée. */
final class ClasseurJournal {

  static final List<String> COLONNES = List.of("Date et heure", "Auteur", "Adresse IP",
      "Code de l'action", "Action", "Entité", "Identifiant", "Délibération", "Objet", "Motif",
      "Ancienne valeur", "Nouvelle valeur");

  /** Une cellule Excel contient au plus 32 767 caractères. */
  static final int CELLULE_MAX = 32_767;

  private static final String FORMAT_DATE = "dd/mm/yyyy hh:mm:ss";
  private static final int LARGEUR_DATE = 20;
  private static final int LARGEUR_ACTION = 30;
  private static final int LARGEUR_OBJET = 50;

  private ClasseurJournal() {}

  /**
   * @param noms auteurs connus, par identifiant
   * @param zone fuseau de l'école, pour les dates
   */
  static byte[] ecrire(List<JournalAudit> entrees, Map<Long, String> noms, ZoneId zone) {
    ByteArrayOutputStream sortie = new ByteArrayOutputStream();
    try {
      Workbook classeur = new Workbook(sortie, "Delibera", "1.0");
      Worksheet feuille = classeur.newWorksheet("Journal");
      for (int c = 0; c < COLONNES.size(); c++) {
        feuille.value(0, c, COLONNES.get(c));
        feuille.style(0, c).bold().set();
      }
      int ligne = 1;
      for (JournalAudit entree : entrees) {
        Ligne l = new Ligne(feuille, ligne++);
        l.date(entree.getDateAction().atOffset(ZoneOffset.UTC).atZoneSameInstant(zone)
            .toLocalDateTime());
        l.texte(ConsultationJournalImpl.auteur(noms, entree.getUtilisateurId()));
        l.texte(entree.getAdresseIp());
        l.texte(entree.getAction());
        l.texte(CatalogueActions.decrire(entree.getAction()).libelle());
        l.texte(entree.getEntite());
        l.nombre(entree.getEntiteId());
        l.nombre(entree.getDeliberationId());
        l.texte(entree.getResume());
        l.texte(entree.getMotif());
        l.texte(entree.getAncienneValeur());
        l.texte(entree.getNouvelleValeur());
      }
      feuille.width(COLONNES.indexOf("Date et heure"), LARGEUR_DATE);
      feuille.width(COLONNES.indexOf("Action"), LARGEUR_ACTION);
      feuille.width(COLONNES.indexOf("Objet"), LARGEUR_OBJET);
      classeur.finish();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return sortie.toByteArray();
  }

  /** Écrit une ligne, colonne après colonne, dans l'ordre de {@link #COLONNES}. */
  private static final class Ligne {

    private final Worksheet feuille;
    private final int numero;
    private int colonne;

    Ligne(Worksheet feuille, int numero) {
      this.feuille = feuille;
      this.numero = numero;
    }

    void date(LocalDateTime valeur) {
      feuille.value(numero, colonne, valeur);
      feuille.style(numero, colonne++).format(FORMAT_DATE).set();
    }

    void texte(String valeur) {
      if (valeur != null) {
        feuille.value(numero, colonne, valeur.length() <= CELLULE_MAX
            ? valeur
            : valeur.substring(0, CELLULE_MAX - 1) + "…");
      }
      colonne++;
    }

    void nombre(Long valeur) {
      if (valeur != null) {
        feuille.value(numero, colonne, valeur);
      }
      colonne++;
    }
  }
}
