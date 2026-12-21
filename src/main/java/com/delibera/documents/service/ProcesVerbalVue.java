package com.delibera.documents.service;

import com.delibera.documents.domaine.ProcesVerbal;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.Map;

/** Version d'un procès-verbal (CU09). */
@Schema(description = "Version d'un procès-verbal de délibération")
public record ProcesVerbalVue(
    Long id,
    Long deliberationId,
    @Schema(example = "SJI-PV-2026-0042") String numero,
    @Schema(description = "1 au premier PV, puis + 1 à chaque génération") int version,
    @Schema(description = "Généré hors séance et avant la clôture : ne se signe pas")
        boolean projet,
    LocalDateTime dateGeneration,
    String generePar,
    long taille,
    @Schema(description = "Empreinte SHA-256 du fichier PDF") String empreinteSha256,
    @Schema(description = "Empreinte SHA-256 des données du PV, imprimée en pied de page")
        String empreinteContenu,
    LocalDateTime dateSignature,
    String signePar) {

  static ProcesVerbalVue de(ProcesVerbal pv, Map<Long, String> noms) {
    return new ProcesVerbalVue(pv.getId(), pv.getDeliberationId(), pv.getNumero(),
        pv.getVersion(), pv.isProjet(), pv.getDateGeneration(), noms.get(pv.getGenerePar()),
        pv.getTaille(), pv.getEmpreinteSha256(), pv.getEmpreinteContenu(),
        pv.getDateSignature(), pv.getSignePar() == null ? null : noms.get(pv.getSignePar()));
  }
}
