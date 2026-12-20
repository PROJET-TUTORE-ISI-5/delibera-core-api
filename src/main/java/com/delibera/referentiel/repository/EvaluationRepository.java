package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.Evaluation;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Évaluations de l'école courante (filtre d'isolation). Réservé au module M3. */
public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {

  Optional<Evaluation> findByTypeEvaluationIdAndSessionEvaluationIdAndLibelle(
      Long typeEvaluationId, Long sessionId, String libelle);
}
