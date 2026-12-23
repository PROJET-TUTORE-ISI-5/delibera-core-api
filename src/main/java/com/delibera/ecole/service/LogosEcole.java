package com.delibera.ecole.service;

import com.delibera.audit.service.AuditService;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.domaine.LogoEcole;
import com.delibera.ecole.repository.LogoEcoleRepository;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Dépôt, retrait et lecture du logo (décision 0034), pour l'école courante et pour la console.
 * Chaque changement est journalisé ({@code ECOLE_MODIFIEE}) avec le nom, le type, la taille et
 * l'empreinte du fichier, jamais son contenu.
 */
@Component
class LogosEcole {

  private final LogoEcoleRepository logos;
  private final AuditService audit;
  private final Clock horloge = Clock.systemUTC();

  LogosEcole(LogoEcoleRepository logos, AuditService audit) {
    this.logos = logos;
    this.audit = audit;
  }

  void deposer(Ecole ecole, byte[] contenu, String nomFichier, String origine) {
    Logo controle = ControleLogo.controler(contenu);
    Optional<LogoEcole> actuel = logos.findById(ecole.getId());
    Map<String, Object> avant =
        Map.of("logo", actuel.<Object>map(LogosEcole::metadonnees).orElse("aucun"));
    LogoEcole logo = actuel.orElseGet(() -> new LogoEcole(ecole.getId()));
    byte[] octets = controle.contenu();
    logo.remplacer(octets, controle.type(), nom(nomFichier), empreinte(octets),
        LocalDateTime.now(horloge));
    logos.save(logo);
    audit.journaliser("ECOLE_MODIFIEE", "Ecole", ecole.getId(), null,
        ecole.getCode() + " (" + origine + ")", null, avant, Map.of("logo", metadonnees(logo)));
  }

  void retirer(Ecole ecole, String origine) {
    logos.findById(ecole.getId()).ifPresent(logo -> {
      Map<String, Object> avant = Map.of("logo", metadonnees(logo));
      logos.delete(logo);
      audit.journaliser("ECOLE_MODIFIEE", "Ecole", ecole.getId(), null,
          ecole.getCode() + " (" + origine + ")", null, avant, Map.of("logo", "aucun"));
    });
  }

  Optional<Logo> lire(Long ecoleId) {
    return ecoleId == null ? Optional.empty()
        : logos.findById(ecoleId).map(l -> new Logo(l.getContenu(), l.getType()));
  }

  boolean existe(Long ecoleId) {
    return logos.existsById(ecoleId);
  }

  Set<Long> ecolesAvecLogo(Collection<Long> ecoleIds) {
    return ecoleIds.isEmpty() ? Set.of() : logos.ecolesAvecLogo(ecoleIds);
  }

  private static Map<String, Object> metadonnees(LogoEcole logo) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("nomFichier", logo.getNomFichier());
    m.put("type", logo.getType());
    m.put("taille", logo.getTaille());
    m.put("empreinte", logo.getEmpreinte());
    return m;
  }

  /** Nom du fichier sans chemin, 255 caractères au plus. */
  static String nom(String nomFichier) {
    String n = nomFichier == null ? "" : nomFichier.replace('\\', '/');
    n = n.substring(n.lastIndexOf('/') + 1).strip();
    if (n.isEmpty()) {
      return "logo";
    }
    return n.length() > 255 ? n.substring(0, 255) : n;
  }

  private static String empreinte(byte[] contenu) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
