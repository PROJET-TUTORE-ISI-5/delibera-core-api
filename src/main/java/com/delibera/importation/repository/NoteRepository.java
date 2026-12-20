package com.delibera.importation.repository;

import com.delibera.importation.domaine.Note;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Notes de l'école courante (filtre d'isolation). Réservé à M5. */
public interface NoteRepository extends JpaRepository<Note, Long> {

  /** Notes actives de ces inscriptions pédagogiques. */
  @Query("select n from Note n "
      + "where n.active = true and n.inscriptionPedagogique.id in :inscriptionIds")
  List<Note> actives(Collection<Long> inscriptionIds);

  /** Notes actives de ces inscriptions pédagogiques, avec leur évaluation et sa session. */
  @EntityGraph(attributePaths = {"evaluation", "evaluation.typeEvaluation",
      "evaluation.sessionEvaluation"})
  @Query("select n from Note n "
      + "where n.active = true and n.inscriptionPedagogique.id in :inscriptionIds")
  List<Note> activesAvecEvaluation(Collection<Long> inscriptionIds);
}
