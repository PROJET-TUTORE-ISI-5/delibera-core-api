package com.delibera.importation.service;

import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.repository.ImportFichierRepository;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * Permission exigée selon le type de données (SPEC M5, sections 3 et 9) : {@code DONNEES_IMPORTER}
 * pour tous les types, sauf {@code NOTES_RATTRAPAGE} qui exige {@code RATTRAPAGE_SAISIR}.
 *
 * <p>Utilisé dans les expressions {@code @PreAuthorize} de {@link ImportService} : un refus donne
 * 403 et il est journalisé ({@code REFUS_ACCES}), comme toute permission absente.
 */
@Component("autorisationsImport")
public class AutorisationsImport {

  private final ImportFichierRepository imports;

  AutorisationsImport(ImportFichierRepository imports) {
    this.imports = imports;
  }

  /**
   * L'utilisateur peut-il lire ou valider cet import ? Un import inconnu dans l'école est laissé
   * au service, qui répond 404, si l'utilisateur a au moins une permission d'import.
   */
  public boolean peutTraiter(Long importId, Authentication authentification) {
    Set<TypeDonneesImport> autorises = typesAutorises(authentification);
    return imports.typeDe(importId).map(autorises::contains).orElse(!autorises.isEmpty());
  }

  /** Types de données que l'utilisateur peut importer. */
  static Set<TypeDonneesImport> typesAutorises(Authentication authentification) {
    if (authentification == null) {
      return EnumSet.noneOf(TypeDonneesImport.class);
    }
    Set<String> permissions = authentification.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .collect(Collectors.toSet());
    return Arrays.stream(TypeDonneesImport.values())
        .filter(type -> permissions.contains(type.getPermission()))
        .collect(Collectors.toCollection(() -> EnumSet.noneOf(TypeDonneesImport.class)));
  }
}
