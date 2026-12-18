package com.delibera.importation.service;

import static com.delibera.importation.service.ControleLigne.cle;

import com.delibera.audit.service.AuditService;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.Note;
import com.delibera.importation.domaine.OrigineNote;
import com.delibera.importation.domaine.StatutNote;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.repository.InscriptionPedagogiqueRepository;
import com.delibera.importation.repository.NoteRepository;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Evaluation;
import com.delibera.referentiel.domaine.NatureEvaluation;
import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.referentiel.domaine.TypeSession;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.service.ControleAccesService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Notes de la session normale (type {@code NOTES}) et du rattrapage ({@code NOTES_RATTRAPAGE},
 * CU07), lot 4 de M5.
 *
 * <p>Chaque ligne donne la note d'un étudiant, inscrit à l'enseignement de l'EC, à une évaluation
 * de la session : le type d'évaluation de l'enseignement est désigné par sa nature (toujours
 * {@code RAT} au rattrapage), l'évaluation par son libellé (par défaut celui du type), créée au
 * besoin dans M3. Une note n'est jamais écrasée (BNF04) : une note active de la même évaluation
 * est remplacée, reste en base inactive et le remplacement est journalisé ({@code
 * NOTE_REMPLACEE}) ; une note identique à la note active est ignorée (décision 0012).
 */
abstract class TraitementNotes implements TraitementImport {

  static final String ENTITE = "Note";
  static final String NOTE_REMPLACEE = "NOTE_REMPLACEE";

  private static final String MATRICULE = "matricule";
  private static final String CODE_EC = "code_ec";
  private static final String TYPE_EVALUATION = "type_evaluation";
  private static final String EVALUATION = "evaluation";
  private static final String DATE_EVALUATION = "date_evaluation";
  private static final String NOTE = "note";
  private static final String STATUT = "statut";

  private final Dependances dependances;

  TraitementNotes(Dependances dependances) {
    this.dependances = dependances;
  }

  /** Session des notes du fichier. */
  abstract TypeSession session();

  /** Notes de la session normale : CC, TP et SN. */
  @Component
  static class Normale extends TraitementNotes {

    Normale(Dependances dependances) {
      super(dependances);
    }

    @Override
    public TypeDonneesImport type() {
      return TypeDonneesImport.NOTES;
    }

    @Override
    TypeSession session() {
      return TypeSession.NORMALE;
    }
  }

  /** Notes de la session de rattrapage (CU07) : RAT. */
  @Component
  static class Rattrapage extends TraitementNotes {

    Rattrapage(Dependances dependances) {
      super(dependances);
    }

    @Override
    public TypeDonneesImport type() {
      return TypeDonneesImport.NOTES_RATTRAPAGE;
    }

    @Override
    TypeSession session() {
      return TypeSession.RATTRAPAGE;
    }
  }

  /** Services et dépôts communs aux deux traitements. */
  @Component
  record Dependances(ReferentielService referentiel, InscriptionAnnuelleRepository annuelles,
      InscriptionPedagogiqueRepository pedagogiques, NoteRepository notes,
      ControleAccesService acces, AuditService audit, Clock horloge) {

    /** Horloge UTC du système ; les tests passent une horloge fixe au constructeur canonique. */
    @Autowired
    Dependances(ReferentielService referentiel, InscriptionAnnuelleRepository annuelles,
        InscriptionPedagogiqueRepository pedagogiques, NoteRepository notes,
        ControleAccesService acces, AuditService audit) {
      this(referentiel, annuelles, pedagogiques, notes, acces, audit, Clock.systemUTC());
    }
  }

  @Override
  public List<AnomalieVue> controler(Long anneeId, List<LigneImport> lignes) {
    Contexte contexte = contexte(anneeId, lignes);
    PerimetreImport perimetre = new PerimetreImport(dependances.acces(), type().getPermission());
    Set<String> vues = new HashSet<>();
    Map<String, LocalDate> dates = new HashMap<>();
    List<AnomalieVue> anomalies = new ArrayList<>();
    for (LigneImport ligne : lignes) {
      ControleLigne controle = new ControleLigne(ligne.numero(), anomalies);
      NoteLue lue = lire(contexte, ligne, controle);
      if (lue == null) {
        continue;
      }
      perimetre.controler(lue.inscription().getInscriptionAnnuelle().getNiveau(), MATRICULE,
          controle);
      LocalDate date = lue.date() == null ? null
          : dates.putIfAbsent(lue.cleEvaluation(), lue.date());
      if (date != null && !date.equals(lue.date())) {
        controle.anomalie(DATE_EVALUATION, CodesAnomalie.DATE_EVALUATION_INCOHERENTE,
            "L'évaluation « " + lue.libelle() + " » de l'EC " + ligne.valeur(CODE_EC)
                + " a déjà la date " + date + " plus haut dans le fichier.");
      }
      if (!vues.add(lue.cle())) {
        controle.anomalie(EVALUATION, CodesAnomalie.DOUBLON_FICHIER, "L'étudiant "
            + ligne.valeur(MATRICULE) + " a déjà une note pour cette évaluation de l'EC "
            + ligne.valeur(CODE_EC) + " plus haut dans le fichier.");
      }
    }
    return anomalies;
  }

  @Override
  public int enregistrer(Long importId, Long anneeId, List<LigneImport> lignes) {
    Contexte contexte = contexte(anneeId, lignes);
    LocalDateTime maintenant = LocalDateTime.now(dependances.horloge());
    Map<String, Evaluation> evaluations = new HashMap<>();
    Map<String, Note> actives = dependances.notes().actives(contexte.pedagogiques().keySet())
        .stream().collect(Collectors.toMap(
            n -> n.getInscriptionPedagogique().getId() + "|" + n.getEvaluation().getId(),
            Function.identity()));
    List<NoteLue> lues = lignes.stream()
        .map(l -> lire(contexte, l, new ControleLigne(l.numero(), new ArrayList<>())))
        .toList();
    // Date d'une évaluation : la première date donnée dans le fichier (les autres concordent).
    Map<String, LocalDate> dates = new HashMap<>();
    lues.stream().filter(l -> l.date() != null)
        .forEach(l -> dates.putIfAbsent(l.cleEvaluation(), l.date()));
    List<Note> nouvelles = new ArrayList<>();
    List<Remplacement> remplacements = new ArrayList<>();
    for (NoteLue lue : lues) {
      Evaluation evaluation = evaluations.computeIfAbsent(lue.cleEvaluation(),
          c -> dependances.referentiel().evaluation(lue.type(), contexte.session(),
              lue.libelle(), dates.get(c)));
      Note ancienne = actives.get(lue.inscription().getId() + "|" + evaluation.getId());
      if (ancienne != null && ancienne.memeResultat(lue.valeur(), lue.statut())) {
        // Note identique à la note active : rien à remplacer (décision 0012).
        continue;
      }
      Note nouvelle = new Note(lue.inscription(), evaluation, lue.valeur(), lue.statut(),
          OrigineNote.IMPORT, maintenant, importId);
      if (ancienne != null) {
        ancienne.remplacerPar(nouvelle);
        remplacements.add(new Remplacement(ancienne, nouvelle));
      }
      nouvelles.add(nouvelle);
    }
    // Les anciennes notes sont désactivées avant l'insertion des nouvelles : une seule note
    // active par inscription et par évaluation (index unique partiel).
    dependances.notes().flush();
    dependances.notes().saveAll(nouvelles);
    remplacements.forEach(r -> dependances.audit().journaliser(NOTE_REMPLACEE, ENTITE,
        r.ancienne().getId(), trace(r.ancienne()), trace(r.nouvelle())));
    // Une ligne identique à la note active compte comme importée : sa note est à jour.
    return lues.size();
  }

  /** Trace d'une note pour le journal : jamais plus que son identifiant et son résultat. */
  static Map<String, Object> trace(Note note) {
    Map<String, Object> trace = new LinkedHashMap<>();
    trace.put("id", note.getId());
    trace.put("valeur", note.getValeur());
    trace.put("statut", note.getStatut());
    trace.put("origine", note.getOrigine());
    return trace;
  }

  // --- Lecture d'une ligne ---

  /** Note lue et rattachée ; nulle si la ligne est en anomalie. */
  private NoteLue lire(Contexte contexte, LigneImport ligne, ControleLigne controle) {
    int avant = controle.anomalies().size();
    StatutNote statut = statut(ligne.valeur(STATUT));
    if (statut == null && !ligne.valeur(STATUT).isEmpty()) {
      controle.anomalie(STATUT, CodesAnomalie.STATUT_NOTE_INCONNU, "Statut inconnu : "
          + ligne.valeur(STATUT) + " (attendu : PRESENT, ABSENT, ABSENT_JUSTIFIE, FRAUDE ou "
          + "DISPENSE).");
    }
    BigDecimal valeur = TraitementMaquette.decimal(ligne.valeur(NOTE));
    if (valeur == null && !ligne.valeur(NOTE).isEmpty()) {
      controle.anomalie(NOTE, CodesAnomalie.NOMBRE_INVALIDE, "Note illisible : "
          + ligne.valeur(NOTE) + ".");
    } else if (statut != null) {
      Note.valeurInvalide(valeur, statut)
          .ifPresent(message -> controle.anomalie(NOTE, Note.NOTE_INVALIDE, message));
    }
    LocalDate date = ControleLigne.date(ligne.valeur(DATE_EVALUATION)).orElse(null);
    if (date == null && !ligne.valeur(DATE_EVALUATION).isEmpty()) {
      controle.anomalie(DATE_EVALUATION, CodesAnomalie.DATE_INVALIDE, "Date illisible : "
          + ligne.valeur(DATE_EVALUATION) + " (attendu : AAAA-MM-JJ ou JJ/MM/AAAA).");
    }
    controle.longueur(EVALUATION, ligne.valeur(EVALUATION), Evaluation.LONGUEUR_LIBELLE);
    NatureEvaluation nature = nature(ligne, controle);
    if (contexte.session() == null) {
      controle.anomalie(null, CodesAnomalie.SESSION_ABSENTE, "La session "
          + session().name().toLowerCase(Locale.ROOT) + " de l'année n'est pas définie (M3).");
    }
    InscriptionPedagogique inscription = inscription(contexte, ligne, controle);
    TypeEvaluation type = inscription == null || nature == null ? null
        : typeEvaluation(inscription, nature, ligne, controle);
    if (controle.anomalies().size() > avant || type == null || statut == null) {
      return null;
    }
    String libelle = ligne.valeur(EVALUATION).isEmpty() ? type.getLibelle()
        : ligne.valeur(EVALUATION);
    return new NoteLue(inscription, type, libelle, date, valeur, statut);
  }

  private NatureEvaluation nature(LigneImport ligne, ControleLigne controle) {
    if (session() == TypeSession.RATTRAPAGE) {
      return NatureEvaluation.RAT;
    }
    String valeur = ligne.valeur(TYPE_EVALUATION);
    if (valeur.isEmpty()) {
      return null;
    }
    NatureEvaluation nature;
    try {
      nature = NatureEvaluation.valueOf(valeur.strip().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      controle.anomalie(TYPE_EVALUATION, CodesAnomalie.TYPE_EVALUATION_INCONNU,
          "Type d'évaluation inconnu : " + valeur + " (attendu : CC, TP ou SN).");
      return null;
    }
    if (nature == NatureEvaluation.RAT) {
      controle.anomalie(TYPE_EVALUATION, CodesAnomalie.RAT_HORS_RATTRAPAGE, "Une note RAT "
          + "s'importe avec le type « Notes de la session de rattrapage ».");
      return null;
    }
    return nature;
  }

  /** Inscription de l'étudiant à l'enseignement de l'EC ; nulle et signalée sinon. */
  private static InscriptionPedagogique inscription(Contexte contexte, LigneImport ligne,
      ControleLigne controle) {
    String matricule = ligne.valeur(MATRICULE);
    String codeEc = ligne.valeur(CODE_EC);
    if (matricule.isEmpty() || codeEc.isEmpty()) {
      return null;
    }
    InscriptionAnnuelle annuelle = contexte.annuelles().get(matricule);
    if (annuelle == null) {
      controle.anomalie(MATRICULE, CodesAnomalie.ETUDIANT_NON_INSCRIT, "L'étudiant "
          + matricule + " n'a pas d'inscription annuelle pour cette année.");
      return null;
    }
    List<InscriptionPedagogique> deLEc = contexte.pedagogiques().values().stream()
        .filter(ip -> ip.getInscriptionAnnuelle().getId().equals(annuelle.getId()))
        .filter(ip -> cle(ip.getEnseignement().getEc().getCodeEC()).equals(cle(codeEc)))
        .toList();
    if (deLEc.size() == 1) {
      return deLEc.getFirst();
    }
    if (deLEc.size() > 1) {
      controle.anomalie(CODE_EC, CodesAnomalie.ENSEIGNEMENT_AMBIGU, "L'étudiant " + matricule
          + " est inscrit à plusieurs enseignements de l'EC " + codeEc + ".");
    } else if (!contexte.ecs().contains(cle(codeEc))) {
      controle.anomalie(CODE_EC, CodesAnomalie.EC_INCONNU, "EC inconnu dans l'école : "
          + codeEc + ".");
    } else {
      controle.anomalie(CODE_EC, CodesAnomalie.NON_INSCRIT_ENSEIGNEMENT, "L'étudiant "
          + matricule + " n'est pas inscrit à l'enseignement de l'EC " + codeEc
          + " cette année.");
    }
    return null;
  }

  /**
   * Type d'évaluation de l'enseignement de cette nature ; s'il y en a plusieurs, celui dont le
   * libellé est celui de la colonne {@code evaluation}.
   */
  private static TypeEvaluation typeEvaluation(InscriptionPedagogique inscription,
      NatureEvaluation nature, LigneImport ligne, ControleLigne controle) {
    String codeEc = inscription.getEnseignement().getEc().getCodeEC();
    List<TypeEvaluation> types = inscription.getEnseignement().getTypesEvaluation().stream()
        .filter(t -> t.getNature() == nature).toList();
    if (types.isEmpty()) {
      controle.anomalie(nature == NatureEvaluation.RAT ? CODE_EC : TYPE_EVALUATION,
          CodesAnomalie.TYPE_EVALUATION_ABSENT, "L'EC " + codeEc
              + " ne prévoit pas d'évaluation " + nature + " dans la maquette.");
      return null;
    }
    if (types.size() == 1) {
      return types.getFirst();
    }
    String libelle = ligne.valeur(EVALUATION);
    Optional<TypeEvaluation> parLibelle = types.stream()
        .filter(t -> !libelle.isEmpty() && cle(t.getLibelle()).equals(cle(libelle)))
        .findFirst();
    if (parLibelle.isEmpty()) {
      controle.anomalie(EVALUATION, CodesAnomalie.TYPE_EVALUATION_AMBIGU, "L'EC " + codeEc
          + " prévoit plusieurs évaluations " + nature + " ("
          + types.stream().map(TypeEvaluation::getLibelle).collect(Collectors.joining(", "))
          + ") : indiquer l'une d'elles dans la colonne evaluation.");
    }
    return parLibelle.orElse(null);
  }

  private static StatutNote statut(String valeur) {
    try {
      return valeur.isEmpty() ? null
          : StatutNote.valueOf(valeur.strip().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  // --- Rattachement ---

  private Contexte contexte(Long anneeId, List<LigneImport> lignes) {
    SessionEvaluation session = dependances.referentiel().sessions(anneeId).stream()
        .filter(s -> s.getType() == session()).findFirst().orElse(null);
    Set<String> matricules = lignes.stream().map(l -> l.valeur(MATRICULE))
        .filter(m -> !m.isEmpty()).collect(Collectors.toSet());
    Map<String, InscriptionAnnuelle> annuelles = matricules.isEmpty() ? Map.of()
        : dependances.annuelles().deMatricules(anneeId, matricules).stream()
            .collect(Collectors.toMap(i -> i.getEtudiant().getMatricule(),
                Function.identity()));
    Map<Long, InscriptionPedagogique> pedagogiques = annuelles.isEmpty() ? Map.of()
        : dependances.pedagogiques().deInscriptions(annuelles.values().stream()
            .map(InscriptionAnnuelle::getId).toList()).stream()
            .collect(Collectors.toMap(InscriptionPedagogique::getId, Function.identity()));
    Set<String> ecs = dependances.referentiel().ecs().stream().map(EC::getCodeEC)
        .map(ControleLigne::cle).collect(Collectors.toSet());
    return new Contexte(session, annuelles, pedagogiques, ecs);
  }

  /** Session, inscriptions des étudiants du fichier, codes d'EC de l'école. */
  private record Contexte(SessionEvaluation session, Map<String, InscriptionAnnuelle> annuelles,
      Map<Long, InscriptionPedagogique> pedagogiques, Set<String> ecs) {}

  /** Ligne lue et rattachée. */
  private record NoteLue(InscriptionPedagogique inscription, TypeEvaluation type,
      String libelle, LocalDate date, BigDecimal valeur, StatutNote statut) {

    /** Même étudiant, même enseignement, même évaluation. */
    String cle() {
      return inscription.getId() + "|" + cleEvaluation();
    }

    /** Même évaluation : même type d'évaluation et même libellé. */
    String cleEvaluation() {
      return type.getId() + "|" + ControleLigne.cle(libelle);
    }
  }

  /** Note remplacée et note qui la remplace. */
  private record Remplacement(Note ancienne, Note nouvelle) {}
}
