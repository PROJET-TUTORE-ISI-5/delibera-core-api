package com.delibera.portail.service;

import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.portail.domaine.CompteEtudiant;
import com.delibera.portail.repository.CompteEtudiantRepository;
import com.delibera.securite.service.SessionsEtudiants;
import jakarta.persistence.EntityManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EspaceEtudiantServiceImpl implements EspaceEtudiantService {

  private final CompteEtudiantRepository comptes;
  private final EcoleService ecoles;
  private final EntityManager em;

  public EspaceEtudiantServiceImpl(CompteEtudiantRepository comptes, EcoleService ecoles,
      EntityManager em) {
    this.comptes = comptes;
    this.ecoles = ecoles;
    this.em = em;
  }

  @Override
  public Moi moi() {
    Etudiant e = etudiantConnecte();
    Long ecoleId = ContexteEcole.ecoleCourante().orElseThrow();
    InfosEcole ecole = ecoles.infos(ecoleId)
        .orElseThrow(() -> new RessourceIntrouvableException("École", ecoleId));
    return new Moi(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(),
        new Moi.Ecole(ecole.nom(), ecole.sigle(), ecoles.code(ecoleId).orElse(null)));
  }

  /** Étudiant du jeton : sujet {@code etudiant:<compte>}, vérifié par le filtre de M1. */
  Etudiant etudiantConnecte() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    long compteId = Long.parseLong(auth.getName().substring(
        SessionsEtudiants.PREFIXE_SUJET.length()));
    CompteEtudiant compte = comptes.findById(compteId)
        .orElseThrow(() -> new RessourceIntrouvableException("Compte étudiant", compteId));
    return em.find(Etudiant.class, compte.getEtudiantId());
  }
}
