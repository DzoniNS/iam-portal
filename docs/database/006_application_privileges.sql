-- Pokrenuti u pgAdmin Query Tool-u kao PostgreSQL administrator, u iam_db.
-- Prvo primeniti 005. Aplikaciju zaustaviti tokom promene privilegija.
-- Testovi koriste zamenu iam_user -> iam_review_app, iam_owner -> iam_review_owner.
-- Nema brisanja podataka. Cela promena je transakcijska i ponovljiva.
BEGIN;
DO $security$
DECLARE obj record;
BEGIN
    IF current_database() NOT IN ('iam_db', 'iam_test', 'iam_showcase') THEN
        RAISE EXCEPTION 'Unexpected database';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = current_user AND rolsuper) THEN
        RAISE EXCEPTION 'Run this procedure as PostgreSQL administrator';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname='iam_user') THEN
        RAISE EXCEPTION 'Application role does not exist';
    END IF;
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname='iam_user'
        AND (rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls))
        OR EXISTS (SELECT 1 FROM pg_auth_members WHERE member=(SELECT oid FROM pg_roles WHERE rolname='iam_user')) THEN
        RAISE EXCEPTION 'Remove elevated application privileges and role memberships after manual review';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname='iam_owner') THEN
        CREATE ROLE iam_owner NOLOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname='iam_owner'
        AND (rolcanlogin OR rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls)) THEN
        RAISE EXCEPTION 'Owner role must be an unprivileged NOLOGIN role';
    END IF;
    -- Transfer database/schema ownership too: otherwise the app could drop the schema/database.
    EXECUTE format('ALTER DATABASE %I OWNER TO iam_owner', current_database());
    ALTER SCHEMA public OWNER TO iam_owner;
    FOR obj IN SELECT tablename FROM pg_tables WHERE schemaname='public' LOOP
        EXECUTE format('ALTER TABLE public.%I OWNER TO iam_owner', obj.tablename);
    END LOOP;
    FOR obj IN SELECT sequencename FROM pg_sequences WHERE schemaname='public' LOOP
        EXECUTE format('ALTER SEQUENCE public.%I OWNER TO iam_owner', obj.sequencename);
    END LOOP;
    EXECUTE format('REVOKE ALL ON DATABASE %I FROM PUBLIC, iam_user', current_database());
    EXECUTE format('GRANT CONNECT ON DATABASE %I TO iam_user', current_database());
END
$security$;
REVOKE ALL ON SCHEMA public FROM PUBLIC, iam_user;
GRANT USAGE ON SCHEMA public TO iam_user;
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM PUBLIC, iam_user;
REVOKE ALL ON ALL SEQUENCES IN SCHEMA public FROM PUBLIC, iam_user;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO iam_user;
GRANT INSERT, UPDATE ON public.users, public.resources, public.access_requests TO iam_user;
GRANT INSERT ON public.roles, public.access_grants, public.audit_logs TO iam_user;
GRANT INSERT, DELETE ON public.user_roles TO iam_user;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO iam_user;
-- Nema UPDATE, DELETE, TRUNCATE ili vlasništva nad audit_logs; nema CREATE na public.
-- Buduće migracije izvršava administrator; podrazumevane privilegije nisu otvorene aplikaciji.
ALTER DEFAULT PRIVILEGES FOR ROLE iam_owner IN SCHEMA public REVOKE ALL ON TABLES FROM PUBLIC, iam_user;
ALTER DEFAULT PRIVILEGES FOR ROLE iam_owner IN SCHEMA public REVOKE ALL ON SEQUENCES FROM PUBLIC, iam_user;
COMMIT;
