package com.delibera.securite.service;

import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.StatutRattachement;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.UtilisateurRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ComptesJury}. */
@Service
@Transactional(readOnly = true)
class ComptesJuryImpl implements ComptesJury {

  private final UtilisateurRepository utilisateurs;
  private final SecuriteProprietes proprietes;
  private final EcoleService ecoles;

  ComptesJuryImpl(UtilisateurRepository utilisateurs, SecuriteProprietes proprietes,
      EcoleService ecoles) {
    this.utilisateurs = utilisateurs;
    this.proprietes = proprietes;
    this.ecoles = ecoles;
  }

  @Override
  public Map<Long, CompteJury> comptes(Collection<Long> utilisateurIds) {
    Long ecole = ContexteEcole.ecoleCourante().orElse(ContexteEcole.AUCUNE_ECOLE);
    return utilisateurs.findAllById(utilisateurIds).stream()
        .filter(u -> u.rattachement(ecole)
            .filter(r -> r.getStatut() == StatutRattachement.ACTIF).isPresent())
        .map(u -> vers(u, ecole))
        .collect(Collectors.toMap(CompteJury::id, Function.identity()));
  }

  @Override
  public List<CompteJury> actifs() {
    return ContexteEcole.ecoleCourante()
        .filter(e -> e != ContexteEcole.AUCUNE_ECOLE)
        .map(e -> utilisateurs.rattachesParNom(e).stream()
            .filter(u -> u.isActif() && u.peutTravaillerDans(e))
            .map(u -> vers(u, e))
            .toList())
        .orElse(List.of());
  }

  @Override
  public String lienClient(String chemin) {
    // Adresse de l'école courante (décision 0053)
    return LiensClient.versEcole(proprietes, ContexteEcole.ecoleCourante()
        .filter(e -> e != ContexteEcole.AUCUNE_ECOLE).flatMap(ecoles::code), chemin);
  }

  /** Le compte est actif s'il l'est et que son rattachement à l'école l'est (décision 0044). */
  private static CompteJury vers(Utilisateur u, Long ecole) {
    return new CompteJury(u.getId(), u.getPrenom(), u.getNom(), u.getEmail(),
        u.isActif() && u.peutTravaillerDans(ecole));
  }
}
