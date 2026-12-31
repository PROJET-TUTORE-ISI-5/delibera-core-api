package com.delibera.documents.service;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Documents vus de la console de la plateforme (CU15) : un volume par école, jamais de contenu
 * (BNF13). Appelée par M2 seulement ; aucune route ne l'expose.
 */
public interface VolumesDocuments {

  /**
   * Octets stockés par école : les PV, seuls documents conservés (décision 0025). Listes, relevés
   * et statistiques sont produits à la demande et ne comptent pas. Une école sans PV est absente.
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Map<Long, Long> octetsParEcole();
}
