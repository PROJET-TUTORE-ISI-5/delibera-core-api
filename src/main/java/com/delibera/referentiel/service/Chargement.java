package com.delibera.referentiel.service;

import com.delibera.commun.entite.EntiteBase;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.jpa.repository.JpaRepository;

/** Chargement d'objets du référentiel par identifiants, à travers le filtre d'isolation. */
final class Chargement {

  private Chargement() {}

  /**
   * Objets demandés, dans l'ordre et sans doublon.
   *
   * @throws RessourceIntrouvableException si l'un n'existe pas dans l'école courante
   */
  static <T extends EntiteBase> List<T> tous(JpaRepository<T, Long> depot, Collection<Long> ids,
      String ressource) {
    if (ids == null || ids.isEmpty()) {
      return List.of();
    }
    Set<Long> voulus = new LinkedHashSet<>(ids);
    Map<Long, T> trouves = depot.findAllById(voulus).stream()
        .collect(Collectors.toMap(EntiteBase::getId, Function.identity()));
    return voulus.stream().map(id -> {
      T objet = trouves.get(id);
      if (objet == null) {
        throw new RessourceIntrouvableException(ressource, id);
      }
      return objet;
    }).toList();
  }

  /** @throws RessourceIntrouvableException s'il n'existe pas dans l'école courante */
  static <T> T un(JpaRepository<T, Long> depot, Long id, String ressource) {
    return depot.findById(id).orElseThrow(() -> new RessourceIntrouvableException(ressource, id));
  }
}
