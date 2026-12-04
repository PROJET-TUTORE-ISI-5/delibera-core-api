-- M2 – Écoles clientes : table ecole, racine de l'isolation (BNF12).
-- Première migration métier : toutes les tables d'école y feront référence par ecole_id.

create sequence ecole_seq start with 1 increment by 50;

create table ecole (
  id                      bigint       not null,
  verrou                  integer      not null,
  cree_le                 timestamp(6) not null,
  modifie_le              timestamp(6) not null,
  code                    varchar(20)  not null,
  nom                     varchar(150) not null,
  sigle                   varchar(12)  not null,
  statut                  varchar(20)  not null,
  date_adhesion           date         not null,
  double_authentification boolean      not null,
  fuseau_horaire          varchar(64)  not null,
  constraint pk_ecole primary key (id),
  constraint uk_ecole_code unique (code),
  constraint ck_ecole_statut check (statut in ('ACTIVE', 'SUSPENDUE')),
  constraint ck_ecole_sigle check (char_length(sigle) between 2 and 12)
);
