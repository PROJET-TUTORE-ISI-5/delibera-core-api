package com.delibera.audit.repository;

import com.delibera.audit.domaine.JournalAudit;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

/**
 * Fragment de {@link JournalAuditRepository} (suffixe {@code Impl}, détecté par Spring Data). Le
 * texte libre passe par {@code delibera_normaliser} (migration V10) des deux côtés du
 * {@code like}.
 */
class RechercheJournalImpl implements RechercheJournal {

  private static final char ECHAPPEMENT = '\\';
  private static final String NORMALISER = "delibera_normaliser";
  private static final String TEXTE = "texte";

  @PersistenceContext
  private EntityManager entityManager;

  @Override
  public Page<JournalAudit> rechercher(CriteresJournal criteres, Pageable page) {
    TypedQuery<JournalAudit> requete = lier(entityManager.createQuery(selection(criteres)),
        criteres);
    requete.setFirstResult((int) page.getOffset());
    requete.setMaxResults(page.getPageSize());
    List<JournalAudit> contenu = requete.getResultList();

    CriteriaBuilder cb = entityManager.getCriteriaBuilder();
    CriteriaQuery<Long> comptage = cb.createQuery(Long.class);
    Root<JournalAudit> racine = comptage.from(JournalAudit.class);
    comptage.select(cb.count(racine)).where(predicats(cb, racine, criteres));
    long total = lier(entityManager.createQuery(comptage), criteres).getSingleResult();
    return new PageImpl<>(contenu, page, total);
  }

  @Override
  public List<JournalAudit> toutes(CriteresJournal criteres) {
    return lier(entityManager.createQuery(selection(criteres)), criteres).getResultList();
  }

  private CriteriaQuery<JournalAudit> selection(CriteresJournal criteres) {
    CriteriaBuilder cb = entityManager.getCriteriaBuilder();
    CriteriaQuery<JournalAudit> requete = cb.createQuery(JournalAudit.class);
    Root<JournalAudit> racine = requete.from(JournalAudit.class);
    return requete.select(racine).where(predicats(cb, racine, criteres))
        .orderBy(cb.desc(racine.get("dateAction")), cb.desc(racine.get("id")));
  }

  private static Predicate[] predicats(CriteriaBuilder cb, Root<JournalAudit> racine,
      CriteresJournal c) {
    List<Predicate> liste = new ArrayList<>();
    liste.add(c.ecoleId() == null
        ? cb.isNull(racine.get("ecoleId"))
        : cb.equal(racine.get("ecoleId"), c.ecoleId()));
    if (c.depuis() != null) {
      liste.add(cb.greaterThanOrEqualTo(racine.get("dateAction"), c.depuis()));
    }
    if (c.avant() != null) {
      liste.add(cb.lessThan(racine.get("dateAction"), c.avant()));
    }
    egal(cb, racine, liste, "utilisateurId", c.utilisateurId());
    egal(cb, racine, liste, "action", c.action());
    egal(cb, racine, liste, "entite", c.entite());
    egal(cb, racine, liste, "entiteId", c.entiteId());
    egal(cb, racine, liste, "deliberationId", c.deliberationId());
    if (c.actionsParmi() != null) {
      liste.add(c.actionsParmi().isEmpty()
          ? cb.disjunction()
          : racine.get("action").in(c.actionsParmi()));
    }
    if (c.actionsHors() != null && !c.actionsHors().isEmpty()) {
      liste.add(cb.not(racine.get("action").in(c.actionsHors())));
    }
    if (avecTexte(c)) {
      Expression<String> motif = cb.function(NORMALISER, String.class,
          cb.parameter(String.class, TEXTE));
      liste.add(cb.or(
          cb.like(cb.function(NORMALISER, String.class, racine.get("resume")), motif, ECHAPPEMENT),
          cb.like(cb.function(NORMALISER, String.class, racine.get("motif")), motif,
              ECHAPPEMENT)));
    }
    return liste.toArray(Predicate[]::new);
  }

  private static boolean avecTexte(CriteresJournal c) {
    return c.texte() != null && !c.texte().isBlank();
  }

  /** Lie le motif du texte libre, toujours passé en paramètre. */
  private static <T> TypedQuery<T> lier(TypedQuery<T> requete, CriteresJournal c) {
    if (avecTexte(c)) {
      requete.setParameter(TEXTE, "%" + echapper(c.texte().strip()) + "%");
    }
    return requete;
  }

  private static void egal(CriteriaBuilder cb, Root<JournalAudit> racine, List<Predicate> liste,
      String attribut, Object valeur) {
    if (valeur != null) {
      liste.add(cb.equal(racine.get(attribut), valeur));
    }
  }

  /** Les caractères {@code %} et {@code _} saisis sont cherchés tels quels. */
  static String echapper(String texte) {
    return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
