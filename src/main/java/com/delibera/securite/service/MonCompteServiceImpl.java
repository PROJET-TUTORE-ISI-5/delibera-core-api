package com.delibera.securite.service;

import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.AffectationRole;
import com.delibera.securite.domaine.Permission;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.UtilisateurRepository;
import com.delibera.securite.service.CompteCourant.Affectation;
import com.delibera.securite.service.CompteCourant.DoubleAuthentification;
import com.delibera.securite.service.CompteCourant.Perimetre;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link MonCompteService}. */
@Service
@Transactional(readOnly = true)
class MonCompteServiceImpl implements MonCompteService {

  private final UtilisateurRepository utilisateurs;
  private final EcoleService ecoles;
  private final ReferentielService referentiel;
  private final SecuriteProprietes proprietes;
  private final Clock horloge;

  @Autowired
  MonCompteServiceImpl(UtilisateurRepository utilisateurs, EcoleService ecoles,
      ReferentielService referentiel, SecuriteProprietes proprietes) {
    this(utilisateurs, ecoles, referentiel, proprietes, Clock.systemUTC());
  }

  MonCompteServiceImpl(UtilisateurRepository utilisateurs, EcoleService ecoles,
      ReferentielService referentiel, SecuriteProprietes proprietes, Clock horloge) {
    this.utilisateurs = utilisateurs;
    this.ecoles = ecoles;
    this.referentiel = referentiel;
    this.proprietes = proprietes;
    this.horloge = horloge;
  }

  @Override
  public CompteCourant lire(Long utilisateurId) {
    Utilisateur utilisateur = Optional.ofNullable(utilisateurId)
        .flatMap(utilisateurs::findById)
        .orElseThrow(EchecAuthentificationException::sessionRevoquee);
    Optional<InfosEcole> ecole = ecoles.infos(utilisateur.getEcoleId());
    ZoneId zone = ZoneId.of(ecole.map(InfosEcole::fuseauHoraire)
        .orElse(proprietes.fuseauHorairePlateforme()));
    List<AffectationRole> valides =
        utilisateur.affectationsValides(LocalDate.ofInstant(horloge.instant(), zone));

    List<Affectation> roles = valides.stream()
        .sorted(Comparator.comparing((AffectationRole a) -> a.getRole().getLibelle())
            .thenComparing(a -> a.getTypePerimetre().ordinal()))
        .map(a -> new Affectation(a.getRole().getCode(), a.getRole().getLibelle(),
            perimetre(a, ecole), a.getDateDebut(), a.getDateFin()))
        .toList();
    List<String> permissions = valides.stream()
        .flatMap(a -> a.getRole().getPermissions().stream())
        .map(Permission::getCode)
        .distinct()
        .sorted()
        .toList();
    boolean exigee = !utilisateur.estAdministrateurPlateforme()
        && ecole.map(InfosEcole::doubleAuthentification).orElse(false);

    return new CompteCourant(utilisateur.getId(), utilisateur.getPrenom(), utilisateur.getNom(),
        utilisateur.getEmail(), instant(utilisateur.getCreeLe()),
        ecole.map(e -> new CompteCourant.Ecole(e.id(), e.nom(), e.sigle())).orElse(null),
        utilisateur.estAdministrateurPlateforme(), roles, permissions, List.of(),
        instant(utilisateur.getMotDePasseModifieLe()),
        new DoubleAuthentification(exigee, instant(utilisateur.getTotpEnregistreLe())));
  }

  /** Libellé lu dans M3 pour un cycle ou un niveau (décision 0002), filtré par école. */
  private Perimetre perimetre(AffectationRole affectation, Optional<InfosEcole> ecole) {
    Long id = affectation.getPerimetreId();
    String libelle = switch (affectation.getTypePerimetre()) {
      case ECOLE -> ecole.map(InfosEcole::nom).orElse(null);
      case CYCLE -> referentiel.cycle(id).map(c -> c.libelle()).orElse(null);
      case NIVEAU -> referentiel.niveau(id)
          .map(n -> n.libelle() + " · " + n.libelleCycle()).orElse(null);
    };
    return new Perimetre(affectation.getTypePerimetre(), id, libelle);
  }

  private static Instant instant(LocalDateTime utc) {
    return utc == null ? null : utc.toInstant(ZoneOffset.UTC);
  }
}
