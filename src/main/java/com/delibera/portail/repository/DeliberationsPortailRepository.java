package com.delibera.portail.repository;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.Deliberation;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Délibérations et décisions lues par le portail (M10), dans l'école courante. */
public interface DeliberationsPortailRepository extends Repository<Deliberation, Long> {

  /** La délibération d'une année et d'un niveau (une au plus, {@code uk_deliberation_annee_niveau}). */
  @Query("select d from Deliberation d where d.annee.id = :anneeId and d.niveau.id = :niveauId")
  Optional<Deliberation> deLAnneeEtDuNiveau(Long anneeId, Long niveauId);

  Optional<Deliberation> findById(Long id);

  /** Décision du jury sur une proposition ; vide si le jury n'a pas statué. */
  @Query("select dj.etat from DecisionJury dj where dj.proposition.id = :propositionId")
  Optional<EtatDecision> decisionSur(Long propositionId);
}
