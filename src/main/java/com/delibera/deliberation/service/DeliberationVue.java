package com.delibera.deliberation.service;

import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.MembreJury;
import com.delibera.deliberation.domaine.Reclamation;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.referentiel.domaine.StatutAnnee;
import com.delibera.regles.service.VuesRegles.ConditionVue;
import com.delibera.securite.domaine.QualiteJury;
import com.delibera.securite.service.ComptesJury.CompteJury;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Délibération, avec les versions figées de ses paramètres et de ses règles. */
@Schema(description = "Délibération d'une année et d'un niveau")
public record DeliberationVue(
    Long id,
    Long anneeId,
    String anneeCode,
    StatutAnnee anneeStatut,
    Long niveauId,
    String niveauCode,
    Long cycleId,
    String cycleLibelle,
    StatutDeliberation statut,
    @Schema(description = "Jeu de paramètres retenu au dernier lancement ; nul avant le premier "
        + "lancement") ParametresFiges parametres,
    @Schema(description = "Règles retenues au dernier lancement, dans leur version ; vide avant "
        + "le premier lancement") List<RegleFigee> regles,
    @Schema(description = "Paramètres et règles figés : vrai dès l'ouverture de la séance ; "
        + "avant, chaque lancement reprend les versions actives (décision 0041)")
        boolean versionsFigees,
    @Schema(description = "Jury : le président d'abord, puis les membres") List<MembreVue> jury,
    LocalDateTime datePreDeliberation,
    LocalDateTime dateSeance,
    LocalDateTime dateCloture,
    LocalDate datePublication,
    @Schema(description = "Délai de réclamation en jours, du jeu de paramètres figé ; nul avant "
        + "le premier lancement (décision 0033)", example = "7") Integer delaiReclamationJours,
    @Schema(description = "Dernier jour de dépôt d'une réclamation : publication + délai, même "
        + "règle que HORS_DELAI ; nul avant la publication (décision 0033)")
        LocalDate finDelaiReclamation,
    @Schema(description = "Dernière réclamation qui a rouvert la délibération ; nulle s'il n'y "
        + "en a pas (décision 0033)") Reouverture reouverture,
    @Schema(description = "Verrou optimiste") int verrou) {

  /** Version figée du jeu de paramètres. */
  public record ParametresFiges(Long id, int version) {}

  /** Personne désignée dans le jury. */
  public record MembreVue(Long utilisateurId, String nomComplet, QualiteJury qualite,
      LocalDate dateDesignation,
      @Schema(description = "Compte actif ; faux s'il a été désactivé depuis la désignation "
          + "(décision 0030)") boolean compteActif) {}

  /** Version figée d'une règle, avec sa portée et ses conditions (seuils, décision 0033). */
  public record RegleFigee(Long id, String code, int version, String filiere,
      String specialite,
      @Schema(description = "Conditions de la version figée, dans leur ordre")
          List<ConditionVue> conditions) {}

  /** Réclamation qui a rouvert la délibération (CU14). */
  public record Reouverture(Long reclamationId, String numero, Long inscriptionAnnuelleId,
      String matricule, String nom, String prenom, LocalDateTime dateReouverture,
      String motif) {

    static Reouverture de(Reclamation r) {
      return new Reouverture(r.getId(), r.getNumero(), r.getInscriptionAnnuelle().getId(),
          r.getInscriptionAnnuelle().getEtudiant().getMatricule(),
          r.getInscriptionAnnuelle().getEtudiant().getNom(),
          r.getInscriptionAnnuelle().getEtudiant().getPrenom(), r.getDateReouverture(),
          r.getMotifReouverture());
    }
  }

  /**
   * @param reouverture dernière réclamation qui a rouvert, lue seulement pour le détail (nulle
   *     dans une liste)
   */
  static DeliberationVue de(Deliberation d, boolean avecRegles,
      Map<Long, CompteJury> comptes, Reclamation reouverture) {
    return new DeliberationVue(d.getId(), d.getAnnee().getId(), d.getAnnee().getCode(),
        d.getAnnee().getStatut(), d.getNiveau().getId(), d.getNiveau().getCode(),
        d.getNiveau().getCycle().getId(), d.getNiveau().getCycle().getLibelle(), d.getStatut(),
        d.getParametres() == null ? null
            : new ParametresFiges(d.getParametres().getId(), d.getParametres().getVersion()),
        !avecRegles ? List.of() : d.getRegles().stream()
            .map(r -> new RegleFigee(r.getId(), r.getCode(), r.getVersion(),
                r.getFiliere() == null ? null : r.getFiliere().getCode(),
                r.getSpecialite() == null ? null : r.getSpecialite().getCode(),
                r.getConditions().stream().map(ConditionVue::de).toList()))
            .toList(),
        d.estFigee(),
        d.getJury().stream()
            .sorted(Comparator.comparing((MembreJury m) -> !m.estPresident())
                .thenComparing(m -> nom(comptes.get(m.getUtilisateurId()))))
            .map(m -> {
              CompteJury compte = comptes.get(m.getUtilisateurId());
              return new MembreVue(m.getUtilisateurId(), compte == null ? null
                  : compte.nomComplet(), m.getQualite(), m.getDateDesignation(),
                  compte != null && compte.actif());
            })
            .toList(),
        d.getDatePreDeliberation(), d.getDateSeance(), d.getDateCloture(),
        d.getDatePublication(),
        d.getParametres() == null ? null : d.getParametres().getDelaiReclamationJours(),
        d.getDatePublication() == null || d.getParametres() == null ? null
            : d.getDatePublication().plusDays(d.getParametres().getDelaiReclamationJours()),
        reouverture == null ? null : Reouverture.de(reouverture), d.getVerrou());
  }

  private static String nom(CompteJury compte) {
    return compte == null ? "" : compte.nomComplet();
  }
}
