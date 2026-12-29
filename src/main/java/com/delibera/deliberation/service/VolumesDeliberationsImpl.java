package com.delibera.deliberation.service;

import com.delibera.deliberation.repository.DeliberationRepository;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link VolumesDeliberations} : une requête groupée, aucune entité chargée. */
@Service
@Transactional(readOnly = true)
class VolumesDeliberationsImpl implements VolumesDeliberations {

  private final DeliberationRepository deliberations;

  VolumesDeliberationsImpl(DeliberationRepository deliberations) {
    this.deliberations = deliberations;
  }

  @Override
  public Map<Long, Map<String, Long>> parEcoleEtStatut() {
    Map<Long, Map<String, Long>> resultat = new HashMap<>();
    for (Object[] ligne : deliberations.compterParEcoleEtStatut()) {
      resultat.computeIfAbsent(((Number) ligne[0]).longValue(), k -> new LinkedHashMap<>())
          .put((String) ligne[1], ((Number) ligne[2]).longValue());
    }
    return resultat;
  }
}
