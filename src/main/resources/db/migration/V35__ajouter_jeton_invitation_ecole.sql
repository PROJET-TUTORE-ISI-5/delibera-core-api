-- Décision 0044 : invitation d'un compte existant dans une autre école. Le jeton du lien
-- d'acceptation désigne l'école qui invite.
alter table jeton_utilisateur add column ecole_id bigint;
alter table jeton_utilisateur add constraint fk_jeton_utilisateur_ecole
  foreign key (ecole_id) references ecole (id);

alter table jeton_utilisateur drop constraint ck_jeton_utilisateur_type;
alter table jeton_utilisateur add constraint ck_jeton_utilisateur_type
  check (type in ('ACTIVATION', 'REINITIALISATION', 'ETAPE_CONNEXION', 'INVITATION'));
alter table jeton_utilisateur add constraint ck_jeton_utilisateur_invitation
  check ((type = 'INVITATION') = (ecole_id is not null));
