package com.delibera.securite.repository;

import com.delibera.securite.domaine.SessionUtilisateur;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Sessions ouvertes, retrouvées par l'empreinte de leur jeton de renouvellement. */
public interface SessionUtilisateurRepository extends JpaRepository<SessionUtilisateur, Long> {

  Optional<SessionUtilisateur> findByEmpreinteJetonRenouvellement(String empreinte);

  /** Session dont le jeton présenté est le précédent : renouvellement concurrent ou réemploi. */
  Optional<SessionUtilisateur> findByEmpreinteJetonPrecedent(String empreinte);

  /** Sessions non révoquées d'un compte, pour « Mon compte » et la révocation. */
  List<SessionUtilisateur> findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(
      Long utilisateurId);

  /**
   * Note l'activité d'une session sans passer par son verrou optimiste : des requêtes simultanées
   * de la même session ne doivent pas se gêner.
   */
  @Modifying
  @Query("""
      update SessionUtilisateur s set s.derniereActivite = :maintenant
      where s.id = :id and s.derniereActivite < :maintenant
      """)
  int enregistrerActivite(Long id, LocalDateTime maintenant);

  /** Sessions non révoquées des comptes d'une école (suspension, CU15). */
  @Query("""
      select s from SessionUtilisateur s
      where s.revoquee = false and s.utilisateur.ecoleId = :ecoleId
      """)
  List<SessionUtilisateur> nonRevoqueesDeLEcole(Long ecoleId);
}
