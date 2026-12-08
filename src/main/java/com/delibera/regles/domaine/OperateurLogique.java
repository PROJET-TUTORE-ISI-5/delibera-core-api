package com.delibera.regles.domaine;

/** Combinaison des conditions d'une règle : toutes en ET, ou toutes en OU (BF04). */
public enum OperateurLogique {
  ET {
    @Override
    public boolean combiner(int conditions, int satisfaites) {
      return satisfaites == conditions;
    }
  },
  OU {
    @Override
    public boolean combiner(int conditions, int satisfaites) {
      return satisfaites > 0;
    }
  };

  /** La règle est satisfaite, d'après le nombre de ses conditions et de celles satisfaites. */
  public abstract boolean combiner(int conditions, int satisfaites);
}
