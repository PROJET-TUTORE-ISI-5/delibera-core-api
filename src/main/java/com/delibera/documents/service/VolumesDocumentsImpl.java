package com.delibera.documents.service;

import com.delibera.documents.repository.ProcesVerbalRepository;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link VolumesDocuments} : une requête groupée, aucune entité chargée. */
@Service
@Transactional(readOnly = true)
class VolumesDocumentsImpl implements VolumesDocuments {

  private final ProcesVerbalRepository procesVerbaux;

  VolumesDocumentsImpl(ProcesVerbalRepository procesVerbaux) {
    this.procesVerbaux = procesVerbaux;
  }

  @Override
  public Map<Long, Long> octetsParEcole() {
    Map<Long, Long> resultat = new HashMap<>();
    for (Object[] ligne : procesVerbaux.octetsParEcole()) {
      resultat.put(((Number) ligne[0]).longValue(), ((Number) ligne[1]).longValue());
    }
    return resultat;
  }
}
