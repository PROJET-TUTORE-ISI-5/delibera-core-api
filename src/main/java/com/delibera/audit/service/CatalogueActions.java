package com.delibera.audit.service;

import com.delibera.audit.service.VuesAudit.ActionVue;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Libellé et catégorie de chaque code d'action (SPEC, section 8 ; décision du 09/12/2026 :
 * catalogue de lecture). Les modules écrivent toujours des chaînes : un code inconnu s'affiche
 * tel quel, dans la catégorie {@link CategorieAction#AUTRE}.
 */
final class CatalogueActions {

  /** Préfixe des actions du référentiel : {@code REFERENTIEL_<ENTITE>_<ACTION>} (M3). */
  static final String PREFIXE_REFERENTIEL = "REFERENTIEL_";

  private static final Map<String, ActionVue> ACTIONS = new LinkedHashMap<>();

  /** Objet du référentiel : libellé et genre, pour accorder le participe. */
  private record ObjetReferentiel(String libelle, boolean feminin) {}

  private static final Map<String, ObjetReferentiel> OBJETS = new LinkedHashMap<>();
  private static final Map<String, String> ACTIONS_REFERENTIEL = new LinkedHashMap<>();

  static {
    // M1 – Sécurité et accès
    securite("CONNEXION_ECHOUEE", "Connexion échouée");
    securite("COMPTE_VERROUILLE", "Compte verrouillé");
    securite("REFUS_ACCES", "Refus d'accès");
    securite("REEMPLOI_JETON_RENOUVELLEMENT", "Réemploi d'un jeton de renouvellement");
    securite("DOUBLE_AUTHENTIFICATION_REINITIALISEE", "Double authentification réinitialisée");
    securite("APPLICATION_AUTHENTIFICATION_ENREGISTREE", "Application d'authentification "
        + "enregistrée");
    securite("APPLICATION_AUTHENTIFICATION_CHANGEE", "Application d'authentification changée");
    autre("CONNEXION_REUSSIE", "Connexion");
    autre("DECONNEXION", "Déconnexion");
    autre("COMPTE_CREE", "Compte créé");
    autre("COMPTE_ACTIVE", "Compte activé");
    autre("COMPTE_MODIFIE", "Compte modifié");
    autre("COMPTE_DESACTIVE", "Compte désactivé");
    autre("COMPTE_REACTIVE", "Compte réactivé");
    autre("COMPTE_DEVERROUILLE", "Compte déverrouillé");
    autre("COMPTE_SUPPRIME", "Compte supprimé");
    autre("ROLE_CREE", "Rôle créé");
    autre("ROLE_MODIFIE", "Rôle modifié");
    autre("ROLE_SUPPRIME", "Rôle supprimé");
    autre("ROLE_AFFECTE", "Rôle affecté");
    autre("ROLE_RETIRE", "Rôle retiré");
    autre("MOT_DE_PASSE_CHANGE", "Mot de passe changé");
    autre("MOT_DE_PASSE_REINITIALISE", "Mot de passe réinitialisé");
    autre("LIEN_ACTIVATION_RENVOYE", "Lien d'activation renvoyé");
    autre("SESSION_FERMEE", "Session fermée");
    // M10 – Portail étudiant (décision 0048)
    securite("CONNEXION_ETUDIANT_ECHOUEE", "Connexion d'un étudiant échouée");
    autre("CODE_ACCES_ETUDIANT_EMIS", "Code d'accès étudiant émis");
    autre("CODES_ACCES_ETUDIANTS_EMIS", "Codes d'accès étudiants émis");
    autre("COMPTE_ETUDIANT_ACTIVE", "Accès étudiant activé");
    // M2 – Écoles clientes
    autre("ECOLE_CREEE", "École créée");
    autre("ECOLE_MODIFIEE", "École modifiée");
    autre("ECOLE_SUSPENDUE", "École suspendue");
    autre("ECOLE_REACTIVEE", "École réactivée");
    autre("ECOLE_ADMINISTRATEUR_INVITE", "Administrateur invité");
    autre("ECOLE_ADMINISTRATEUR_REMPLACE", "Administrateur remplacé");
    autre("ECOLE_LIEN_ADMINISTRATEUR_RENVOYE", "Lien de l'administrateur renvoyé");
    // M4 – Règles et paramètres
    autre("REGLE_CREEE", "Règle créée");
    autre("REGLE_MODIFIEE", "Règle modifiée");
    autre("REGLE_NOUVELLE_VERSION", "Nouvelle version de règle");
    autre("REGLE_ACTIVEE", "Règle activée");
    autre("REGLE_ARCHIVEE", "Règle archivée");
    autre("PARAMETRES_CREES", "Paramètres créés");
    autre("PARAMETRES_MODIFIES", "Paramètres modifiés");
    autre("PARAMETRES_NOUVELLE_VERSION", "Nouvelle version de paramètres");
    autre("PARAMETRES_ACTIVES", "Paramètres activés");
    autre("PARAMETRES_ARCHIVES", "Paramètres archivés");
    // M5 – Import
    note("IMPORT_ANALYSE", "Fichier analysé (aperçu)");
    note("IMPORT_VALIDE", "Import validé");
    note("IMPORT_CORRIGE", "Aperçu corrigé avant validation");
    note("IMPORT_REFUSE", "Import refusé");
    note("NOTE_SAISIE", "Note saisie");
    note("NOTE_REMPLACEE", "Note remplacée");
    note("NOTE_RAT_CONFIRMEE", "Note de rattrapage confirmée");
    note("NOTE_RAT_EXCLUE", "Note de rattrapage exclue");
    // M7 – Délibération et jury
    note("RELEVEMENT_NOTE", "Relèvement de note");
    deliberation("DELIBERATION_CREEE", "Délibération créée");
    deliberation("JURY_CONSTITUE", "Jury constitué");
    deliberation("PRE_DELIBERATION", "Pré-délibération lancée");
    deliberation("SEANCE_OUVERTE", "Séance ouverte");
    deliberation("DECISION_JURY", "Décision du jury");
    deliberation("DELIBERATION_CLOTUREE", "Délibération clôturée");
    deliberation("RESULTATS_PUBLIES", "Résultats publiés");
    deliberation("REOUVERTURE_DEMANDEE", "Réouverture demandée");
    deliberation("REOUVERTURE", "Réouverture autorisée");
    deliberation("RECALCUL_SITUATION", "Dossier recalculé");
    autre("RECLAMATION_ENREGISTREE", "Réclamation enregistrée");
    autre("RECLAMATION_CLOTUREE", "Réclamation close");
    // M8 – Documents ; M9 – Audit ; M10 – Notifications
    autre("PV_GENERE", "PV généré");
    autre("PV_SIGNE", "PV signé");
    autre("LISTES_GENEREES", "Listes par décision générées");
    autre("STATISTIQUES_EXPORTEES", "Statistiques exportées");
    autre("JOURNAL_EXPORTE", "Journal exporté");
    autre("COURRIEL_ECHEC", "Échec d'envoi d'un courriel");

    // M3 – Référentiel
    OBJETS.put("ANNEE", new ObjetReferentiel("Année académique", true));
    OBJETS.put("SEMESTRE", new ObjetReferentiel("Semestre", false));
    OBJETS.put("SESSION", new ObjetReferentiel("Session d'évaluation", true));
    OBJETS.put("CYCLE", new ObjetReferentiel("Cycle", false));
    OBJETS.put("NIVEAU", new ObjetReferentiel("Niveau", false));
    OBJETS.put("FILIERE", new ObjetReferentiel("Filière", true));
    OBJETS.put("SPECIALITE", new ObjetReferentiel("Spécialité", true));
    OBJETS.put("CLASSE", new ObjetReferentiel("Classe", true));
    OBJETS.put("UE", new ObjetReferentiel("UE", true));
    OBJETS.put("EC", new ObjetReferentiel("EC", false));
    OBJETS.put("MAQUETTE", new ObjetReferentiel("Maquette", true));
    ACTIONS_REFERENTIEL.put("CREATION", "créé");
    ACTIONS_REFERENTIEL.put("MODIFICATION", "modifié");
    ACTIONS_REFERENTIEL.put("SUPPRESSION", "supprimé");
    ACTIONS_REFERENTIEL.put("OUVERTURE", "ouvert");
    ACTIONS_REFERENTIEL.put("CLOTURE", "clôturé");
    ACTIONS_REFERENTIEL.put("ARCHIVAGE", "archivé");
  }

  private CatalogueActions() {}

  private static void securite(String code, String libelle) {
    ACTIONS.put(code, new ActionVue(code, libelle, CategorieAction.SECURITE));
  }

  private static void note(String code, String libelle) {
    ACTIONS.put(code, new ActionVue(code, libelle, CategorieAction.NOTE));
  }

  private static void deliberation(String code, String libelle) {
    ACTIONS.put(code, new ActionVue(code, libelle, CategorieAction.DELIBERATION));
  }

  private static void autre(String code, String libelle) {
    ACTIONS.put(code, new ActionVue(code, libelle, CategorieAction.AUTRE));
  }

  /** Libellé et catégorie d'un code ; un code inconnu garde son code pour libellé. */
  static ActionVue decrire(String code) {
    ActionVue connue = ACTIONS.get(code);
    if (connue != null) {
      return connue;
    }
    if (code != null && code.startsWith(PREFIXE_REFERENTIEL)) {
      for (Map.Entry<String, ObjetReferentiel> objet : OBJETS.entrySet()) {
        String debut = PREFIXE_REFERENTIEL + objet.getKey() + "_";
        if (code.startsWith(debut)) {
          String participe = ACTIONS_REFERENTIEL.get(code.substring(debut.length()));
          if (participe != null) {
            return new ActionVue(code, objet.getValue().libelle() + " "
                + participe + (objet.getValue().feminin() ? "e" : ""), CategorieAction.AUTRE);
          }
        }
      }
    }
    return new ActionVue(code, code, CategorieAction.AUTRE);
  }

  /**
   * Codes du catalogue d'une catégorie (filtre par catégorie, décision 0035). Les actions du
   * référentiel et les codes inconnus sont tous dans {@link CategorieAction#AUTRE}.
   */
  static List<String> codes(CategorieAction categorie) {
    return ACTIONS.values().stream().filter(a -> a.categorie() == categorie)
        .map(ActionVue::code).toList();
  }

  /**
   * Toutes les actions connues, pour le filtre « Action » : celles du catalogue, puis celles du
   * référentiel que M3 écrit (création et modification de chaque objet, suppression d'une
   * maquette, transitions d'une année).
   */
  static List<ActionVue> toutes() {
    List<ActionVue> actions = new ArrayList<>(ACTIONS.values());
    for (String objet : OBJETS.keySet()) {
      actions.add(decrire(PREFIXE_REFERENTIEL + objet + "_CREATION"));
      actions.add(decrire(PREFIXE_REFERENTIEL + objet + "_MODIFICATION"));
    }
    actions.add(decrire(PREFIXE_REFERENTIEL + "MAQUETTE_SUPPRESSION"));
    for (String transition : List.of("OUVERTURE", "CLOTURE", "ARCHIVAGE")) {
      actions.add(decrire(PREFIXE_REFERENTIEL + "ANNEE_" + transition));
    }
    return List.copyOf(actions);
  }
}
