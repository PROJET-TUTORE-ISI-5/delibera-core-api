package com.delibera.notification.repository;

import com.delibera.notification.domaine.AppareilPush;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Appareils inscrits aux notifications push (décision 0051). */
public interface AppareilPushRepository extends JpaRepository<AppareilPush, Long> {

  Optional<AppareilPush> findByJeton(String jeton);

  /** Appareils de ces comptes, pour un passage de la tâche d'envoi. */
  List<AppareilPush> findByUtilisateurIdIn(Collection<Long> utilisateurIds);

  /** Retire un appareil de ce compte ; sans effet s'il appartient à un autre. */
  @Modifying
  @Query("delete from AppareilPush a where a.jeton = :jeton and a.utilisateurId = :utilisateurId")
  int retirer(@Param("jeton") String jeton, @Param("utilisateurId") Long utilisateurId);

  /** Retire les jetons refusés par le service push (appareil désinscrit, application ôtée). */
  @Modifying
  @Query("delete from AppareilPush a where a.jeton in :jetons")
  int retirerJetons(@Param("jetons") Collection<String> jetons);
}
