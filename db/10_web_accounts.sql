-- App login is separate from Deadlock game player IDs. No demo passwords in SQL.
DO $$ BEGIN
    IF current_database() NOT IN ('deadlock_coursework','deadlock_coursework_test') THEN
        RAISE EXCEPTION 'Refusing a non-coursework database';
    END IF;
END $$;
CREATE TABLE IF NOT EXISTS public.web_accounts (
    email varchar(254) PRIMARY KEY,
    password_hash varchar(100) NOT NULL,
    app_role varchar(12) NOT NULL CHECK (app_role IN ('ADMIN','USER'))
);
ALTER TABLE public.web_accounts ADD COLUMN IF NOT EXISTS session_version uuid NOT NULL DEFAULT gen_random_uuid();
