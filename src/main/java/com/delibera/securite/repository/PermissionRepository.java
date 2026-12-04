package com.delibera.securite.repository;

import com.delibera.securite.domaine.Permission;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Les 18 permissions, en lecture seule (créées par la migration V5). */
public interface PermissionRepository extends Repository<Permission, Long> {

  List<Permission> findAllByOrderByModuleAscCodeAsc();

  Optional<Permission> findByCode(String code);

  List<Permission> findByCodeIn(List<String> codes);
}
