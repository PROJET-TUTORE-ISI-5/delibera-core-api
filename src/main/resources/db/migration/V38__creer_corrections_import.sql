-- Décision 0049 : le gestionnaire corrige les cellules de l'aperçu d'un import avant de le
-- valider. Les corrections vivent avec le contenu du fichier : effacées à la validation (décision
-- 0009), supprimées avec l'aperçu expiré. Seul leur nombre reste dans l'historique.

alter table import_fichier add column nb_corrections integer not null default 0;

create sequence import_correction_seq start with 1 increment by 50;
create table import_correction (
  id                 bigint        not null,
  verrou             integer       not null,
  cree_le            timestamp(6)  not null,
  modifie_le         timestamp(6)  not null,
  ecole_id           bigint        not null,
  import_fichier_id  bigint        not null,
  -- Numéro de la ligne dans le fichier (1 : ligne d'en-tête).
  ligne              integer       not null,
  -- Position de la colonne dans le fichier, à partir de 0.
  colonne            integer       not null,
  valeur             varchar(1000) not null,
  constraint pk_import_correction primary key (id),
  constraint fk_import_correction_ecole foreign key (ecole_id) references ecole (id),
  constraint fk_import_correction_import foreign key (import_fichier_id)
    references import_fichier (id) on delete cascade,
  constraint uk_import_correction unique (import_fichier_id, ligne, colonne),
  constraint ck_import_correction_position check (ligne >= 2 and colonne >= 0)
);
