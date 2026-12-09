-- M9 – Audit : consultation du journal (CU11).
-- Recherche libre dans l'objet et le motif sans tenir compte de la casse ni des accents
-- (décision du 09/12/2026 : extension unaccent). L'extension est « trusted » depuis
-- PostgreSQL 13 : le propriétaire de la base peut la créer.

create extension if not exists unaccent;

-- unaccent() n'est pas déclarée immuable ; cette enveloppe fixe le dictionnaire, ce qui permet
-- de l'utiliser dans une expression indexée si le volume l'exige un jour.
create function delibera_normaliser(texte text) returns text
language sql immutable strict parallel safe
as $$ select lower(public.unaccent('public.unaccent'::regdictionary, texte)) $$;
