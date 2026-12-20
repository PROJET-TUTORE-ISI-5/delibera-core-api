package com.delibera.calcul.domaine;

import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Niveau;
import java.util.Objects;

/**
 * EC dû par un étudiant (BF08) : ses crédits, son niveau et son année d'origine. Il est repris
 * l'année suivante par une inscription pédagogique de motif {@code DETTE}.
 */
public class Dette {

  private final EC ec;
  private final int credits;
  private final Niveau niveauOrigine;
  private final AnneeAcademique anneeOrigine;

  public Dette(EC ec, int credits, Niveau niveauOrigine, AnneeAcademique anneeOrigine) {
    this.ec = Objects.requireNonNull(ec, "ec");
    this.credits = credits;
    this.niveauOrigine = Objects.requireNonNull(niveauOrigine, "niveauOrigine");
    this.anneeOrigine = Objects.requireNonNull(anneeOrigine, "anneeOrigine");
  }

  public EC getEc() {
    return ec;
  }

  public int getCredits() {
    return credits;
  }

  public Niveau getNiveauOrigine() {
    return niveauOrigine;
  }

  public AnneeAcademique getAnneeOrigine() {
    return anneeOrigine;
  }
}
