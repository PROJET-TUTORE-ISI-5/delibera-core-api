package com.delibera.ecole.service;

import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link EcoleService}. */
@Service
@Transactional(readOnly = true)
class EcoleServiceImpl implements EcoleService {

  private final EcoleRepository ecoles;

  EcoleServiceImpl(EcoleRepository ecoles) {
    this.ecoles = ecoles;
  }

  @Override
  public boolean estActive(Long ecoleId) {
    if (ecoleId == null) {
      return false;
    }
    return ecoles.findById(ecoleId).map(Ecole::estActive).orElse(false);
  }

  @Override
  public boolean exigeDoubleAuthentification(Long ecoleId) {
    if (ecoleId == null) {
      throw new RessourceIntrouvableException("École", null);
    }
    return ecoles.findById(ecoleId)
        .map(Ecole::isDoubleAuthentification)
        .orElseThrow(() -> new RessourceIntrouvableException("École", ecoleId));
  }
}
