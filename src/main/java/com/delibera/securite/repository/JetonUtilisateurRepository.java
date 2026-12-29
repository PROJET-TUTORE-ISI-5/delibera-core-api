package com.delibera.securite.repository;

import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.TypeJeton;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Jetons à usage unique, retrouvés par leur empreinte. */
public interface JetonUtilisateurRepository extends JpaRepository<JetonUtilisateur, Long> {

  Optional<JetonUtilisateur> findByEmpreinteAndType(String empreinte, TypeJeton type);

  /** Jetons encore utilisables d'un compte, pour les révoquer (nouveau lien, verrouillage). */
  List<JetonUtilisateur> findByUtilisateurIdAndTypeAndUtiliseFalse(Long utilisateurId,
      TypeJeton type);

  /** Supprime tous les jetons d'un compte, avant de supprimer un compte jamais activé (0045). */
  void deleteByUtilisateurId(Long utilisateurId);

  /** Jetons encore utilisables, d'un type donné, des comptes d'une école (suspension, CU15). */
  List<JetonUtilisateur> findByUtilisateurEcoleIdAndTypeAndUtiliseFalse(Long ecoleId,
      TypeJeton type);
}
