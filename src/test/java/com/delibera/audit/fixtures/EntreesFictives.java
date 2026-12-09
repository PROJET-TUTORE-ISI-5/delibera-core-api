package com.delibera.audit.fixtures;

import com.delibera.audit.domaine.JournalAudit;
import java.time.LocalDateTime;
import org.springframework.test.util.ReflectionTestUtils;

/** Entrées du journal pour les tests de la consultation (CU11). */
public final class EntreesFictives {

  private EntreesFictives() {}

  /** Décision du jury sur le dossier SJI24-0157, dans la délibération donnée. */
  public static JournalAudit decision(Long ecoleId, Long auteurId, Long deliberationId,
      LocalDateTime dateUtc) {
    return JournalAudit.action("DECISION_JURY", dateUtc)
        .objet("SituationAcademique", 5501L)
        .deliberation(deliberationId)
        .resume("SJI24-0157 · NGONO Paul : Sous condition → Admis")
        .motif("Assiduité et progression en Génie logiciel")
        .valeurs("{\"decision\":\"SOUS_CONDITION\"}", "{\"decision\":\"ADMIS\"}")
        .auteur(auteurId, ecoleId, "196.168.12.4")
        .construire();
  }

  /** Création d'une classe du référentiel. */
  public static JournalAudit classeCreee(Long ecoleId, Long auteurId, LocalDateTime dateUtc) {
    return JournalAudit.action("REFERENTIEL_CLASSE_CREATION", dateUtc)
        .objet("Classe", 301L)
        .resume("Ing 3 ISI A")
        .valeurs(null, "{\"libelle\":\"Ing 3 ISI A\"}")
        .auteur(auteurId, ecoleId, "196.168.12.5")
        .construire();
  }

  /** Création d'une école par la plateforme : entrée sans école. */
  public static JournalAudit ecoleCreee(Long auteurId, LocalDateTime dateUtc) {
    return JournalAudit.action("ECOLE_CREEE", dateUtc)
        .objet("Ecole", 77L)
        .resume("École fictive créée")
        .auteur(auteurId, null, "196.168.12.9")
        .construire();
  }

  /** Donne un identifiant à une entrée non enregistrée. */
  public static JournalAudit avecId(JournalAudit entree, Long id) {
    ReflectionTestUtils.setField(entree, "id", id);
    return entree;
  }
}
