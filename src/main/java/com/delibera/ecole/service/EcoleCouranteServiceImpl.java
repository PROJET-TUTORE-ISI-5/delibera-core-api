package com.delibera.ecole.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.securite.service.ComptesEcoles;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link EcoleCouranteService}. */
@Service
@Transactional(readOnly = true)
class EcoleCouranteServiceImpl implements EcoleCouranteService {

  private static final String PARAM_GERER = "PARAM_GERER";

  private final EcoleRepository ecoles;
  private final ComptesEcoles comptes;
  private final AuditService audit;
  private final LogosEcole logos;

  EcoleCouranteServiceImpl(EcoleRepository ecoles, ComptesEcoles comptes, AuditService audit,
      LogosEcole logos) {
    this.ecoles = ecoles;
    this.comptes = comptes;
    this.audit = audit;
    this.logos = logos;
  }

  @Override
  @Transactional
  public EcoleCourante changerLogo(byte[] contenu, String nomFichier) {
    Ecole ecole = ecole();
    logos.deposer(ecole, contenu, nomFichier, "logo de l'école");
    return vue(ecole);
  }

  @Override
  @Transactional
  public EcoleCourante retirerLogo() {
    Ecole ecole = ecole();
    logos.retirer(ecole, "logo de l'école");
    return vue(ecole);
  }

  @Override
  public Logo logo() {
    Ecole ecole = ecole();
    return logos.lire(ecole.getId())
        .orElseThrow(() -> new RessourceIntrouvableException("Logo de l'école", ecole.getId()));
  }

  @Override
  public EcoleCourante lire() {
    return vue(ecole());
  }

  @Override
  @Transactional
  public EcoleCourante parametrer(String nom, String sigle, String fuseauHoraire,
      Boolean doubleAuthentification) {
    Ecole ecole = ecole();
    Map<String, Object> avant = etat(ecole);
    ecole.parametrer(nom == null ? ecole.getNom() : nom,
        sigle == null ? ecole.getSigle() : sigle,
        fuseauHoraire == null ? ecole.getFuseauHoraire() : fuseauHoraire,
        doubleAuthentification == null ? ecole.isDoubleAuthentification()
            : doubleAuthentification);
    Map<String, Object> apres = etat(ecole);
    if (!avant.equals(apres)) {
      audit.journaliser("ECOLE_MODIFIEE", "Ecole", ecole.getId(), null,
          ecole.getCode() + " (réglages de l'école)", null, avant, apres);
    }
    return vue(ecole);
  }

  private Ecole ecole() {
    Long ecoleId = ContexteEcole.ecoleCourante().orElseThrow(() ->
        new AccesRefuseException("Réservé aux comptes d'une école."));
    return ecoles.findById(ecoleId)
        .orElseThrow(() -> new RessourceIntrouvableException("École", ecoleId));
  }

  private EcoleCourante vue(Ecole ecole) {
    Long actifs = aLaPermission(PARAM_GERER) ? comptes.nombreComptesActifsEcoleCourante() : null;
    return new EcoleCourante(ecole.getCode(), ecole.getNom(), ecole.getSigle(),
        ecole.getFuseauHoraire(), ecole.isDoubleAuthentification(), logos.existe(ecole.getId()),
        actifs);
  }

  private static boolean aLaPermission(String permission) {
    Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
    return authentification != null && authentification.getAuthorities().stream()
        .anyMatch(a -> permission.equals(a.getAuthority()));
  }

  private static Map<String, Object> etat(Ecole e) {
    Map<String, Object> etat = new LinkedHashMap<>();
    etat.put("nom", e.getNom());
    etat.put("sigle", e.getSigle());
    etat.put("fuseauHoraire", e.getFuseauHoraire());
    etat.put("doubleAuthentification", e.isDoubleAuthentification());
    return etat;
  }
}
