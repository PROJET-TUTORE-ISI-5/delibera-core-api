package com.delibera.securite.repository;

import com.delibera.securite.domaine.Utilisateur;
import java.time.LocalDateTime;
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

  /**
   * Comptes d'une école dans un état donné (décision 0036), dont le nom, le prénom ou l'e-mail
   * contient le motif. L'état se déduit comme {@code StatutCompte} : désactivé, puis en attente
   * d'activation (sans mot de passe), puis verrouillé jusqu'à une date future, sinon actif.
   *
   * @param motif en minuscules, entouré de {@code %} ({@code %} seul : tous les comptes)
   * @param statut nom d'une valeur de {@code StatutCompte}
   */
  @Query("""
      select u from Utilisateur u
      where u.ecoleId = :ecoleId
        and (lower(u.nom) like :motif or lower(u.prenom) like :motif or u.email like :motif)
        and (
          (:statut = 'DESACTIVE' and u.actif = false)
          or (:statut = 'EN_ATTENTE_ACTIVATION' and u.actif = true
              and u.motDePasseHache is null)
          or (:statut = 'VERROUILLE' and u.actif = true and u.motDePasseHache is not null
              and u.verrouilleJusqua is not null and u.verrouilleJusqua > :maintenant)
          or (:statut = 'ACTIF' and u.actif = true and u.motDePasseHache is not null
              and (u.verrouilleJusqua is null or u.verrouilleJusqua <= :maintenant)))
      """)
  Page<Utilisateur> filtrer(Long ecoleId, String motif, String statut, LocalDateTime maintenant,
      Pageable page);

  /** Premier compte créé dans l'école : son administrateur initial (CU15). */
  Optional<Utilisateur> findFirstByEcoleIdOrderByIdAsc(Long ecoleId);

  /**
   * Comptes de chaque école par état (CU15) : {@code [ecoleId, actif, activé, nombre]}. Des
   * nombres seulement, pour la console de la plateforme (BNF13).
   */
  @Query("""
      select u.ecoleId, u.actif, case when u.motDePasseHache is null then false else true end,
        count(u)
      from Utilisateur u
      where u.ecoleId is not null
      group by u.ecoleId, u.actif, case when u.motDePasseHache is null then false else true end
      """)
  List<Object[]> compterParEcole();

  /** Administrateurs de la plateforme : comptes sans école qui portent le rôle prédéfini. */
  @Query("""
      select distinct u from Utilisateur u join u.affectations a
      where u.ecoleId is null and a.role.ecoleId is null and a.role.code = 'ADMIN_PLATEFORME'
      """)
  List<Utilisateur> administrateursPlateforme();
}
