package com.delibera.deliberation.service;

import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.MembreJury;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.referentiel.domaine.StatutAnnee;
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
    @Schema(description = "Jeu de paramètres figé ; nul avant le premier lancement")
        ParametresFiges parametres,
    @Schema(description = "Règles figées, dans leur version ; vide avant le premier lancement")
        List<RegleFigee> regles,
    @Schema(description = "Jury : le président d'abord, puis les membres") List<MembreVue> jury,
    LocalDateTime datePreDeliberation,
    LocalDateTime dateSeance,
    LocalDateTime dateCloture,
    LocalDate datePublication,
    @Schema(description = "Verrou optimiste") int verrou) {

  /** Version figée du jeu de paramètres. */
  public record ParametresFiges(Long id, int version) {}

  /** Personne désignée dans le jury. */
  public record MembreVue(Long utilisateurId, String nomComplet, QualiteJury qualite,
      LocalDate dateDesignation,
      @Schema(description = "Compte actif ; faux s'il a été désactivé depuis la désignation "
          + "(décision 0030)") boolean compteActif) {}

  /** Version figée d'une règle, avec sa portée. */
  public record RegleFigee(Long id, String code, int version, String filiere,
      String specialite) {}

  static DeliberationVue de(Deliberation d, boolean avecRegles,
      Map<Long, CompteJury> comptes) {
    return new DeliberationVue(d.getId(), d.getAnnee().getId(), d.getAnnee().getCode(),
        d.getAnnee().getStatut(), d.getNiveau().getId(), d.getNiveau().getCode(),
        d.getNiveau().getCycle().getId(), d.getNiveau().getCycle().getLibelle(), d.getStatut(),
        d.getParametres() == null ? null
            : new ParametresFiges(d.getParametres().getId(), d.getParametres().getVersion()),
        !avecRegles ? List.of() : d.getRegles().stream()
            .map(r -> new RegleFigee(r.getId(), r.getCode(), r.getVersion(),
                r.getFiliere() == null ? null : r.getFiliere().getCode(),
                r.getSpecialite() == null ? null : r.getSpecialite().getCode()))
            .toList(),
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
        d.getDatePublication(), d.getVerrou());
  }

  private static String nom(CompteJury compte) {
    return compte == null ? "" : compte.nomComplet();
  }
}
