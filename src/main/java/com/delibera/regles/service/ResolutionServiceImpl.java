package com.delibera.regles.service;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.StatutVersion;
import com.delibera.regles.repository.ParametreDeliberationRepository;
import com.delibera.regles.repository.ReglePassageRepository;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ResolutionService} (algorithme A2). */
@Service
@Transactional(readOnly = true)
class ResolutionServiceImpl implements ResolutionService {

  private final ParametreDeliberationRepository jeux;
  private final ReglePassageRepository regles;
  private final ReferentielService referentiel;

  ResolutionServiceImpl(ParametreDeliberationRepository jeux, ReglePassageRepository regles,
      ReferentielService referentiel) {
    this.jeux = jeux;
    this.regles = regles;
    this.referentiel = referentiel;
  }

  @Override
  public ParametreDeliberation parametresApplicables(Long anneeId, Long niveauId) {
    Niveau niveau = referentiel.niveauParId(niveauId);
    return ParametreDeliberation.plusPrecis(
            jeux.findByAnneeIdAndStatut(anneeId, StatutVersion.ACTIVE), niveau)
        .orElseThrow(() -> new RegleMetierException(AUCUN_PARAMETRE_ACTIF,
            "Aucun jeu de paramètres actif ne couvre le niveau " + niveau.getCode()
                + " pour cette année."));
  }

  @Override
  public Optional<ReglePassage> regleApplicable(Long niveauId, Long filiereId,
      Long specialiteId) {
    List<ReglePassage> candidates =
        regles.findByNiveauIdAndStatut(niveauId, StatutVersion.ACTIVE);
    // Deux règles actives n'ont jamais la même portée : une seule candidate à chaque étape.
    return premiere(candidates, r -> specialiteId != null && r.getSpecialite() != null
            && specialiteId.equals(r.getSpecialite().getId()))
        .or(() -> premiere(candidates, r -> r.getSpecialite() == null && filiereId != null
            && r.getFiliere() != null && filiereId.equals(r.getFiliere().getId())))
        .or(() -> premiere(candidates,
            r -> r.getFiliere() == null && r.getSpecialite() == null));
  }

  private static Optional<ReglePassage> premiere(List<ReglePassage> candidates,
      Predicate<ReglePassage> critere) {
    return candidates.stream().filter(Objects::nonNull).filter(critere).findFirst();
  }
}
