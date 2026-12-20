package com.delibera.importation.domaine;

import static com.delibera.importation.domaine.ColonneModele.facultative;
import static com.delibera.importation.domaine.ColonneModele.obligatoire;

import java.util.List;

/**
 * Type de données d'un fichier importé (SPEC M5, section 5), avec la permission qui l'autorise et
 * les colonnes de son modèle.
 *
 * <p>Les colonnes sont <b>provisoires</b> (décision 0009) : elles seront ajustées quand les exports
 * anonymisés des écoles seront disponibles. Les codes métier ({@code matricule}, {@code code_ec},
 * codes de niveau et de filière) servent de clés de rattachement. Les exemples sont fictifs.
 */
public enum TypeDonneesImport {

  ETUDIANTS_INSCRIPTIONS("Étudiants et inscriptions annuelles", Permissions.DONNEES_IMPORTER,
      List.of(
          obligatoire("matricule", "Matricule de l'étudiant, unique dans l'école", "ETU-0001",
              "mat", "numero_etudiant", "matricule_etudiant"),
          obligatoire("nom", "Nom de famille", "Exemple", "nom_etudiant"),
          obligatoire("prenom", "Prénom(s)", "Alice", "prenoms"),
          obligatoire("niveau", "Code du niveau", "ING1", "code_niveau"),
          obligatoire("filiere", "Code de la filière", "TC", "code_filiere"),
          facultative("specialite", "Code de la spécialité", "", "code_specialite"),
          facultative("classe", "Libellé de la classe, défini pour l'année dans le "
              + "référentiel", "ING1-A", "code_classe", "libelle_classe"),
          obligatoire("statut", "NOUVEAU, PASSANT ou REDOUBLANT", "NOUVEAU",
              "statut_inscription"),
          facultative("date_inscription", "Date d'inscription (AAAA-MM-JJ)", "2026-10-01"))),

  MAQUETTE("Maquette de l'année (UE, EC, crédits, évaluations)", Permissions.DONNEES_IMPORTER,
      List.of(
          obligatoire("semestre", "Libellé ou rang du semestre dans l'année", "S1",
              "code_semestre"),
          obligatoire("niveau", "Code du niveau", "ING1", "code_niveau"),
          obligatoire("filiere", "Code de la filière", "TC", "code_filiere"),
          facultative("specialite", "Code de la spécialité", "", "code_specialite"),
          obligatoire("code_ue", "Code de l'UE", "UE-INF1", "ue"),
          obligatoire("libelle_ue", "Libellé de l'UE", "Informatique 1", "intitule_ue"),
          obligatoire("code_ec", "Code de l'EC", "EC-ALGO1", "ec"),
          obligatoire("libelle_ec", "Libellé de l'EC", "Algorithmique", "intitule_ec"),
          obligatoire("credits", "Crédits de l'EC (> 0)", "4", "credit"),
          obligatoire("type_evaluation", "CC, TP, SN ou RAT", "CC", "type", "nature"),
          obligatoire("pourcentage", "Poids de l'évaluation dans la note de l'EC", "40",
              "poids"),
          facultative("libelle_evaluation", "Libellé de l'évaluation, unique dans l'EC ; le "
              + "type par défaut", "CC", "intitule_evaluation"),
          facultative("obligatoire", "UE obligatoire (OUI) ou optionnelle (NON) ; OUI par "
              + "défaut", "OUI", "ue_obligatoire"))),

  INSCRIPTIONS_PEDAGOGIQUES("Inscriptions aux enseignements", Permissions.DONNEES_IMPORTER,
      List.of(
          obligatoire("matricule", "Matricule de l'étudiant", "ETU-0001", "mat",
              "numero_etudiant", "matricule_etudiant"),
          obligatoire("code_ec", "Code de l'EC suivi", "EC-ALGO1", "ec"),
          obligatoire("motif", "NORMAL ou DETTE", "NORMAL", "motif_inscription"))),

  NOTES("Notes de la session normale (CC, TP, SN)", Permissions.DONNEES_IMPORTER,
      List.of(
          obligatoire("matricule", "Matricule de l'étudiant", "ETU-0001", "mat",
              "numero_etudiant", "matricule_etudiant"),
          obligatoire("code_ec", "Code de l'EC", "EC-ALGO1", "ec"),
          obligatoire("type_evaluation", "CC, TP ou SN", "SN", "type", "nature"),
          facultative("evaluation", "Libellé de l'évaluation", "Examen S1",
              "libelle_evaluation"),
          facultative("date_evaluation", "Date de l'évaluation (AAAA-MM-JJ)", "2027-01-20"),
          facultative("note", "Note sur 20, deux décimales ; vide si absent", "12.50", "valeur"),
          obligatoire("statut", "PRESENT, ABSENT, ABSENT_JUSTIFIE, FRAUDE ou DISPENSE", "PRESENT",
              "statut_note"))),

  NOTES_RATTRAPAGE("Notes de la session de rattrapage (RAT)", Permissions.RATTRAPAGE_SAISIR,
      List.of(
          obligatoire("matricule", "Matricule de l'étudiant", "ETU-0001", "mat",
              "numero_etudiant", "matricule_etudiant"),
          obligatoire("code_ec", "Code de l'EC", "EC-ALGO1", "ec"),
          facultative("evaluation", "Libellé de l'évaluation", "Rattrapage S1",
              "libelle_evaluation"),
          facultative("date_evaluation", "Date de l'évaluation (AAAA-MM-JJ)", "2027-02-15"),
          facultative("note", "Note sur 20, deux décimales ; vide si absent", "11.00", "valeur"),
          obligatoire("statut", "PRESENT, ABSENT, ABSENT_JUSTIFIE, FRAUDE ou DISPENSE", "PRESENT",
              "statut_note"))),

  ACQUIS("Acquis des années antérieures et équivalences", Permissions.DONNEES_IMPORTER,
      List.of(
          obligatoire("matricule", "Matricule de l'étudiant", "ETU-0001", "mat",
              "numero_etudiant", "matricule_etudiant"),
          obligatoire("code_ec", "Code de l'EC acquis", "EC-ALGO1", "ec"),
          obligatoire("annee", "Code de l'année d'acquisition", "2024-2025", "annee_academique"),
          obligatoire("credits", "Crédits acquis", "4", "credit"),
          obligatoire("origine", "IMPORT_HISTORIQUE ou EQUIVALENCE", "IMPORT_HISTORIQUE"),
          facultative("date_acquisition", "Date d'acquisition (AAAA-MM-JJ)", "2025-07-10")));

  private final String libelle;
  private final String permission;
  private final List<ColonneModele> colonnes;

  TypeDonneesImport(String libelle, String permission, List<ColonneModele> colonnes) {
    this.libelle = libelle;
    this.permission = permission;
    this.colonnes = List.copyOf(colonnes);
  }

  public String getLibelle() {
    return libelle;
  }

  /** Permission qui autorise l'import de ce type (SPEC M5, section 9). */
  public String getPermission() {
    return permission;
  }

  /** Colonnes du modèle, dans l'ordre du fichier téléchargeable. */
  public List<ColonneModele> getColonnes() {
    return colonnes;
  }

  /** Codes de permission du module (matrice §3.5 du cahier d'analyse). */
  public static final class Permissions {

    public static final String DONNEES_IMPORTER = "DONNEES_IMPORTER";
    public static final String RATTRAPAGE_SAISIR = "RATTRAPAGE_SAISIR";
    /** Saisie manuelle d'une note (décision 0009). */
    public static final String NOTE_SAISIR = "NOTE_SAISIR";

    private Permissions() {}
  }
}
