package com.delibera.notification.repository;

import com.delibera.notification.domaine.Notification;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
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

  /**
   * Notifications à pousser (décision 0051), réservées pour ce passage de la tâche ; requête
   * native, donc hors du filtre d'école : la tâche sert toutes les écoles.
   */
  @Query(value = """
      select id, destinataire_id as destinataireId, type, titre, message,
             deliberation_id as deliberationId
      from notification
      where push_traite_le is null
      order by cree_le
      limit :taille
      for update skip locked
      """, nativeQuery = true)
  List<APousser> reserverAPousser(@Param("taille") int taille);

  /** Marque ces notifications comme poussées. */
  @Modifying
  @Query(value = "update notification set push_traite_le = :date where id in (:ids)",
      nativeQuery = true)
  int marquerPoussees(@Param("ids") Collection<Long> ids, @Param("date") LocalDateTime date);

  /** Notification à pousser : ce que le message push en reprend. */
  interface APousser {
    Long getId();

    Long getDestinataireId();

    String getType();

    String getTitre();

    String getMessage();

    Long getDeliberationId();
  }
}
