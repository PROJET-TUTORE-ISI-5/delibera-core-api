-- Décision 0044 : un compte, plusieurs écoles. Un rattachement par école, l'école de chaque
-- affectation, l'école active de chaque session et la dernière école utilisée.
create sequence rattachement_ecole_seq start with 1 increment by 50;

create table rattachement_ecole (
  id             bigint       not null,
  verrou         integer      not null,
  cree_le        timestamp(6) not null,
  modifie_le     timestamp(6) not null,
  utilisateur_id bigint       not null,
  ecole_id       bigint       not null,
  statut         varchar(10)  not null,
  actif          boolean      not null,
  invite_le      timestamp(6),
  accepte_le     timestamp(6),
  constraint pk_rattachement_ecole primary key (id),
  constraint fk_rattachement_ecole_utilisateur foreign key (utilisateur_id)
    references utilisateur (id),
  constraint fk_rattachement_ecole_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_rattachement_ecole unique (utilisateur_id, ecole_id),
  constraint ck_rattachement_ecole_statut check (statut in ('INVITE', 'ACTIF'))
);

create index ix_rattachement_ecole_ecole on rattachement_ecole (ecole_id, statut);

-- Chaque compte d'école existant est rattaché à son école, avec son activation actuelle.
insert into rattachement_ecole (id, verrou, cree_le, modifie_le, utilisateur_id, ecole_id,
  statut, actif, accepte_le)
select nextval('rattachement_ecole_seq'), 0, now(), now(), u.id, u.ecole_id, 'ACTIF', u.actif,
  u.cree_le
from utilisateur u
where u.ecole_id is not null;

-- École où vaut l'affectation : celle du rôle personnalisé, sinon celle du compte.
alter table affectation_role add column ecole_id bigint;
update affectation_role a set ecole_id = coalesce(r.ecole_id, u.ecole_id)
from role r, utilisateur u
where r.id = a.role_id and u.id = a.utilisateur_id;
alter table affectation_role add constraint fk_affectation_role_ecole
  foreign key (ecole_id) references ecole (id);
create index ix_affectation_role_ecole on affectation_role (ecole_id);

-- École active de chaque session (nulle pour l'administrateur de la plateforme).
alter table session_utilisateur add column ecole_id bigint;
update session_utilisateur s set ecole_id = u.ecole_id
from utilisateur u
where u.id = s.utilisateur_id;
create index ix_session_utilisateur_ecole on session_utilisateur (ecole_id);

-- Dernière école utilisée, pour la prochaine connexion.
alter table utilisateur add column derniere_ecole_id bigint;
update utilisateur set derniere_ecole_id = ecole_id;
