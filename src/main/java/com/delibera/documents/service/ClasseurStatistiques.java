package com.delibera.documents.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.service.ResultatsDeliberation;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;

/**
 * Export XLSX des statistiques (SPEC M8, décision 0028) : feuilles « Synthèse », « Par niveau »,
 * « Par filière », et « Décisions du jury » (nominative) seulement si elle est fournie. Titre et
 * source en lignes 1 et 2, en-têtes en ligne 4 figés, nombres enregistrés comme nombres, taux
 * d'admission calculé par formule.
 */
final class ClasseurStatistiques {

  /** Colonnes des effectifs, communes aux trois premières feuilles. */
  static final List<String> EFFECTIFS = List.of("Statut", "Effectif", "Délibérés", "Admis",
      "Admis après rattrapage", "Admis sous condition", "Ajournés", "Bloqués pour dette",
      "À délibérer", "Décisions du jury", "Taux d'admission");

  private static final List<EtatDecision> ETATS = List.of(EtatDecision.ADMIS,
      EtatDecision.ADMIS_APRES_RATTRAPAGE, EtatDecision.SOUS_CONDITION, EtatDecision.AJOURNE,
      EtatDecision.BLOQUE_POUR_DETTE, EtatDecision.A_DELIBERER);

  private static final int LIGNE_ENTETES = 3;

  private ClasseurStatistiques() {}

  /** Décision du jury, pour la feuille nominative. */
  record DecisionJury(String annee, String niveau, ResultatsDeliberation.Resultat resultat) {}

  /**
   * @param decisions lignes de la feuille « Décisions du jury » ; nulle pour ne pas l'écrire
   */
  static byte[] ecrire(Statistiques stats, String source, List<DecisionJury> decisions) {
    ByteArrayOutputStream sortie = new ByteArrayOutputStream();
    try {
      Workbook classeur = new Workbook(sortie, "Delibera", "1.0");
      feuille(classeur, "Synthèse", List.of(), List.of(stats.synthese()), source);
      feuille(classeur, "Par niveau", List.of("Année", "Niveau"), stats.parNiveau(), source);
      feuille(classeur, "Par filière", List.of("Année", "Niveau", "Filière"),
          stats.parFiliere(), source);
      if (decisions != null) {
        decisions(classeur, decisions, source);
      }
      classeur.finish();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return sortie.toByteArray();
  }

  private static void feuille(Workbook classeur, String nom, List<String> cles,
      List<Statistiques.Ligne> lignes, String source) {
    Worksheet f = classeur.newWorksheet(nom);
    List<String> colonnes = new ArrayList<>(cles);
    colonnes.addAll(EFFECTIFS);
    entetes(f, "Statistiques des délibérations · " + nom, source, colonnes);
    int ligne = LIGNE_ENTETES + 1;
    for (Statistiques.Ligne l : lignes) {
      int c = 0;
      if (cles.contains("Année")) {
        f.value(ligne, c++, l.annee());
        f.value(ligne, c++, l.niveau());
      }
      if (cles.contains("Filière")) {
        f.value(ligne, c++, l.filiere() == null ? "Sans filière" : l.filiere());
      }
      f.value(ligne, c++, l.provisoire() ? "Provisoire" : "Clôturée");
      f.value(ligne, c++, l.effectif());
      int deliberes = c;
      f.value(ligne, c++, l.deliberes());
      int premierEtat = c;
      for (EtatDecision etat : ETATS) {
        f.value(ligne, c++, l.repartition().getOrDefault(etat, 0));
      }
      f.value(ligne, c++, l.decisionsJury());
      // Taux = (admis + admis après rattrapage) / délibérés ; vide sans délibéré
      String delib = cellule(ligne, deliberes);
      f.formula(ligne, c, "IF(" + delib + "=0,\"\",(" + cellule(ligne, premierEtat) + "+"
          + cellule(ligne, premierEtat + 1) + ")/" + delib + ")");
      f.style(ligne, c).format("0.0%").set();
      ligne++;
    }
  }

  private static void decisions(Workbook classeur, List<DecisionJury> decisions,
      String source) {
    Worksheet f = classeur.newWorksheet("Décisions du jury");
    entetes(f, "Statistiques des délibérations · Décisions du jury", source, List.of("Année",
        "Niveau", "Matricule", "Nom", "Prénom", "Proposition", "Décision", "Motif"));
    int ligne = LIGNE_ENTETES + 1;
    for (DecisionJury d : decisions) {
      ResultatsDeliberation.Resultat r = d.resultat();
      f.value(ligne, 0, d.annee());
      f.value(ligne, 1, d.niveau());
      f.value(ligne, 2, r.matricule());
      f.value(ligne, 3, r.nom());
      f.value(ligne, 4, r.prenom());
      f.value(ligne, 5, DocumentServiceImpl.LIBELLES.get(r.proposition()));
      f.value(ligne, 6, DocumentServiceImpl.LIBELLES.get(r.retenu()));
      f.value(ligne, 7, r.motif());
      ligne++;
    }
    f.width(7, 50);
  }

  private static void entetes(Worksheet f, String titre, String source, List<String> colonnes) {
    f.value(0, 0, titre);
    f.style(0, 0).bold().fontSize(14).set();
    f.value(1, 0, source);
    for (int c = 0; c < colonnes.size(); c++) {
      f.value(LIGNE_ENTETES, c, colonnes.get(c));
      f.style(LIGNE_ENTETES, c).bold().fillColor("E8ECF1").wrapText(true).set();
      f.width(c, 14);
    }
    f.freezePane(0, LIGNE_ENTETES + 1);
  }

  /** Référence A1 d'une cellule (ligne et colonne à partir de 0). */
  static String cellule(int ligne, int colonne) {
    StringBuilder lettres = new StringBuilder();
    for (int c = colonne + 1; c > 0; c = (c - 1) / 26) {
      lettres.insert(0, (char) ('A' + (c - 1) % 26));
    }
    return lettres.toString() + (ligne + 1);
  }
}
