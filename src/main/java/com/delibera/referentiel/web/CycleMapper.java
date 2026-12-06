package com.delibera.referentiel.web;

import com.delibera.referentiel.domaine.Cycle;
import org.mapstruct.Mapper;

/** Conversion des cycles en DTO de réponse. */
@Mapper
interface CycleMapper {

  CycleResponse versReponse(Cycle cycle);
}
