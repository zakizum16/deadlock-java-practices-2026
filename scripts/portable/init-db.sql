\set ON_ERROR_STOP on
-- Run automatically only on first initialization of an empty portable cluster.
DO $guard$
BEGIN
 IF current_database() <> 'deadlock_coursework' THEN RAISE EXCEPTION 'Choose the fresh deadlock_coursework database'; END IF;
 IF EXISTS (SELECT 1 FROM pg_class WHERE relnamespace='public'::regnamespace AND relkind IN ('r','p','v','S','m','f')) THEN RAISE EXCEPTION 'Expected an empty public schema'; END IF;
END $guard$;
\getenv app_password COURSEWORK_APP_PASSWORD
SELECT length(:'app_password') >= 16 AS pw_ok \gset
\if :pw_ok
\else
  \echo 'Use a distinct runtime password of at least 16 characters.'
  DO $$ BEGIN RAISE EXCEPTION 'Runtime password too short'; END $$;
\endif
CREATE ROLE coursework_app LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION PASSWORD :'app_password';
\unset app_password
\getenv ddl_dir COURSEWORK_DDL_DIR
\set f1 :ddl_dir '/01_schema.sql'
\set f2 :ddl_dir '/03_views.sql'
\set f3 :ddl_dir '/04_inventory.sql'
\set f4 :ddl_dir '/05_trigger.sql'
\set f5 :ddl_dir '/10_web_accounts.sql'
\i :f1
\i :f2
\i :f3
\i :f4
\i :f5
REVOKE ALL ON DATABASE deadlock_coursework FROM PUBLIC;
GRANT CONNECT ON DATABASE deadlock_coursework TO coursework_app;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO coursework_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.heroes, public.players, public.matches, public.items, public.abilities,
    public.match_players, public.item_purchases, public.ability_upgrades, public.player_snapshots TO coursework_app;
GRANT SELECT ON public.v_hero_match_stats, public.v_purchase_details TO coursework_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO coursework_app;
GRANT SELECT, INSERT, DELETE, UPDATE (password_hash, session_version) ON public.web_accounts TO coursework_app;
