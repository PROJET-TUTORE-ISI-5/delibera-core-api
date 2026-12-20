package com.delibera.referentiel.service;

import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Classe;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Evaluation;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Semestre;
import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.referentiel.domaine.TypeSession;
import com.delibera.referentiel.domaine.UE;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Lecture du référentiel par les autres modules (interface {@code IReferentiel} du cahier de
 * conception).
 *
 * <p>{@code cycle} et {@code niveau} servent à M1 (décision 0002) : elles renvoient des
 * {@code record} et ne connaissent pas les types de M1, M3 ne dépend pas de M1. Les autres
 * méthodes, pour M5 et M6, renvoient les entités comme le prévoit le SPEC (section 7) : à
 * utiliser dans la transaction de l'appelant. Aucune route ne les expose, d'où l'absence de
 * {@code @PreAuthorize}. Toutes ne voient que l'école courante (filtre d'isolation).
 */
public interface ReferentielService {

  /**
   * Cycle de l'école courante.
   *
   * @return vide si le cycle n'existe pas ou appartient à une autre école (filtre d'isolation)
   */
  Optional<CycleResume> cycle(Long cycleId);

  /**
   * Niveau de l'école courante, avec son cycle.
   *
   * @return vide si le niveau n'existe pas ou appartient à une autre école (filtre d'isolation)
   */
  Optional<NiveauResume> niveau(Long niveauId);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException année inconnue */
  AnneeAcademique anneeParCode(String code);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException niveau inconnu */
  Niveau niveauParCode(String code);

  /** Niveau suivant dans le parcours ; vide pour une sortie de parcours ou un niveau inconnu. */
  Optional<Niveau> niveauSuivant(Long niveauId);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException filière inconnue */
  Filiere filiereParCode(String code);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException UE inconnue */
  UE ueParCode(String codeUE);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException EC inconnu */
  EC ecParCode(String codeEC);

  /**
   * UE programmées pour l'année et le niveau, avec leurs filières, spécialités, enseignements et
   * types d'évaluation déjà chargés.
   */
  List<MaquetteUE> maquettes(Long anneeId, Long niveauId);

  /** La filière couvre le niveau. */
  boolean filiereCouvre(Long filiereId, Long niveauId);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException session non définie */
  SessionEvaluation session(Long anneeId, TypeSession type);

  /** Sessions de l'année (normale, rattrapage), sans erreur si aucune n'est définie (M5). */
  List<SessionEvaluation> sessions(Long anneeId);

  /**
   * Évaluation, avec son type, son enseignement et sa session (saisie manuelle d'une note, M5).
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException évaluation inconnue
   */
  Evaluation evaluationParId(Long evaluationId);

  /**
   * Évaluation existante de ce type, de cette session et de ce libellé, ou créée (décision
   * 0010) ; la date d'une évaluation existante n'est pas modifiée. Appelée par l'import des
   * notes (M5), qui tient déjà le type et la session.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code EVALUATION_INCOHERENTE}
   */
  Evaluation evaluation(TypeEvaluation type, SessionEvaluation session, String libelle,
      LocalDate date);

  // --- Par identifiant, pour M4 (règles et paramètres) ---

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException année inconnue */
  AnneeAcademique anneeParId(Long anneeId);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException cycle inconnu */
  Cycle cycleParId(Long cycleId);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException niveau inconnu */
  Niveau niveauParId(Long niveauId);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException filière inconnue */
  Filiere filiereParId(Long filiereId);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException spécialité inconnue */
  Specialite specialiteParId(Long specialiteId);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException UE inconnue */
  UE ueParId(Long ueId);

  /** Niveaux de l'école, avec leur cycle, dans l'ordre des cycles puis des numéros. */
  List<Niveau> niveaux();

  // --- Listes complètes, pour rattacher les lignes d'un fichier importé (M5) ---

  /** Années académiques de l'école, de la plus ancienne à la plus récente. */
  List<AnneeAcademique> annees();

  /** Filières de l'école, avec leur cycle et les niveaux qu'elles couvrent. */
  List<Filiere> filieres();

  /** Spécialités de l'école, avec leur filière. */
  List<Specialite> specialites();

  /** Classes de l'année, avec leur niveau, leur filière et leur spécialité. */
  List<Classe> classes(Long anneeId);

  /** Semestres de l'année, par rang. */
  List<Semestre> semestres(Long anneeId);

  /** Catalogue des UE de l'école. */
  List<UE> ues();

  /** Catalogue des EC de l'école. */
  List<EC> ecs();

  /**
   * UE programmées pour l'année, tous niveaux confondus, avec leurs filières, spécialités,
   * enseignements et types d'évaluation déjà chargés.
   */
  List<MaquetteUE> maquettes(Long anneeId);

  // --- Écriture, pour l'import de la maquette (M5) : sans contrôle d'accès ni journal propre,
  // l'import est contrôlé et journalisé par M5 ---

  /** Ajoute une UE au catalogue ; le code doit être libre dans l'école. */
  UE ajouter(UE ue);

  /** Ajoute un EC au catalogue ; le code doit être libre dans l'école. */
  EC ajouter(EC ec);

  /**
   * Programme une UE (avec ses enseignements et types d'évaluation).
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code MAQUETTE_DEJA_DEFINIE} si l'UE est
   *     déjà programmée à ce niveau et à ce semestre
   */
  MaquetteUE programmer(MaquetteUE maquette);
}
