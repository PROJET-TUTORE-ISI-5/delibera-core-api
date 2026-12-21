-- M8 – Documents, lot 1 : procès-verbaux de délibération (CU09, décision 0025).
--
-- Chaque génération ajoute une version ; les versions d'une délibération partagent un numéro.
-- Le PDF est stocké hors de la base (chemin relatif au dossier des documents) ; son empreinte
-- SHA-256 prouve qu'il n'a pas été modifié. L'empreinte du contenu, imprimée sur le PV, porte sur
-- ses données. Un PV généré avant la clôture est un projet : il ne se signe pas.

create sequence proces_verbal_seq start with 1 increment by 50;

create table proces_verbal (
  id                bigint        not null,
  verrou            integer       not null,
  cree_le           timestamp(6)  not null,
  modifie_le        timestamp(6)  not null,
  ecole_id          bigint        not null,
  deliberation_id   bigint        not null,
  numero            varchar(40)   not null,
  version           integer       not null,
  projet            boolean       not null,
  date_generation   timestamp(6)  not null,
  genere_par        bigint        not null,
  chemin_fichier    varchar(255)  not null,
  taille            bigint        not null,
  empreinte_sha256  varchar(64)   not null,
  empreinte_contenu varchar(64)   not null,
  date_signature    timestamp(6),
  signe_par         bigint,
  constraint pk_proces_verbal primary key (id),
  constraint fk_proces_verbal_ecole foreign key (ecole_id) references ecole (id),
  constraint fk_proces_verbal_deliberation foreign key (deliberation_id, ecole_id)
    references deliberation (id, ecole_id),
  constraint fk_proces_verbal_genere_par foreign key (genere_par) references utilisateur (id),
  constraint fk_proces_verbal_signe_par foreign key (signe_par) references utilisateur (id),
  constraint uk_proces_verbal_numero_version unique (ecole_id, numero, version),
  constraint uk_proces_verbal_deliberation_version unique (deliberation_id, version),
  constraint ck_proces_verbal_version check (version >= 1),
  constraint ck_proces_verbal_signature check ((date_signature is null) = (signe_par is null)),
  constraint ck_proces_verbal_projet_non_signe check (not (projet and date_signature is not null))
);

create index ix_proces_verbal_numero on proces_verbal (ecole_id, numero);
