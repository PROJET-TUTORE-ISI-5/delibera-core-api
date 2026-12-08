package com.delibera.referentiel.service;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.repository.CycleRepository;
import com.delibera.referentiel.repository.NiveauRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link NiveauService}. */
@Service
@Transactional(readOnly = true)
class NiveauServiceImpl implements NiveauService {

  static final String CODE_NIVEAU_DEJA_UTILISE = "CODE_NIVEAU_DEJA_UTILISE";
  static final String NIVEAU_DEJA_PRECEDE = "NIVEAU_DEJA_PRECEDE";

  private final NiveauRepository niveaux;
  private final CycleRepository cycles;
  private final JournalReferentiel journal;

  NiveauServiceImpl(NiveauRepository niveaux, CycleRepository cycles,
      JournalReferentiel journal) {
    this.niveaux = niveaux;
    this.cycles = cycles;
    this.journal = journal;
  }

  @Override
  public Page<Niveau> lister(Long cycleId, Pageable page) {
    return cycleId == null ? niveaux.findAll(page) : niveaux.findByCycleId(cycleId, page);
  }

  @Override
  public Niveau lire(Long niveauId) {
    return niveaux.findById(niveauId)
        .orElseThrow(() -> new RessourceIntrouvableException("Niveau", niveauId));
  }

  @Override
  @Transactional
  public Niveau creer(DonneesNiveau donnees) {
    if (niveaux.existsByCode(donnees.code())) {
      throw codeDejaUtilise(donnees.code());
    }
    Niveau niveau = new Niveau(donnees.code(), donnees.numero(), donnees.libelle(),
        donnees.diplomant(), cycle(donnees.cycleId()));
    niveau.definirNiveauSuivant(niveauSuivant(null, donnees.niveauSuivantId()));
    Niveau enregistre = niveaux.save(niveau);
    journal.ecrire("NIVEAU", JournalReferentiel.CREATION, "Niveau", enregistre.getId(), null,
        etat(enregistre));
    return enregistre;
  }

  @Override
  @Transactional
  public Niveau modifier(Long niveauId, DonneesNiveau donnees) {
    Niveau niveau = lire(niveauId);
    if (niveaux.existsByCodeAndIdNot(donnees.code(), niveauId)) {
      throw codeDejaUtilise(donnees.code());
    }
    Map<String, Object> avant = etat(niveau);
    niveau.modifier(donnees.code(), donnees.numero(), donnees.libelle(), donnees.diplomant(),
        cycle(donnees.cycleId()));
    niveau.definirNiveauSuivant(niveauSuivant(niveauId, donnees.niveauSuivantId()));
    Map<String, Object> apres = etat(niveau);
    if (!apres.equals(avant)) {
      journal.ecrire("NIVEAU", JournalReferentiel.MODIFICATION, "Niveau", niveauId, avant, apres);
    }
    return niveau;
  }

  private static Map<String, Object> etat(Niveau n) {
    Map<String, Object> etat = new LinkedHashMap<>();
    etat.put("code", n.getCode());
    etat.put("numero", n.getNumero());
    etat.put("libelle", n.getLibelle());
    etat.put("diplomant", n.isDiplomant());
    etat.put("cycle", n.getCycle().getCode());
    etat.put("niveauSuivant", n.getNiveauSuivant() == null ? null
        : n.getNiveauSuivant().getCode());
    return etat;
  }

  private Cycle cycle(Long cycleId) {
    return cycles.findById(cycleId)
        .orElseThrow(() -> new RessourceIntrouvableException("Cycle", cycleId));
  }

  /**
   * Niveau suivant demandé, s'il existe dans l'école et n'est pas déjà le suivant d'un autre
   * niveau (relation « précéder » 0..1 / 0..1).
   */
  private Niveau niveauSuivant(Long niveauId, Long niveauSuivantId) {
    if (niveauSuivantId == null) {
      return null;
    }
    Niveau suivant = niveaux.findById(niveauSuivantId)
        .orElseThrow(() -> new RessourceIntrouvableException("Niveau", niveauSuivantId));
    niveaux.findByNiveauSuivantId(niveauSuivantId)
        .filter(precedent -> !Objects.equals(precedent.getId(), niveauId))
        .ifPresent(precedent -> {
          throw new ConflitException(NIVEAU_DEJA_PRECEDE, "Le niveau " + suivant.getCode()
              + " est déjà le niveau suivant de " + precedent.getCode() + ".");
        });
    return suivant;
  }

  private static ConflitException codeDejaUtilise(String code) {
    return new ConflitException(CODE_NIVEAU_DEJA_UTILISE,
        "Le code de niveau " + code + " est déjà utilisé dans l'école.");
  }
}
