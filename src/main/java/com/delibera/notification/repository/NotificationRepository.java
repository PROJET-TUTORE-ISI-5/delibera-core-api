package com.delibera.notification.repository;

import com.delibera.notification.domaine.Notification;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Notifications de la cloche ; le filtre d'école s'applique aux lectures. */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

  /** Notifications d'un compte, les plus récentes d'abord. */
  Page<Notification> findByDestinataireIdOrderByCreeLeDescIdDesc(Long destinataireId,
      Pageable page);

  /** Nombre de notifications non lues d'un compte. */
  long countByDestinataireIdAndLueLeIsNull(Long destinataireId);

  /** Notification d'un compte, absente si elle appartient à un autre. */
  Optional<Notification> findByIdAndDestinataireId(Long id, Long destinataireId);

  /** Marque comme lues toutes les notifications non lues d'un compte, dans son école. */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("update Notification n set n.lueLe = :date, n.verrou = n.verrou + 1 "
      + "where n.destinataireId = :destinataireId and n.lueLe is null "
      + "and n.ecoleId = :ecoleId")
  int marquerToutesLues(@Param("destinataireId") Long destinataireId,
      @Param("ecoleId") Long ecoleId, @Param("date") LocalDateTime date);

  /** Supprime les notifications créées avant la limite, toutes écoles confondues. */
  @Modifying
  @Query("delete from Notification n where n.creeLe < :limite")
  int supprimerAvant(@Param("limite") LocalDateTime limite);
}
