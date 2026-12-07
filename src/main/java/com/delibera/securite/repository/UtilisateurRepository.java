package com.delibera.securite.repository;

import com.delibera.securite.domaine.Utilisateur;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Comptes. La table n'a pas de filtre d'isolation : chaque requête d'un écran d'école filtre
 * {@code ecoleId} explicitement.
 */
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

  /** Recherche par e-mail, sur toute la plateforme ; l'adresse doit être déjà normalisée. */
  Optional<Utilisateur> findByEmail(String email);

  boolean existsByEmail(String email);

  /** Compte d'une école donnée ; vide s'il appartient à une autre école. */
  Optional<Utilisateur> findByIdAndEcoleId(Long id, Long ecoleId);

  List<Utilisateur> findByEcoleIdOrderByNomAscPrenomAsc(Long ecoleId);

  /** Comptes d'une école, page par page (CU12). */
  Page<Utilisateur> findByEcoleId(Long ecoleId, Pageable page);

  /**
   * Comptes d'une école dont le nom, le prénom ou l'e-mail contient le motif.
   *
   * @param motif en minuscules, entouré de {@code %}
   */
  @Query("""
      select u from Utilisateur u
      where u.ecoleId = :ecoleId
        and (lower(u.nom) like :motif or lower(u.prenom) like :motif or u.email like :motif)
      """)
  Page<Utilisateur> rechercher(Long ecoleId, String motif, Pageable page);

  /** Administrateurs de la plateforme : comptes sans école qui portent le rôle prédéfini. */
  @Query("""
      select distinct u from Utilisateur u join u.affectations a
      where u.ecoleId is null and a.role.ecoleId is null and a.role.code = 'ADMIN_PLATEFORME'
      """)
  List<Utilisateur> administrateursPlateforme();
}
