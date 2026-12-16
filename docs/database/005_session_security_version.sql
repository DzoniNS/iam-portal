-- Izvršiti kao vlasnik users tabele pre pokretanja nove verzije aplikacije.
-- Nedestruktivna i ponovljiva migracija; bez novih tabela.
BEGIN;
ALTER TABLE public.users ADD COLUMN IF NOT EXISTS security_version bigint NOT NULL DEFAULT 0;
COMMIT;
