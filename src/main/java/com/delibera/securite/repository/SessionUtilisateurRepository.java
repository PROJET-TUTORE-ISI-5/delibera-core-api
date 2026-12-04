package com.delibera.securite.repository;

import com.delibera.securite.domaine.SessionUtilisateur;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Sessions ouvertes, retrouvées par l'empreinte de leur jeton de renouvellement. */
public interface SessionUtilisateurRepository extends JpaRepository<SessionUtilisateur, Long> {

  Optional<SessionUtilisateur> findByEmpreinteJetonRenouvellement(String empreinte);

  /** Session dont le jeton présenté est le précédent : renouvellement concurrent ou réemploi. */
  Optional<SessionUtilisateur> findByEmpreinteJetonPrecedent(String empreinte);

  /** Sessions non révoquées d'un compte, pour « Mon compte » et la révocation. */
  List<SessionUtilisateur> findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(
      Long utilisateurId);
}
