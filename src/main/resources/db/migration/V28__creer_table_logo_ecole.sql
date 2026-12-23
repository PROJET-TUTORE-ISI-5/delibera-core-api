-- Logo de l'école (décision 0034) : en base, une ligne par école, et non dans le stockage des
-- documents (M8), qui dépend du module école. PNG ou SVG nettoyé, 1 Mo au plus, carré.

create table logo_ecole (
  ecole_id    bigint       not null,
  contenu     bytea        not null,
  type        varchar(20)  not null,
  nom_fichier varchar(255) not null,
  taille      integer      not null,
  empreinte   varchar(64)  not null,
  depose_le   timestamp(6) not null,
  constraint pk_logo_ecole primary key (ecole_id),
  constraint fk_logo_ecole_ecole foreign key (ecole_id) references ecole (id),
  constraint ck_logo_ecole_type check (type in ('image/png', 'image/svg+xml')),
  constraint ck_logo_ecole_taille check (taille between 1 and 1048576)
);
