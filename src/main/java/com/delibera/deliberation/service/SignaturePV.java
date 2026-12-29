package com.delibera.deliberation.service;

/**
 * État de signature du PV d'une délibération, fourni par M8 (décision 0046). Port de M7 : M8
 * dépend déjà de M7, l'inverse créerait un cycle.
 */
public interface SignaturePV {

  /**
   * La dernière version du PV est signée et décrit ces résultats (même empreinte de contenu) :
   * un PV signé avant la clôture ou avant une réouverture ne compte pas.
   */
  boolean signeAJour(Long deliberationId, DonneesPV donnees);
}
