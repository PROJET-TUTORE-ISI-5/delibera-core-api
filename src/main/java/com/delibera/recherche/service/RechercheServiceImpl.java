package com.delibera.recherche.service;

import com.delibera.calcul.service.SituationService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.deliberation.service.DeliberationService;
import com.delibera.deliberation.service.DeliberationVue;
import com.delibera.deliberation.service.ReclamationService;
import com.delibera.deliberation.service.ReclamationVue;
import com.delibera.importation.service.EtudiantService;
import com.delibera.importation.service.VuesEtudiants.EtudiantVue;
import com.delibera.securite.service.UtilisateurService;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Recherche globale (décision 0050). Pas de transaction propre : chaque service appelé ouvre la
 * sienne, avec ses contrôles d'accès et le filtre de l'école active.
 */
@Service
class RechercheServiceImpl implements RechercheService {

  static final String DOSSIER_CONSULTER = "DOSSIER_CONSULTER";
  static final String UTILISATEUR_GERER = "UTILISATEUR_GERER";

  /** Les plus récentes d'abord : année décroissante, puis niveau. */
  private static final Comparator<DeliberationVue> RECENTES_D_ABORD =
      Comparator.comparing(DeliberationVue::anneeCode, Comparator.reverseOrder())
          .thenComparing(DeliberationVue::niveauCode);

  private final EtudiantService etudiants;
  private final DeliberationService deliberations;
  private final ReclamationService reclamations;
  private final UtilisateurService utilisateurs;
  private final SituationService situations;

  RechercheServiceImpl(EtudiantService etudiants, DeliberationService deliberations,
      ReclamationService reclamations, UtilisateurService utilisateurs,
      SituationService situations) {
    this.etudiants = etudiants;
    this.deliberations = deliberations;
    this.reclamations = reclamations;
    this.utilisateurs = utilisateurs;
    this.situations = situations;
  }

  @Override
  public Resultats rechercher(String texte) {
    if (ContexteEcole.ecoleCourante().filter(e -> e != ContexteEcole.AUCUNE_ECOLE).isEmpty()) {
      throw new AccesRefuseException("La recherche porte sur l'école active : un compte de la "
          + "plateforme n'en a pas.");
    }
    String saisi = texte == null ? "" : texte.strip();
    if (saisi.length() < LONGUEUR_MIN) {
      return Resultats.vides();
    }
    String cherche = normaliser(saisi);
    List<DeliberationVue> visibles = deliberations.lister(null, null, null).stream()
        .sorted(RECENTES_D_ABORD).toList();
    return new Resultats(etudiants(saisi, visibles), deliberations(cherche, visibles),
        comptes(saisi), reclamations(cherche));
  }

  /** Étudiants, et pour chacun son dossier dans la délibération visible la plus récente. */
  private List<EtudiantTrouve> etudiants(String saisi, List<DeliberationVue> visibles) {
    if (!aLaPermission(DOSSIER_CONSULTER)) {
      return List.of();
    }
    List<EtudiantVue> trouves = etudiants.rechercher(saisi,
        PageRequest.of(0, MAX_PAR_RUBRIQUE, Sort.by("nom", "prenom"))).getContent();
    Map<Long, Map<Long, Long>> dossiers = situations.situationsDesEtudiants(
        visibles.stream().map(DeliberationVue::id).toList(),
        trouves.stream().map(EtudiantVue::id).toList());
    return trouves.stream().map(e -> {
      Map<Long, Long> parDeliberation = dossiers.getOrDefault(e.id(), Map.of());
      return visibles.stream().filter(d -> parDeliberation.containsKey(d.id())).findFirst()
          .map(d -> new EtudiantTrouve(e.id(), e.matricule(), e.nomComplet(), d.id(),
              parDeliberation.get(d.id()), d.anneeCode(), d.niveauCode()))
          .orElseGet(() -> new EtudiantTrouve(e.id(), e.matricule(), e.nomComplet(), null, null,
              null, null));
    }).toList();
  }

  private static List<DeliberationTrouvee> deliberations(String cherche,
      List<DeliberationVue> visibles) {
    return visibles.stream()
        .filter(d -> contient(cherche, d.anneeCode(), d.niveauCode(), d.cycleLibelle(),
            d.niveauCode() + " " + d.anneeCode()))
        .limit(MAX_PAR_RUBRIQUE)
        .map(d -> new DeliberationTrouvee(d.id(), d.anneeCode(), d.niveauCode(),
            d.cycleLibelle(), d.statut()))
        .toList();
  }

  private List<CompteTrouve> comptes(String saisi) {
    if (!aLaPermission(UTILISATEUR_GERER)) {
      return List.of();
    }
    return utilisateurs.lister(saisi, null,
            PageRequest.of(0, MAX_PAR_RUBRIQUE, Sort.by("nom", "prenom"))).getContent().stream()
        .map(c -> new CompteTrouve(c.id(), c.prenom() + " " + c.nom(), c.email(), c.statut()))
        .toList();
  }

  /** Réclamations, dans les délibérations où l'utilisateur peut les lister. */
  private List<ReclamationTrouvee> reclamations(String cherche) {
    return reclamations.rechercher(r -> contient(cherche, r.numero(), r.matricule(), r.nom(),
            r.prenom(), r.prenom() + " " + r.nom(), r.nom() + " " + r.prenom()),
            MAX_PAR_RUBRIQUE).stream()
        .map(t -> {
          ReclamationVue r = t.reclamation();
          return new ReclamationTrouvee(r.id(), r.numero(), r.deliberationId(), r.matricule(),
              r.prenom() + " " + r.nom(), r.statut(), t.anneeCode(), t.niveauCode());
        })
        .toList();
  }

  private static boolean contient(String cherche, String... champs) {
    return Stream.of(champs).filter(Objects::nonNull)
        .anyMatch(c -> normaliser(c).contains(cherche));
  }

  /** Sans accents ni casse, pour comparer « Délibération » et « deliberation ». */
  static String normaliser(String texte) {
    return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
        .toLowerCase(Locale.ROOT);
  }

  private static boolean aLaPermission(String permission) {
    Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
    return authentification != null && authentification.getAuthorities().stream()
        .anyMatch(a -> permission.equals(a.getAuthority()));
  }
}
