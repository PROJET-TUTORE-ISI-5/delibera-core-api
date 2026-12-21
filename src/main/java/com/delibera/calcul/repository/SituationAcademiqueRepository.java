package com.delibera.calcul.repository;

import com.delibera.calcul.domaine.SituationAcademique;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Situations académiques (M6), lues et enregistrées par {@code SituationService} seul. */
public interface SituationAcademiqueRepository extends JpaRepository<SituationAcademique, Long> {

  Optional<SituationAcademique> findByDeliberationIdAndInscriptionAnnuelleIdAndEnVigueurTrue(
      Long deliberationId, Long inscriptionAnnuelleId);

  List<SituationAcademique> findByDeliberationIdAndEnVigueurTrueAndInscriptionAnnuelleIdIn(
      Long deliberationId, Collection<Long> inscriptionAnnuelleIds);

  List<SituationAcademique> findByDeliberationIdAndEnVigueurTrueOrderByIdAsc(
      Long deliberationId);

  @Query("select p.situation from PropositionDecision p where p.id = :propositionId")
  Optional<SituationAcademique> deLaProposition(@Param("propositionId") Long propositionId);

  @Query("select r.resultatUE.situation from ResultatEC r where r.id = :resultatEcId")
  Optional<SituationAcademique> duResultatEC(@Param("resultatEcId") Long resultatEcId);

  List<SituationAcademique>
      findByDeliberationIdAndInscriptionAnnuelleIdOrderByNumeroVersionAsc(Long deliberationId,
          Long inscriptionAnnuelleId);
}
