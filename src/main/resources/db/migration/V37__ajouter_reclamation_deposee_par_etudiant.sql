-- Décision 0048, lot 2 : un étudiant dépose lui-même sa réclamation depuis le portail. Elle n'a
-- alors pas d'auteur parmi le personnel.
alter table reclamation alter column enregistree_par drop not null;
alter table reclamation add column deposee_par_etudiant boolean not null default false;
alter table reclamation add constraint ck_reclamation_auteur
  check (deposee_par_etudiant or enregistree_par is not null);
