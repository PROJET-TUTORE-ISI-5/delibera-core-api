package com.delibera.referentiel.web;

import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.service.DonneesNiveau;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Conversion des niveaux entre DTO et service. */
@Mapper
interface NiveauMapper {

  @Mapping(target = "cycleId", source = "cycle.id")
  @Mapping(target = "cycleCode", source = "cycle.code")
  @Mapping(target = "cycleLibelle", source = "cycle.libelle")
  @Mapping(target = "niveauSuivantId", source = "niveauSuivant.id")
  @Mapping(target = "niveauSuivantCode", source = "niveauSuivant.code")
  NiveauResponse versReponse(Niveau niveau);

  DonneesNiveau versDonnees(EnregistrerNiveauRequest requete);
}
