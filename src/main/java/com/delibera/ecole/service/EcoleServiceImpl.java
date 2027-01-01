package com.delibera.ecole.service;

import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link EcoleService}. */
@Service
@Transactional(readOnly = true)
class EcoleServiceImpl implements EcoleService {

  private final EcoleRepository ecoles;
  private final LogosEcole logos;

  EcoleServiceImpl(EcoleRepository ecoles, LogosEcole logos) {
    this.ecoles = ecoles;
    this.logos = logos;
  }

  @Override
  public Optional<Logo> logo(Long ecoleId) {
    return logos.lire(ecoleId);
  }

  @Override
  public Optional<byte[]> logoPng(Long ecoleId, int largeurMax, int hauteurMax) {
    return logos.lire(ecoleId).map(l -> ControleLogo.enPng(l, largeurMax, hauteurMax));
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

  @Override
  public Optional<VitrineEcole> vitrine(String code) {
    return ecoleVisible(code).map(e -> new VitrineEcole(e.getCode(), e.getNom(), e.getSigle(),
        logos.existe(e.getId())));
  }

  @Override
  public Optional<Logo> logoVitrine(String code) {
    return ecoleVisible(code).flatMap(e -> logos.lire(e.getId()));
  }

  /** École active portant ce code ; une école suspendue n'a pas de vitrine. */
  private Optional<Ecole> ecoleVisible(String code) {
    if (code == null || code.isBlank()) {
      return Optional.empty();
    }
    return ecoles.findByCodeIgnoreCase(code.strip()).filter(Ecole::estActive);
  }

  @Override
  public Optional<Long> idParCode(String code) {
    if (code == null || code.isBlank()) {
      return Optional.empty();
    }
    return ecoles.findByCodeIgnoreCase(code.strip()).map(Ecole::getId);
  }

  @Override
  public Optional<String> code(Long ecoleId) {
    return ecoleId == null ? Optional.empty() : ecoles.findById(ecoleId).map(Ecole::getCode);
  }

  @Override
  public Optional<InfosEcole> infos(Long ecoleId) {
    if (ecoleId == null) {
      return Optional.empty();
    }
    return ecoles.findById(ecoleId).map(ecole -> new InfosEcole(ecole.getId(), ecole.getNom(),
        ecole.getSigle(), ecole.getFuseauHoraire(), ecole.estActive(),
        ecole.isDoubleAuthentification()));
  }
}
