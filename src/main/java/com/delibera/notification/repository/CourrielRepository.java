package com.delibera.notification.repository;

import com.delibera.notification.domaine.Courriel;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** File d'envoi des courriels. Réservé au module M10. */
public interface CourrielRepository extends JpaRepository<Courriel, Long> {

  /**
   * Réserve, pour la transaction en cours, les courriels en attente dont la tentative est due.
   * {@code SKIP LOCKED} : deux instances de l'API ne prennent jamais le même courriel.
   */
  @Query(value = """
      select * from courriel
      where statut = 'EN_ATTENTE' and prochaine_tentative <= :maintenant
      order by prochaine_tentative
      limit :taille
      for update skip locked
      """, nativeQuery = true)
  List<Courriel> reserverAEnvoyer(@Param("maintenant") LocalDateTime maintenant,
      @Param("taille") int taille);
}
