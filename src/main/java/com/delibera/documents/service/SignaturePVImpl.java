package com.delibera.documents.service;

import com.delibera.deliberation.service.DonneesPV;
import com.delibera.deliberation.service.SignaturePV;
import com.delibera.documents.domaine.ProcesVerbal;
import com.delibera.documents.repository.ProcesVerbalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link SignaturePV} : la règle de {@code signerPV}, relue à la publication. */
@Service
@Transactional(readOnly = true)
class SignaturePVImpl implements SignaturePV {

  private final ProcesVerbalRepository pvs;

  SignaturePVImpl(ProcesVerbalRepository pvs) {
    this.pvs = pvs;
  }

  @Override
  public boolean signeAJour(Long deliberationId, DonneesPV donnees) {
    return pvs.findFirstByDeliberationIdOrderByVersionDesc(deliberationId)
        .filter(ProcesVerbal::estSigne)
        .map(pv -> pv.getEmpreinteContenu().equals(Empreintes.contenu(donnees)))
        .orElse(false);
  }
}
