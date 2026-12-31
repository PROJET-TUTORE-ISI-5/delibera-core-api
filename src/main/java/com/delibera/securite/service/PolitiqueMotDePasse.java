package com.delibera.securite.service;

import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.Utilisateur;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Politique de mot de passe (SPEC M1, section 6). Elle s'applique partout où un mot de passe est
 * choisi : activation, changement imposé, réinitialisation et « Mon compte ».
 */
@Component
public class PolitiqueMotDePasse {

  /** BCrypt ignore ce qui dépasse 72 octets. */
  static final int OCTETS_MAX = 72;
  private static final int TAILLE_MIN_MORCEAU = 3;

  private final SecuriteProprietes.MotDePasse regles;
  private final PasswordEncoder encodeur;

  public PolitiqueMotDePasse(SecuriteProprietes proprietes, PasswordEncoder encodeur) {
    this.regles = proprietes.motDePasse();
    this.encodeur = encodeur;
  }

  /**
   * Vérifie le mot de passe choisi par l'utilisateur.
   *
   * @throws MotDePasseNonConformeException avec la liste des règles non respectées
   */
  public void exigerConforme(String motDePasse, Utilisateur utilisateur) {
    List<String> nonRespectees = verifier(motDePasse, utilisateur);
    if (!nonRespectees.isEmpty()) {
      throw new MotDePasseNonConformeException(nonRespectees);
    }
  }

  /** Codes des règles non respectées, dans l'ordre du tableau de la SPEC ; vide si conforme. */
  public List<String> verifier(String motDePasse, Utilisateur utilisateur) {
    String email = utilisateur.getEmail();
    return verifier(motDePasse, utilisateur.getMotDePasseHache(), utilisateur.getNom(),
        utilisateur.getPrenom(), email.substring(0, email.indexOf('@')).split("[._+-]+"));
  }

  /**
   * Mot de passe d'un étudiant (décision 0048) : mêmes règles, le matricule tenant lieu d'e-mail.
   *
   * @throws MotDePasseNonConformeException avec la liste des règles non respectées
   */
  public void exigerConformeEtudiant(String motDePasse, String hacheActuel, String nom,
      String prenom, String matricule) {
    List<String> nonRespectees = verifier(motDePasse, hacheActuel, nom, prenom, matricule);
    if (!nonRespectees.isEmpty()) {
      throw new MotDePasseNonConformeException(nonRespectees);
    }
  }

  private List<String> verifier(String motDePasse, String hacheActuel, String nom, String prenom,
      String... autresMorceaux) {
    String mdp = motDePasse == null ? "" : motDePasse;
    List<String> nonRespectees = new ArrayList<>();
    int longueur = mdp.codePointCount(0, mdp.length());
    if (longueur < regles.longueurMin()) {
      nonRespectees.add("LONGUEUR_MIN");
    }
    if (longueur > regles.longueurMax()
        || mdp.getBytes(StandardCharsets.UTF_8).length > OCTETS_MAX) {
      nonRespectees.add("LONGUEUR_MAX");
    }
    if (regles.majuscule() && mdp.codePoints().noneMatch(Character::isUpperCase)) {
      nonRespectees.add("MAJUSCULE");
    }
    if (regles.minuscule() && mdp.codePoints().noneMatch(Character::isLowerCase)) {
      nonRespectees.add("MINUSCULE");
    }
    if (regles.chiffre() && mdp.codePoints().noneMatch(Character::isDigit)) {
      nonRespectees.add("CHIFFRE");
    }
    if (hacheActuel != null && !mdp.isEmpty() && encodeur.matches(mdp, hacheActuel)) {
      nonRespectees.add("IDENTIQUE_ACTUEL");
    }
    if (contientIdentite(mdp, nom, prenom, autresMorceaux)) {
      nonRespectees.add("CONTIENT_IDENTITE");
    }
    return nonRespectees;
  }

  /**
   * Le nom, le prénom, ou un morceau de la partie de l'e-mail avant « @ » (coupée sur {@code .},
   * {@code _}, {@code -} et {@code +}), sans tenir compte de la casse ni des accents. Seuls les
   * morceaux d'au moins 3 caractères sont recherchés.
   */
  static boolean contientIdentite(String motDePasse, Utilisateur utilisateur) {
    String email = utilisateur.getEmail();
    return contientIdentite(motDePasse, utilisateur.getNom(), utilisateur.getPrenom(),
        email.substring(0, email.indexOf('@')).split("[._+-]+"));
  }

  private static boolean contientIdentite(String motDePasse, String nom, String prenom,
      String... autresMorceaux) {
    String mdp = simplifier(motDePasse);
    return Stream.of(
            Stream.of(nom, prenom),
            Stream.of(nom.split("[\\s'’-]+")),
            Stream.of(prenom.split("[\\s'’-]+")),
            Stream.of(autresMorceaux))
        .flatMap(morceaux -> morceaux)
        .map(PolitiqueMotDePasse::simplifier)
        .filter(morceau -> morceau.length() >= TAILLE_MIN_MORCEAU)
        .anyMatch(mdp::contains);
  }

  /** Minuscules, sans accents. */
  private static String simplifier(String texte) {
    return Normalizer.normalize(texte, Normalizer.Form.NFD)
        .replaceAll("\\p{M}", "")
        .toLowerCase(Locale.ROOT);
  }
}
