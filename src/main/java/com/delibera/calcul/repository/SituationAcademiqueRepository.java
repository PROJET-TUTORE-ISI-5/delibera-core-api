package com.delibera.calcul.repository;

import com.delibera.calcul.domaine.SituationAcademique;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Situations académiques (M6), lues et enregistrées par {@code SituationService} seul. */
public interface SituationAcademiqueRepository extends JpaRepository<SituationAcademique, Long> {

  Optional<SituationAcademique> findByDeliberationIdAndInscriptionAnnuelleIdAndEnVigueurTrue(
      Long deliberationId, Long inscriptionAnnuelleId);

  List<SituationAcademique> findByDeliberationIdAndEnVigueurTrueAndInscriptionAnnuelleIdIn(
      Long deliberationId, Collection<Long> inscriptionAnnuelleIds);

  List<SituationAcademique> findByDeliberationIdAndEnVigueurTrueOrderByIdAsc(
      Long deliberationId);

  List<SituationAcademique>
      findByDeliberationIdAndInscriptionAnnuelleIdOrderByNumeroVersionAsc(Long deliberationId,
          Long inscriptionAnnuelleId);
}
