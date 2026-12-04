package com.delibera.securite.repository;

import com.delibera.securite.domaine.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Rôles prédéfinis (école nulle) et rôles personnalisés des écoles. */
public interface RoleRepository extends JpaRepository<Role, Long> {

  /** Rôles visibles par une école : les prédéfinis, puis les siens. */
  @Query("""
      select r from Role r
      where r.ecoleId is null or r.ecoleId = :ecoleId
      order by r.predefini desc, r.libelle
      """)
  List<Role> visiblesPar(Long ecoleId);

  /** Rôle visible par une école (prédéfini ou à elle) ; vide sinon. */
  @Query("select r from Role r where r.id = :id and (r.ecoleId is null or r.ecoleId = :ecoleId)")
  Optional<Role> visibleParId(Long id, Long ecoleId);

  Optional<Role> findByCodeAndEcoleIdIsNull(String code);

  boolean existsByCodeAndEcoleId(String code, Long ecoleId);
}
