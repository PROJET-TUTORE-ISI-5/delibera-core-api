package com.delibera.calcul.service;

import com.delibera.calcul.domaine.Dette;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.repository.DetteRepository;
import com.delibera.calcul.repository.SituationAcademiqueRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link SituationService}. */
@Service
@Transactional(readOnly = true)
class SituationServiceImpl implements SituationService {

  private final SituationAcademiqueRepository situations;
  private final DetteRepository dettes;
  private final Clock horloge;

  @Autowired
  SituationServiceImpl(SituationAcademiqueRepository situations, DetteRepository dettes) {
    this(situations, dettes, Clock.systemUTC());
  }

  SituationServiceImpl(SituationAcademiqueRepository situations, DetteRepository dettes,
      Clock horloge) {
    this.situations = situations;
    this.dettes = dettes;
    this.horloge = horloge;
  }

  @Override
  @Transactional
  public SituationAcademique enregistrer(Long deliberationId, SituationAcademique situation,
      PropositionDecision proposition) {
    return enregistrerTout(deliberationId,
        List.of(new SituationCalculee(situation, proposition))).getFirst();
  }

  @Override
  @Transactional
  public List<SituationAcademique> enregistrerTout(Long deliberationId,
      List<SituationCalculee> lot) {
    Set<Long> inscriptions = new HashSet<>();
    for (SituationCalculee c : lot) {
      if (!inscriptions.add(c.situation().getInscriptionAnnuelle().getId())) {
        throw new IllegalArgumentException(
            "Deux situations du lot portent sur la même inscription annuelle.");
      }
    }
    // Une seule lecture pour tout le lot (évite un vidage du contexte par étudiant)
    Map<Long, SituationAcademique> precedentes = new HashMap<>();
    situations.findByDeliberationIdAndEnVigueurTrueAndInscriptionAnnuelleIdIn(deliberationId,
        inscriptions).forEach(s -> precedentes.put(s.getInscriptionAnnuelle().getId(), s));
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    for (SituationCalculee c : lot) {
      c.situation().enregistrer(deliberationId,
          precedentes.get(c.situation().getInscriptionAnnuelle().getId()), c.proposition(),
          maintenant);
    }
    // Les précédentes quittent la vigueur avant l'insertion (index unique partiel)
    if (!precedentes.isEmpty()) {
      situations.flush();
    }
    List<SituationAcademique> enregistrees = new ArrayList<>();
    lot.forEach(c -> enregistrees.add(situations.save(c.situation())));
    return enregistrees;
  }

  @Override
  public Optional<SituationAcademique> enVigueur(Long deliberationId,
      Long inscriptionAnnuelleId) {
    return situations.findByDeliberationIdAndInscriptionAnnuelleIdAndEnVigueurTrue(
        deliberationId, inscriptionAnnuelleId);
  }

  @Override
  public List<SituationAcademique> enVigueur(Long deliberationId) {
    return situations.findByDeliberationIdAndEnVigueurTrueOrderByIdAsc(deliberationId);
  }

  @Override
  public List<SituationAcademique> versions(Long deliberationId, Long inscriptionAnnuelleId) {
    return situations.findByDeliberationIdAndInscriptionAnnuelleIdOrderByNumeroVersionAsc(
        deliberationId, inscriptionAnnuelleId);
  }

  @Override
  public Optional<SituationAcademique> parId(Long situationId) {
    return situations.findById(situationId);
  }

  @Override
  public Optional<SituationAcademique> deLaProposition(Long propositionId) {
    return situations.deLaProposition(propositionId);
  }

  @Override
  public Optional<SituationAcademique> duResultatEC(Long resultatEcId) {
    return situations.duResultatEC(resultatEcId);
  }

  @Override
  public List<Dette> dettesEnVigueur(Collection<Long> deliberationIds,
      Collection<Long> etudiantIds) {
    if (deliberationIds.isEmpty() || etudiantIds.isEmpty()) {
      return List.of();
    }
    return dettes.enVigueur(deliberationIds, etudiantIds);
  }

  @Override
  public Map<Long, Set<Long>> deliberationsDesEtudiants(Collection<Long> deliberationIds,
      Collection<Long> etudiantIds) {
    Map<Long, Set<Long>> parEtudiant = new HashMap<>();
    if (deliberationIds.isEmpty() || etudiantIds.isEmpty()) {
      return parEtudiant;
    }
    for (Object[] ligne : situations.deliberationsDesEtudiants(deliberationIds, etudiantIds)) {
      parEtudiant.computeIfAbsent((Long) ligne[0], e -> new HashSet<>()).add((Long) ligne[1]);
    }
    return parEtudiant;
  }

  @Override
  public Map<Long, Map<Long, Long>> situationsDesEtudiants(Collection<Long> deliberationIds,
      Collection<Long> etudiantIds) {
    Map<Long, Map<Long, Long>> parEtudiant = new HashMap<>();
    if (deliberationIds.isEmpty() || etudiantIds.isEmpty()) {
      return parEtudiant;
    }
    for (Object[] ligne : situations.situationsDesEtudiants(deliberationIds, etudiantIds)) {
      parEtudiant.computeIfAbsent((Long) ligne[0], e -> new HashMap<>())
          .put((Long) ligne[1], (Long) ligne[2]);
    }
    return parEtudiant;
  }
}
