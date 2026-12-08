package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.MaquetteUE;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Maquettes de l'école courante (filtre d'isolation). Les enseignements et leurs types
 * d'évaluation sont chargés à la demande, dans la transaction du service. Réservé au module M3.
 */
public interface MaquetteUERepository extends JpaRepository<MaquetteUE, Long> {

  @EntityGraph(attributePaths = {"ue", "niveau", "semestre", "semestre.anneeAcademique"})
  @Query("select m from MaquetteUE m where (:anneeId is null "
      + "or m.semestre.anneeAcademique.id = :anneeId) "
      + "and (:niveauId is null or m.niveau.id = :niveauId) "
      + "order by m.semestre.rang, m.ue.codeUE")
  List<MaquetteUE> rechercher(Long anneeId, Long niveauId);

  boolean existsByUeIdAndNiveauIdAndSemestreId(Long ueId, Long niveauId, Long semestreId);

  boolean existsByUeIdAndNiveauIdAndSemestreIdAndIdNot(Long ueId, Long niveauId,
      Long semestreId, Long id);

  /** Une maquette s'adresse à la filière pour l'un de ces niveaux. */
  @Query("select count(m) > 0 from MaquetteUE m join m.filieres f where f.id = :filiereId "
      + "and m.niveau.id in :niveauIds")
  boolean existsPourFiliereEtNiveaux(Long filiereId, Collection<Long> niveauIds);
}
