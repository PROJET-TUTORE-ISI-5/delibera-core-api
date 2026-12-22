package com.delibera.securite.service;

import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.securite.config.SecuriteProprietes;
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

  ComptesJuryImpl(UtilisateurRepository utilisateurs, SecuriteProprietes proprietes) {
    this.utilisateurs = utilisateurs;
    this.proprietes = proprietes;
  }

  @Override
  public Map<Long, CompteJury> comptes(Collection<Long> utilisateurIds) {
    Long ecole = ContexteEcole.ecoleCourante().orElse(ContexteEcole.AUCUNE_ECOLE);
    return utilisateurs.findAllById(utilisateurIds).stream()
        .filter(u -> ecole.equals(u.getEcoleId()))
        .map(ComptesJuryImpl::vers)
        .collect(Collectors.toMap(CompteJury::id, Function.identity()));
  }

  @Override
  public List<CompteJury> actifs() {
    return ContexteEcole.ecoleCourante()
        .filter(e -> e != ContexteEcole.AUCUNE_ECOLE)
        .map(e -> utilisateurs.findByEcoleIdOrderByNomAscPrenomAsc(e).stream()
            .filter(Utilisateur::isActif)
            .map(ComptesJuryImpl::vers)
            .toList())
        .orElse(List.of());
  }

  @Override
  public String lienClient(String chemin) {
    return LiensClient.vers(proprietes, chemin);
  }

  private static CompteJury vers(Utilisateur u) {
    return new CompteJury(u.getId(), u.getPrenom(), u.getNom(), u.getEmail(), u.isActif());
  }
}
