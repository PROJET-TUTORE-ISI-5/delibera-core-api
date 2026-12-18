package com.delibera.importation.service;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.domaine.ColonneModele;
import com.delibera.importation.service.LectureFichier.LigneLue;
import com.delibera.importation.service.LectureFichier.Tableau;
import com.delibera.importation.service.TraitementImport.LigneImport;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Correspondance entre les colonnes du modèle et les en-têtes du fichier (CU03, étape 3).
 *
 * <p>La correspondance proposée rapproche les en-têtes du nom de la colonne ou de ses alias, sans
 * tenir compte de la casse, des accents, des espaces ni de la ponctuation : « Prénom » et
 * « prenom » se correspondent. Le gestionnaire peut la corriger avant de valider.
 */
final class CorrespondanceColonnes {

  static final String CORRESPONDANCE_INVALIDE = "CORRESPONDANCE_INVALIDE";
  static final String COLONNE_OBLIGATOIRE_ABSENTE = "COLONNE_OBLIGATOIRE_ABSENTE";

  private CorrespondanceColonnes() {}

  /** Correspondance proposée : colonne du modèle → en-tête du fichier, dans l'ordre du modèle. */
  static Map<String, String> proposer(List<String> entetes, List<ColonneModele> colonnes) {
    Map<String, String> parCle = new HashMap<>();
    for (String entete : entetes) {
      parCle.putIfAbsent(cle(entete), entete);
    }
    Map<String, String> correspondance = new LinkedHashMap<>();
    Set<String> utilises = new HashSet<>();
    for (ColonneModele colonne : colonnes) {
      Stream.concat(Stream.of(colonne.nom()), colonne.alias().stream())
          .map(CorrespondanceColonnes::cle)
          .map(parCle::get)
          .filter(entete -> entete != null && !utilises.contains(entete))
          .findFirst()
          .ifPresent(entete -> {
            correspondance.put(colonne.nom(), entete);
            utilises.add(entete);
          });
    }
    return correspondance;
  }

  /** Colonnes obligatoires du modèle sans en-tête correspondant. */
  static List<String> manquantes(Map<String, String> correspondance,
      List<ColonneModele> colonnes) {
    return colonnes.stream()
        .filter(ColonneModele::obligatoire)
        .map(ColonneModele::nom)
        .filter(nom -> !correspondance.containsKey(nom))
        .toList();
  }

  /**
   * Vérifie une correspondance choisie par le gestionnaire.
   *
   * @throws RegleMetierException {@code CORRESPONDANCE_INVALIDE} : colonne inconnue du modèle,
   *     en-tête absent du fichier ou utilisé deux fois ; {@code COLONNE_OBLIGATOIRE_ABSENTE}
   */
  static void verifier(Map<String, String> correspondance, List<String> entetes,
      List<ColonneModele> colonnes) {
    Set<String> noms = new HashSet<>();
    colonnes.forEach(c -> noms.add(c.nom()));
    Set<String> utilises = new HashSet<>();
    for (Map.Entry<String, String> lien : correspondance.entrySet()) {
      if (!noms.contains(lien.getKey())) {
        throw new RegleMetierException(CORRESPONDANCE_INVALIDE, "La colonne « " + lien.getKey()
            + " » n'existe pas dans le modèle.");
      }
      if (!entetes.contains(lien.getValue())) {
        throw new RegleMetierException(CORRESPONDANCE_INVALIDE, "L'en-tête « "
            + lien.getValue() + " » n'existe pas dans le fichier.");
      }
      if (!utilises.add(lien.getValue())) {
        throw new RegleMetierException(CORRESPONDANCE_INVALIDE, "L'en-tête « "
            + lien.getValue() + " » est associé à deux colonnes du modèle.");
      }
    }
    List<String> manquantes = manquantes(correspondance, colonnes);
    if (!manquantes.isEmpty()) {
      throw new RegleMetierException(COLONNE_OBLIGATOIRE_ABSENTE, "Colonnes obligatoires sans "
          + "correspondance : " + String.join(", ", manquantes) + ".");
    }
  }

  /** Lignes du fichier, avec leurs valeurs rangées par colonne du modèle. */
  static List<LigneImport> lignes(Tableau tableau, Map<String, String> correspondance) {
    Map<String, Integer> positions = new LinkedHashMap<>();
    correspondance.forEach((colonne, entete) ->
        positions.put(colonne, tableau.entetes().indexOf(entete)));
    List<LigneImport> lignes = new ArrayList<>(tableau.lignes().size());
    for (LigneLue ligne : tableau.lignes()) {
      Map<String, String> valeurs = new LinkedHashMap<>();
      positions.forEach((colonne, position) ->
          valeurs.put(colonne, ligne.valeurs().get(position)));
      lignes.add(new LigneImport(ligne.numero(), valeurs));
    }
    return lignes;
  }

  /** Clé de rapprochement : minuscules, sans accents, lettres et chiffres seulement. */
  static String cle(String texte) {
    String sansAccents = Normalizer.normalize(texte, Normalizer.Form.NFD)
        .replaceAll("\\p{M}", "");
    return sansAccents.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
  }
}
