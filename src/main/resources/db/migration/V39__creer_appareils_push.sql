-- M10 – Notifications push (décision 0051) : appareils inscrits par chaque compte, un par
-- jeton ; la tâche d'envoi pousse chaque notification de la cloche une seule fois.

create sequence appareil_push_seq start with 1 increment by 50;

create table appareil_push (
  id             bigint        not null,
  verrou         integer       not null,
  cree_le        timestamp(6)  not null,
  modifie_le     timestamp(6)  not null,
  utilisateur_id bigint        not null,
  -- EXPO : application mobile ; WEB : navigateur (Web Push).
  canal          varchar(10)   not null,
  -- Jeton Expo, ou adresse d'abonnement Web Push.
  jeton          varchar(1000) not null,
  -- Clés de chiffrement d'un abonnement Web Push ; nulles pour Expo.
  cle_p256dh     varchar(200),
  cle_auth       varchar(100),
  libelle        varchar(100),
  constraint pk_appareil_push primary key (id),
  constraint uk_appareil_push_jeton unique (jeton),
  constraint ck_appareil_push_canal check (canal in ('EXPO', 'WEB')),
  constraint fk_appareil_push_utilisateur foreign key (utilisateur_id)
    references utilisateur (id) on delete cascade
);

create index ix_appareil_push_utilisateur on appareil_push (utilisateur_id);

-- Notification déjà poussée (ou à ne pas pousser) : la tâche ne la reprend pas.
alter table notification add column push_traite_le timestamp(6);
-- Les notifications d'avant la mise en service ne sont pas poussées.
update notification set push_traite_le = cree_le;
create index ix_notification_push_a_traiter on notification (cree_le)
  where push_traite_le is null;
