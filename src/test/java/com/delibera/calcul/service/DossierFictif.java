package com.delibera.calcul.service;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;

import com.delibera.calcul.domaine.Dette;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.MotifInscriptionEC;
import com.delibera.importation.domaine.Note;
import com.delibera.importation.domaine.OrigineAcquis;
import com.delibera.importation.domaine.OrigineNote;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.importation.domaine.StatutNote;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Evaluation;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionEnseignement;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionTypeEvaluation;
import com.delibera.referentiel.domaine.NatureEvaluation;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.referentiel.domaine.UE;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Dossier d'un étudiant fictif, construit UE par UE, pour les tests de M6. Chaque EC a une
 * session normale (100 %) et un rattrapage ; une note nulle est une note manquante.
 */
final class DossierFictif {

  private static final AtomicLong IDS = new AtomicLong(5000L);

  final ReferentielFictif ref;
  final InscriptionAnnuelle inscription;
  final List<InscriptionPedagogique> pedagogiques = new ArrayList<>();
  final List<Note> notes = new ArrayList<>();
  final List<AcquisEC> acquis = new ArrayList<>();
  final List<Dette> dettes = new ArrayList<>();
  /** Dernière situation calculée par le test. */
  SituationAcademique situation;

  DossierFictif(ReferentielFictif ref, Niveau niveau, Filiere filiere) {
    this.ref = ref;
    Etudiant etudiant = avecId(new Etudiant("ETU-" + id(), "Test", "Fictif", null), id());
    inscription = avecId(new InscriptionAnnuelle(etudiant, ref.annee,
        new Placement(niveau, filiere, null, null), StatutInscription.NOUVEAU, null, null), id());
  }

  static long id() {
    return IDS.incrementAndGet();
  }

  static EC ec(String code) {
    return avecId(new EC(code, "EC " + code), id());
  }

  /** UE d'un seul EC de {@code credits} crédits. */
  DossierFictif ue(int credits, String note) {
    return ueAvecRattrapage(credits, note, null);
  }

  /** UE d'un seul EC nommé. */
  DossierFictif ue(String codeEc, int credits, String note) {
    return uePlusieursEc(codeEc, new int[] {credits}, new String[] {note});
  }

  DossierFictif ueAvecRattrapage(int credits, String sn, String rat) {
    InscriptionPedagogique ip = inscrire(maquette("UE-" + id(), new String[] {"EC-" + id()},
        new int[] {credits}).getEnseignements().getFirst());
    noter(ip, 0, sn);
    noter(ip, 1, rat);
    return this;
  }

  /** UE de plusieurs EC (codes {@code prefixe-1}, {@code prefixe-2}…). */
  DossierFictif uePlusieursEc(String prefixe, int[] credits, String[] notesSn) {
    String[] codes = new String[credits.length];
    for (int i = 0; i < credits.length; i++) {
      codes[i] = credits.length == 1 ? prefixe : prefixe + "-" + (i + 1);
    }
    MaquetteUE m = maquette("UE-" + prefixe, codes, credits);
    for (int i = 0; i < credits.length; i++) {
      noter(inscrire(m.getEnseignements().get(i)), 0, notesSn[i]);
    }
    return this;
  }

  DossierFictif acquis(int credits) {
    acquis.add(new AcquisEC(inscription.getEtudiant(), ec("EC-ACQ" + id()), ref.annee, credits,
        OrigineAcquis.IMPORT_HISTORIQUE, LocalDate.of(2026, 7, 31), null));
    return this;
  }

  DossierFictif detteAnterieure(EC ec, int credits, Niveau niveau) {
    dettes.add(new Dette(ec, credits, niveau, ref.annee));
    return this;
  }

  DossierEtudiant dossier() {
    return new DossierEtudiant(inscription, pedagogiques, notes, acquis, dettes, Map.of());
  }

  private InscriptionPedagogique inscrire(Enseignement e) {
    InscriptionPedagogique ip = avecId(new InscriptionPedagogique(inscription, e,
        MotifInscriptionEC.NORMAL, null), id());
    pedagogiques.add(ip);
    return ip;
  }

  private void noter(InscriptionPedagogique ip, int type, String valeur) {
    if (valeur == null) {
      return;
    }
    TypeEvaluation t = ip.getEnseignement().getTypesEvaluation().get(type);
    Evaluation ev = avecId(new Evaluation(t, t.estRattrapage() ? ref.sessionRattrapage
        : ref.sessionNormale, t.getLibelle(), null), id());
    notes.add(avecId(new Note(ip, ev, new BigDecimal(valeur), StatutNote.PRESENT,
        OrigineNote.IMPORT, LocalDateTime.of(2027, 1, 25, 10, 0), null), id()));
  }

  private MaquetteUE maquette(String codeUe, String[] codesEc, int[] credits) {
    List<DefinitionEnseignement> definitions = new ArrayList<>();
    for (int i = 0; i < codesEc.length; i++) {
      definitions.add(new DefinitionEnseignement(ec(codesEc[i]), credits[i], List.of(
          new DefinitionTypeEvaluation(NatureEvaluation.SN, "SN", new BigDecimal("100")),
          new DefinitionTypeEvaluation(NatureEvaluation.RAT, "Rattrapage",
              new BigDecimal("100")))));
    }
    MaquetteUE m = avecId(new MaquetteUE(avecId(new UE(codeUe, "UE " + codeUe), id()),
        inscription.getNiveau(), ref.s1, true, List.of(inscription.getFiliere()), List.of(),
        definitions), id());
    for (Enseignement e : m.getEnseignements()) {
      avecId(e, id());
      e.getTypesEvaluation().forEach(t -> avecId(t, id()));
    }
    return m;
  }
}
