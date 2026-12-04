-- M9 – Audit : journal non effaçable (BF15, BNF03, BNF13).
-- Décision 0005 : la table est créée complète dès l'itération 1 ; la consultation (CU11) suit.

create sequence journal_audit_seq start with 1 increment by 50;

create table journal_audit (
  id              bigint       not null,
  verrou          integer      not null,
  cree_le         timestamp(6) not null,
  modifie_le      timestamp(6) not null,
  action          varchar(80)  not null,
  entite          varchar(80),
  entite_id       bigint,
  resume          varchar(255),
  motif           text,
  deliberation_id bigint,
  ancienne_valeur text,
  nouvelle_valeur text,
  date_action     timestamp(6) not null,
  adresse_ip      varchar(45),
  -- Nul pour les actions de la plateforme et les connexions échouées sans compte identifié.
  ecole_id        bigint,
  -- Auteur de l'action (M1). Pas de clé étrangère : la table des utilisateurs viendra avec M1,
  -- et une entrée doit survivre à tout changement de compte.
  utilisateur_id  bigint,
  constraint pk_journal_audit primary key (id),
  constraint fk_journal_audit_ecole foreign key (ecole_id) references ecole (id)
);

create index ix_journal_audit_ecole_date on journal_audit (ecole_id, date_action);
create index ix_journal_audit_entite on journal_audit (entite, entite_id);
create index ix_journal_audit_action on journal_audit (action);
create index ix_journal_audit_deliberation on journal_audit (ecole_id, deliberation_id, date_action);

-- Non-effaçabilité (décision 0005) : refus de toute modification ou suppression, quel que soit
-- l'utilisateur PostgreSQL, y compris le propriétaire de la table.
create function journal_audit_non_effacable() returns trigger
language plpgsql as $$
begin
  raise exception 'Le journal d''audit est non effaçable : % refusé sur journal_audit', tg_op
    using errcode = 'insufficient_privilege';
end;
$$;

create trigger tr_journal_audit_non_modifiable
  before update or delete on journal_audit
  for each row execute function journal_audit_non_effacable();

create trigger tr_journal_audit_non_tronquable
  before truncate on journal_audit
  for each statement execute function journal_audit_non_effacable();
