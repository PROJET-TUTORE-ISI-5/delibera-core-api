package com.delibera.securite.service;

import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.UtilisateurRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link AnnuaireUtilisateurs}. */
@Service
@Transactional(readOnly = true)
class AnnuaireUtilisateursImpl implements AnnuaireUtilisateurs {

  private final UtilisateurRepository utilisateurs;

  AnnuaireUtilisateursImpl(UtilisateurRepository utilisateurs) {
    this.utilisateurs = utilisateurs;
  }

  @Override
  public Map<Long, String> nomsComplets(Collection<Long> utilisateurIds) {
    Map<Long, String> noms = new HashMap<>();
    if (utilisateurIds.isEmpty()) {
      return noms;
    }
    for (Utilisateur utilisateur : utilisateurs.findAllById(
        utilisateurIds.stream().filter(Objects::nonNull).distinct().toList())) {
      noms.put(utilisateur.getId(), utilisateur.getPrenom() + " " + utilisateur.getNom());
    }
    return noms;
  }
}
