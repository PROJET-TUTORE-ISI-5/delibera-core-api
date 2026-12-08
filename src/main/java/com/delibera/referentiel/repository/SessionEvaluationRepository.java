package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.TypeSession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Sessions d'évaluation de l'école courante (filtre d'isolation). Réservé au module M3. */
public interface SessionEvaluationRepository extends JpaRepository<SessionEvaluation, Long> {

  List<SessionEvaluation> findByAnneeAcademiqueIdOrderByDateDebut(Long anneeId);

  Optional<SessionEvaluation> findByAnneeAcademiqueIdAndType(Long anneeId, TypeSession type);
}
