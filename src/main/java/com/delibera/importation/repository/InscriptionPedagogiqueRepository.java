package com.delibera.importation.repository;

import com.delibera.importation.domaine.InscriptionPedagogique;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Inscriptions aux enseignements de l'école courante (filtre d'isolation). Réservé à M5. */
public interface InscriptionPedagogiqueRepository
    extends JpaRepository<InscriptionPedagogique, Long> {

  /**
   * Couples déjà enregistrés {@code inscriptionAnnuelleId|enseignementId} parmi ces inscriptions
   * annuelles.
   */
  @Query("select concat(ip.inscriptionAnnuelle.id, '|', ip.enseignement.id) "
      + "from InscriptionPedagogique ip where ip.inscriptionAnnuelle.id in :inscriptionIds")
  List<String> couples(Collection<Long> inscriptionIds);
}
