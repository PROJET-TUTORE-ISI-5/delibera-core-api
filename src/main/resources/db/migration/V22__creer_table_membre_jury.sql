-- M7 – Délibération, lot 2 : jury d'une délibération (CU17).
--
-- Exactement un président et au moins un membre, chacun désigné une seule fois (contrôlé par
-- M7 ; l'index partiel garantit un seul président). Les droits de jury ne valent que pour la
-- délibération (A8, décisions 0006 et 0019).

create sequence membre_jury_seq start with 1 increment by 50;

create table membre_jury (
  id               bigint       not null,
  verrou           integer      not null,
  cree_le          timestamp(6) not null,
  modifie_le       timestamp(6) not null,
  ecole_id         bigint       not null,
  deliberation_id  bigint       not null,
  utilisateur_id   bigint       not null,
  qualite          varchar(10)  not null,
  date_designation date         not null,
  constraint pk_membre_jury primary key (id),
  constraint fk_membre_jury_ecole foreign key (ecole_id) references ecole (id),
  constraint fk_membre_jury_deliberation foreign key (deliberation_id, ecole_id)
    references deliberation (id, ecole_id),
  constraint fk_membre_jury_utilisateur foreign key (utilisateur_id) references utilisateur (id),
  constraint uk_membre_jury_utilisateur unique (deliberation_id, utilisateur_id),
  constraint ck_membre_jury_qualite check (qualite in ('PRESIDENT', 'MEMBRE'))
);

create unique index uk_membre_jury_president on membre_jury (deliberation_id)
  where qualite = 'PRESIDENT';
create index ix_membre_jury_utilisateur on membre_jury (utilisateur_id);
