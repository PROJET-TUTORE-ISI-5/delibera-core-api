package com.delibera.importation.repository;

import com.delibera.importation.domaine.ImportFichier;
import com.delibera.importation.domaine.StatutImport;
import com.delibera.importation.domaine.TypeDonneesImport;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Imports de l'école courante (filtre d'isolation). Les listes et le détail passent par
 * {@link ResumeImport} : ils ne chargent jamais le contenu des fichiers (10 Mo au plus chacun).
 */
public interface ImportFichierRepository extends JpaRepository<ImportFichier, Long> {

  /** Le même fichier (même empreinte) a-t-il déjà été importé dans l'école ? (CU03) */
  boolean existsByEmpreinteSha256AndStatut(String empreinteSha256, StatutImport statut);

  /** Historique des imports des types donnés, filtré par type et par année si précisés. */
  @Query(value = "select i.id as id, i.typeDonnees as typeDonnees, i.nomFichier as nomFichier, "
      + "i.anneeId as anneeId, i.statut as statut, i.dateImport as dateImport, "
      + "i.dateValidation as dateValidation, i.nbLignes as nbLignes, "
      + "i.nbImportees as nbImportees, i.nbExclues as nbExclues, "
      + "i.nbAnomalies as nbAnomalies, i.nbCorrections as nbCorrections "
      + "from ImportFichier i "
      + "where i.typeDonnees in :types and (:type is null or i.typeDonnees = :type) "
      + "and (:anneeId is null or i.anneeId = :anneeId)",
      countQuery = "select count(i) from ImportFichier i where i.typeDonnees in :types "
          + "and (:type is null or i.typeDonnees = :type) "
          + "and (:anneeId is null or i.anneeId = :anneeId)")
  Page<ResumeImport> rechercher(@Param("types") Collection<TypeDonneesImport> types,
      @Param("type") TypeDonneesImport type, @Param("anneeId") Long anneeId, Pageable page);

  /** Métadonnées d'un import, sans son contenu. */
  @Query("select i.id as id, i.typeDonnees as typeDonnees, i.nomFichier as nomFichier, "
      + "i.anneeId as anneeId, i.statut as statut, i.dateImport as dateImport, "
      + "i.dateValidation as dateValidation, i.nbLignes as nbLignes, "
      + "i.nbImportees as nbImportees, i.nbExclues as nbExclues, "
      + "i.nbAnomalies as nbAnomalies, i.nbCorrections as nbCorrections "
      + "from ImportFichier i where i.id = :id")
  Optional<ResumeImport> resume(@Param("id") Long id);

  /** Type d'un import, pour le contrôle de permission. */
  @Query("select i.typeDonnees from ImportFichier i where i.id = :id")
  Optional<TypeDonneesImport> typeDe(@Param("id") Long id);

  /**
   * Supprime les imports en attente depuis avant {@code limite}, dans toutes les écoles
   * (décision 0009). Requête native : le filtre d'isolation ne s'y applique pas, ce que veut une
   * tâche planifiée qui ne tourne pour aucune école.
   */
  @Modifying
  @Query(value = "delete from import_fichier where statut = 'EN_ATTENTE' "
      + "and date_import < :limite", nativeQuery = true)
  int purgerEnAttente(@Param("limite") LocalDateTime limite);

  /** Métadonnées d'un import (projection : sans contenu). */
  interface ResumeImport {

    Long getId();

    TypeDonneesImport getTypeDonnees();

    String getNomFichier();

    Long getAnneeId();

    StatutImport getStatut();

    LocalDateTime getDateImport();

    LocalDateTime getDateValidation();

    int getNbLignes();

    int getNbImportees();

    int getNbExclues();

    int getNbAnomalies();

    int getNbCorrections();
  }
}
