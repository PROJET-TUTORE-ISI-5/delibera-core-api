package com.delibera.deliberation.repository;

import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.StatutDeliberation;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Délibérations (M7). */
public interface DeliberationRepository extends JpaRepository<Deliberation, Long> {

  boolean existsByAnneeIdAndNiveauId(Long anneeId, Long niveauId);

  @EntityGraph(attributePaths = {"annee", "niveau", "niveau.cycle", "parametres", "regles"})
  @Query("select d from Deliberation d where d.id = :id")
  Optional<Deliberation> trouver(@Param("id") Long id);

  /** Délibérations clôturées des années qui commencent avant cette date (dettes antérieures). */
  @EntityGraph(attributePaths = {"annee"})
  @Query("""
      select d from Deliberation d
      where d.statut = com.delibera.deliberation.domaine.StatutDeliberation.CLOTUREE
        and d.annee.dateDebut < :debut""")
  List<Deliberation> clotureesAvant(@Param("debut") LocalDate debut);

  /** Filtres facultatifs ; année la plus récente d'abord, puis ordre des niveaux. */
  @EntityGraph(attributePaths = {"annee", "niveau", "niveau.cycle", "parametres"})
  @Query("""
      select d from Deliberation d
      where (:anneeId is null or d.annee.id = :anneeId)
        and (:niveauId is null or d.niveau.id = :niveauId)
        and (:statut is null or d.statut = :statut)
      order by d.annee.dateDebut desc, d.niveau.numero asc""")
  List<Deliberation> filtrer(@Param("anneeId") Long anneeId, @Param("niveauId") Long niveauId,
      @Param("statut") StatutDeliberation statut);

  /**
   * {@code [ecoleId, statut, nombre]} pour toutes les écoles (console de la plateforme, CU15).
   * Requête native : la plateforme n'a pas d'école et le filtre d'isolation ne lui montrerait
   * rien ; seuls des nombres sortent (BNF13).
   */
  @Query(value = """
      select ecole_id, statut, count(*) from deliberation group by ecole_id, statut
      """, nativeQuery = true)
  List<Object[]> compterParEcoleEtStatut();
}
