-- M1 – Un jeton d'étape (décision 0001) désigne l'étape qu'il ouvre : chaque route n'accepte que
-- le jeton de son étape, et une étape ne peut pas être sautée.
alter table jeton_utilisateur add column etape varchar(30);

alter table jeton_utilisateur add constraint ck_jeton_utilisateur_etape check (
  (type = 'ETAPE_CONNEXION') = (etape is not null)
  and (etape is null or etape in ('CODE_TOTP', 'CHANGEMENT_MOT_DE_PASSE', 'ENROLEMENT_TOTP'))
);
