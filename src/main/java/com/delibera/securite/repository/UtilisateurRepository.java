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
 * explicitement les comptes rattachés à l'école (décision 0044).
 */
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

  /** Recherche par e-mail, sur toute la plateforme ; l'adresse doit être déjà normalisée. */
  Optional<Utilisateur> findByEmail(String email);

  boolean existsByEmail(String email);

  /**
   * Compte rattaché à une école (décision 0044), même sur invitation ; vide sinon.
   */
  @Query("""
      select u from Utilisateur u
      where u.id = :id and exists (select 1 from RattachementEcole r where r.utilisateur = u and r.ecoleId = :ecoleId)
      """)
  Optional<Utilisateur> rattacheParId(Long id, Long ecoleId);

  /** Comptes rattachés à une école, par nom (décision 0044). */
  @Query("""
      select u from Utilisateur u
      where exists (select 1 from RattachementEcole r where r.utilisateur = u and r.ecoleId = :ecoleId)
      order by u.nom, u.prenom
      """)
  List<Utilisateur> rattachesParNom(Long ecoleId);

  /** Comptes rattachés à une école, page par page (CU12, décision 0044). */
  @Query("""
      select u from Utilisateur u
      where exists (select 1 from RattachementEcole r where r.utilisateur = u and r.ecoleId = :ecoleId)
      """)
  Page<Utilisateur> rattaches(Long ecoleId, Pageable page);

  /**
   * Comptes d'une école dont le nom, le prénom ou l'e-mail contient le motif.
   *
   * @param motif en minuscules, entouré de {@code %}
   */
  @Query("""
      select u from Utilisateur u
      where exists (select 1 from RattachementEcole r where r.utilisateur = u and r.ecoleId = :ecoleId)
        and (lower(u.nom) like :motif or lower(u.prenom) like :motif or u.email like :motif)
      """)
  Page<Utilisateur> rechercher(Long ecoleId, String motif, Pageable page);

  /**
   * Comptes rattachés à une école dans un état donné, désactivation dans l'école comprise
   * (décisions 0036 et 0044), dont le nom, le prénom ou l'e-mail
   * contient le motif. L'état se déduit comme {@code StatutCompte} : désactivé, puis en attente
   * d'activation (sans mot de passe), puis verrouillé jusqu'à une date future, sinon actif.
   *
   * @param motif en minuscules, entouré de {@code %} ({@code %} seul : tous les comptes)
   * @param statut nom d'une valeur de {@code StatutCompte}
   */
  @Query("""
      select u from Utilisateur u join RattachementEcole r on r.utilisateur = u
      where r.ecoleId = :ecoleId
        and (lower(u.nom) like :motif or lower(u.prenom) like :motif or u.email like :motif)
        and (
          (:statut = 'INVITATION_ENVOYEE'
              and r.statut = com.delibera.securite.domaine.StatutRattachement.INVITE)
          or (r.statut = com.delibera.securite.domaine.StatutRattachement.ACTIF and (
          (:statut = 'DESACTIVE' and (u.actif = false or r.actif = false))
          or (:statut = 'EN_ATTENTE_ACTIVATION' and u.actif = true and r.actif = true
              and u.motDePasseHache is null)
          or (:statut = 'VERROUILLE' and u.actif = true and r.actif = true
              and u.motDePasseHache is not null
              and u.verrouilleJusqua is not null and u.verrouilleJusqua > :maintenant)
          or (:statut = 'ACTIF' and u.actif = true and r.actif = true
              and u.motDePasseHache is not null
              and (u.verrouilleJusqua is null or u.verrouilleJusqua <= :maintenant)))))
      """)
  Page<Utilisateur> filtrer(Long ecoleId, String motif, String statut, LocalDateTime maintenant,
      Pageable page);

  /**
   * Comptes rattachés à l'école, même sur invitation, qui portent le rôle prédéfini dans cette
   * école à une date quelconque (décision 0045). Le service garde les affectations valables.
   */
  @Query("""
      select distinct u from Utilisateur u join u.affectations a
      where a.ecoleId = :ecoleId and a.role.ecoleId is null and a.role.code = :codeRole
        and exists (select 1 from RattachementEcole r where r.utilisateur = u and r.ecoleId = :ecoleId)
      order by u.id
      """)
  List<Utilisateur> porteursDuRole(Long ecoleId, String codeRole);

  /**
   * Comptes rattachés à chaque école par état (CU15, décision 0044) : {@code [ecoleId, actif, activé, nombre]}. Des
   * nombres seulement, pour la console de la plateforme (BNF13).
   */
  @Query("""
      select r.ecoleId, r.actif, case when u.motDePasseHache is null then false else true end,
        count(u)
      from RattachementEcole r join r.utilisateur u
      where r.statut = com.delibera.securite.domaine.StatutRattachement.ACTIF
      group by r.ecoleId, r.actif, case when u.motDePasseHache is null then false else true end
      """)
  List<Object[]> compterParEcole();

  /** Administrateurs de la plateforme : comptes sans école qui portent le rôle prédéfini. */
  @Query("""
      select distinct u from Utilisateur u join u.affectations a
      where u.ecoleId is null and a.role.ecoleId is null and a.role.code = 'ADMIN_PLATEFORME'
      """)
  List<Utilisateur> administrateursPlateforme();
}
