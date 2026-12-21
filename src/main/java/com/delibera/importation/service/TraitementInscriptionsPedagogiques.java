package com.delibera.importation.service;

import static com.delibera.importation.service.ControleLigne.cle;

import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.service.DettesOuvertes.DettesEtudiant;
import com.delibera.importation.domaine.MotifInscriptionEC;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.repository.InscriptionPedagogiqueRepository;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.service.ControleAccesService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Inscriptions aux enseignements (type {@code INSCRIPTIONS_PEDAGOGIQUES}, lot 3 de M5).
 *
 * <p>Chaque ligne inscrit un étudiant, déjà inscrit pour l'année, à l'enseignement d'un EC de la
 * maquette de cette année. Motif {@code NORMAL} : l'enseignement de son niveau, ouvert à sa
 * filière et à sa spécialité. Motif {@code DETTE} : l'enseignement de cet EC dans un niveau
 * antérieur du même cycle, rattaché à la dette ouverte de l'étudiant pour cet EC (décision
 * 0024) ; un étudiant qui a déjà une délibération clôturée sans cette dette reçoit l'anomalie
 * {@code DETTE_INCONNUE}. Une inscription existante n'est jamais modifiée.
 */
@Component
class TraitementInscriptionsPedagogiques implements TraitementImport {

  private static final String MATRICULE = "matricule";
  private static final String CODE_EC = "code_ec";
  private static final String MOTIF = "motif";

  private final ReferentielService referentiel;
  private final InscriptionAnnuelleRepository inscriptionsAnnuelles;
  private final InscriptionPedagogiqueRepository inscriptions;
  private final ControleAccesService acces;
  private final DettesOuvertes dettes;

  TraitementInscriptionsPedagogiques(ReferentielService referentiel,
      InscriptionAnnuelleRepository inscriptionsAnnuelles,
      InscriptionPedagogiqueRepository inscriptions, ControleAccesService acces,
      DettesOuvertes dettes) {
    this.referentiel = referentiel;
    this.inscriptionsAnnuelles = inscriptionsAnnuelles;
    this.inscriptions = inscriptions;
    this.acces = acces;
    this.dettes = dettes;
  }

  @Override
  public TypeDonneesImport type() {
    return TypeDonneesImport.INSCRIPTIONS_PEDAGOGIQUES;
  }

  @Override
  public List<AnomalieVue> controler(Long anneeId, List<LigneImport> lignes) {
    Contexte contexte = contexte(anneeId, lignes);
    PerimetreImport perimetre = new PerimetreImport(acces);
    Set<String> vus = new HashSet<>();
    List<AnomalieVue> anomalies = new ArrayList<>();
    for (LigneImport ligne : lignes) {
      ControleLigne controle = new ControleLigne(ligne.numero(), anomalies);
      String matricule = ligne.valeur(MATRICULE);
      String codeEc = ligne.valeur(CODE_EC);
      MotifInscriptionEC motif = motif(ligne.valeur(MOTIF));
      if (motif == null && !ligne.valeur(MOTIF).isEmpty()) {
        controle.anomalie(MOTIF, CodesAnomalie.MOTIF_INCONNU, "Motif inconnu : "
            + ligne.valeur(MOTIF) + " (attendu : NORMAL ou DETTE).");
      }
      InscriptionAnnuelle inscription = matricule.isEmpty() ? null
          : contexte.inscriptions().get(matricule);
      if (!matricule.isEmpty() && inscription == null) {
        controle.anomalie(MATRICULE, CodesAnomalie.ETUDIANT_NON_INSCRIT, "L'étudiant "
            + matricule + " n'a pas d'inscription annuelle pour cette année.");
      }
      if (!codeEc.isEmpty() && !contexte.enseignements().containsKey(cle(codeEc))) {
        controle.anomalie(CODE_EC, CodesAnomalie.EC_INCONNU, "L'EC " + codeEc
            + " n'est pas programmé dans la maquette de cette année.");
        continue;
      }
      if (inscription == null || motif == null || codeEc.isEmpty()) {
        continue;
      }
      perimetre.controler(inscription.getNiveau(), MATRICULE, controle);
      Optional<Enseignement> enseignement = enseignement(contexte, inscription, codeEc, motif,
          controle);
      if (enseignement.isEmpty()) {
        continue;
      }
      if (motif == MotifInscriptionEC.DETTE) {
        DettesEtudiant connues = contexte.dettes().get(inscription.getEtudiant().getId());
        if (connues != null && !connues.detteParEc().containsKey(
            enseignement.get().getEc().getId())) {
          controle.anomalie(CODE_EC, CodesAnomalie.DETTE_INCONNUE, "L'étudiant " + matricule
              + " n'a pas de dette ouverte sur l'EC " + codeEc + " d'après sa dernière "
              + "délibération clôturée.");
        }
      }
      String couple = couple(inscription, enseignement.get());
      if (!vus.add(couple)) {
        controle.anomalie(CODE_EC, CodesAnomalie.DOUBLON_FICHIER, "L'étudiant " + matricule
            + " est déjà inscrit à l'EC " + codeEc + " plus haut dans le fichier.");
      } else if (contexte.existantes().contains(couple)) {
        controle.anomalie(CODE_EC, CodesAnomalie.INSCRIPTION_PEDAGOGIQUE_EXISTANTE, "L'étudiant "
            + matricule + " est déjà inscrit à l'EC " + codeEc + " pour cette année.");
      }
    }
    return anomalies;
  }

  @Override
  public int enregistrer(Long importId, Long anneeId, List<LigneImport> lignes) {
    Contexte contexte = contexte(anneeId, lignes);
    List<InscriptionPedagogique> nouvelles = new ArrayList<>();
    for (LigneImport ligne : lignes) {
      InscriptionAnnuelle inscription = contexte.inscriptions().get(ligne.valeur(MATRICULE));
      MotifInscriptionEC motif = motif(ligne.valeur(MOTIF));
      Enseignement enseignement = enseignement(contexte, inscription, ligne.valeur(CODE_EC),
          motif, new ControleLigne(ligne.numero(), new ArrayList<>())).orElseThrow();
      InscriptionPedagogique nouvelle = new InscriptionPedagogique(inscription, enseignement,
          motif, importId);
      if (motif == MotifInscriptionEC.DETTE) {
        DettesEtudiant connues = contexte.dettes().get(inscription.getEtudiant().getId());
        Long dette = connues == null ? null
            : connues.detteParEc().get(enseignement.getEc().getId());
        if (dette != null) {
          nouvelle.rattacherDette(dette);
        }
      }
      nouvelles.add(nouvelle);
    }
    inscriptions.saveAll(nouvelles);
    return nouvelles.size();
  }

  /**
   * Enseignement visé par la ligne : un seul candidat, sinon anomalie
   * {@code ENSEIGNEMENT_INTROUVABLE} ou {@code ENSEIGNEMENT_AMBIGU}.
   */
  private static Optional<Enseignement> enseignement(Contexte contexte,
      InscriptionAnnuelle inscription, String codeEc, MotifInscriptionEC motif,
      ControleLigne controle) {
    List<Enseignement> deLEc = contexte.enseignements().getOrDefault(cle(codeEc), List.of());
    List<Enseignement> candidats;
    if (motif == MotifInscriptionEC.NORMAL) {
      candidats = deLEc.stream()
          .filter(e -> InscriptionPedagogique.suitNormalement(inscription, e.getMaquetteUE()))
          .toList();
    } else {
      candidats = deLEc.stream()
          .filter(e -> InscriptionPedagogique.niveauAnterieur(e.getMaquetteUE().getNiveau(),
              inscription.getNiveau()))
          .toList();
    }
    if (candidats.isEmpty()) {
      String message = motif == MotifInscriptionEC.NORMAL
          ? "L'EC " + codeEc + " n'est pas programmé pour le niveau "
              + inscription.getNiveau().getCode() + ", la filière "
              + inscription.getFiliere().getCode() + " et la spécialité de l'étudiant."
          : "L'EC " + codeEc + " n'est programmé cette année dans aucun niveau antérieur à "
              + inscription.getNiveau().getCode() + ".";
      controle.anomalie(CODE_EC, CodesAnomalie.ENSEIGNEMENT_INTROUVABLE, message);
      return Optional.empty();
    }
    if (candidats.size() > 1) {
      controle.anomalie(CODE_EC, CodesAnomalie.ENSEIGNEMENT_AMBIGU, "L'EC " + codeEc
          + " est programmé dans plusieurs UE ou semestres : "
          + candidats.stream().map(e -> e.getMaquetteUE().getUe().getCodeUE() + " ("
              + e.getMaquetteUE().getNiveau().getCode() + ", "
              + e.getMaquetteUE().getSemestre().getLibelle() + ")")
              .collect(Collectors.joining(", ")) + ".");
      return Optional.empty();
    }
    return Optional.of(candidats.getFirst());
  }

  private static MotifInscriptionEC motif(String valeur) {
    try {
      return valeur.isEmpty() ? null
          : MotifInscriptionEC.valueOf(valeur.strip().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private static String couple(InscriptionAnnuelle inscription, Enseignement enseignement) {
    return inscription.getId() + "|" + enseignement.getId();
  }

  // --- Rattachement ---

  private Contexte contexte(Long anneeId, List<LigneImport> lignes) {
    Set<String> matricules = lignes.stream().map(l -> l.valeur(MATRICULE))
        .filter(m -> !m.isEmpty()).collect(Collectors.toSet());
    Map<String, InscriptionAnnuelle> parMatricule = matricules.isEmpty() ? Map.of()
        : inscriptionsAnnuelles.deMatricules(anneeId, matricules).stream()
            .collect(Collectors.toMap(i -> i.getEtudiant().getMatricule(),
                Function.identity()));
    Set<String> existantes = parMatricule.isEmpty() ? Set.of()
        : Set.copyOf(inscriptions.couples(parMatricule.values().stream()
            .map(InscriptionAnnuelle::getId).toList()));
    Map<String, List<Enseignement>> enseignements = new HashMap<>();
    for (MaquetteUE maquette : referentiel.maquettes(anneeId)) {
      for (Enseignement enseignement : maquette.getEnseignements()) {
        enseignements.computeIfAbsent(cle(enseignement.getEc().getCodeEC()),
            c -> new ArrayList<>()).add(enseignement);
      }
    }
    boolean reprises = lignes.stream()
        .anyMatch(l -> motif(l.valeur(MOTIF)) == MotifInscriptionEC.DETTE);
    Map<Long, DettesEtudiant> ouvertes = !reprises || parMatricule.isEmpty() ? Map.of()
        : dettes.ouvertes(parMatricule.values().iterator().next().getAnneeAcademique()
            .getDateDebut(), parMatricule.values().stream()
            .map(i -> i.getEtudiant().getId()).toList());
    return new Contexte(parMatricule, enseignements, existantes, ouvertes);
  }

  /**
   * Inscriptions annuelles, enseignements de l'année par EC, couples déjà enregistrés, dettes
   * ouvertes des étudiants qui ont un historique (motif DETTE seulement).
   */
  private record Contexte(Map<String, InscriptionAnnuelle> inscriptions,
      Map<String, List<Enseignement>> enseignements, Set<String> existantes,
      Map<Long, DettesEtudiant> dettes) {}
}
