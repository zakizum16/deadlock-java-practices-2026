-- Coursework schema adapted from Roman's original DDL; do not run on the original database.
DO $guard$ BEGIN
 IF current_database() NOT IN ('deadlock_coursework','deadlock_coursework_test') THEN RAISE EXCEPTION 'Choose an isolated coursework database'; END IF;
END $guard$;

BEGIN;

CREATE OR REPLACE FUNCTION public.check_purchase_match_time()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    match_duration integer;
BEGIN
    SELECT m.duration_s INTO match_duration
    FROM public.match_players AS p
    JOIN public.matches AS m ON m.match_id = p.match_id
    WHERE p.participant_id = NEW.participant_id
    FOR SHARE OF p, m;

    IF NEW.game_time_s > match_duration OR NEW.sold_time_s > match_duration THEN
        RAISE EXCEPTION 'Item event occurs after match end (% seconds)', match_duration
            USING ERRCODE = '23514';
    END IF;

    RETURN NEW;
END;
$$;

CREATE OR REPLACE TRIGGER trg_purchase_match_time
BEFORE INSERT OR UPDATE OF participant_id, game_time_s, sold_time_s
ON public.item_purchases
FOR EACH ROW
EXECUTE FUNCTION public.check_purchase_match_time();

-- Recheck existing purchases when their parent is changed.
CREATE OR REPLACE FUNCTION public.check_match_duration()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.duration_s < OLD.duration_s AND EXISTS (
        SELECT 1 FROM public.match_players p
        JOIN public.item_purchases i USING (participant_id)
        WHERE p.match_id = NEW.match_id
          AND greatest(i.game_time_s, i.sold_time_s) > NEW.duration_s
    ) THEN
        RAISE EXCEPTION 'Existing purchase exceeds new duration' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;

CREATE OR REPLACE TRIGGER trg_match_duration
BEFORE UPDATE OF duration_s ON public.matches
FOR EACH ROW EXECUTE FUNCTION public.check_match_duration();

CREATE OR REPLACE FUNCTION public.check_participant_links()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    duration integer;
BEGIN
    IF NEW.match_id <> OLD.match_id THEN
        SELECT duration_s INTO duration FROM public.matches
        WHERE match_id = NEW.match_id FOR SHARE;
        IF EXISTS (
            SELECT 1 FROM public.item_purchases
            WHERE participant_id = NEW.participant_id AND greatest(game_time_s, sold_time_s) > duration
        ) THEN
            RAISE EXCEPTION 'Purchase exceeds destination match duration' USING ERRCODE = '23514';
        END IF;
    END IF;
    IF NEW.hero_id <> OLD.hero_id AND EXISTS (
        SELECT 1 FROM public.ability_upgrades u
        JOIN public.abilities a USING (ability_id)
        WHERE u.participant_id = NEW.participant_id AND a.hero_id <> NEW.hero_id
    ) THEN
        RAISE EXCEPTION 'Participant has upgrades for another hero' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;

CREATE OR REPLACE TRIGGER trg_participant_links
BEFORE UPDATE OF match_id, hero_id ON public.match_players
FOR EACH ROW EXECUTE FUNCTION public.check_participant_links();

CREATE OR REPLACE FUNCTION public.check_upgrade_hero()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    owner_id integer;
    selected_id integer;
BEGIN
    SELECT hero_id INTO owner_id FROM public.abilities WHERE ability_id = NEW.ability_id FOR SHARE;
    SELECT hero_id INTO selected_id FROM public.match_players
    WHERE participant_id = NEW.participant_id FOR SHARE;
    IF owner_id <> selected_id THEN
        RAISE EXCEPTION 'Ability belongs to another hero' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;

CREATE OR REPLACE TRIGGER trg_upgrade_hero
BEFORE INSERT OR UPDATE OF ability_id, participant_id ON public.ability_upgrades
FOR EACH ROW EXECUTE FUNCTION public.check_upgrade_hero();

CREATE OR REPLACE FUNCTION public.check_ability_owner()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.hero_id <> OLD.hero_id AND EXISTS (
        SELECT 1 FROM public.ability_upgrades u
        JOIN public.match_players p USING (participant_id)
        WHERE u.ability_id = NEW.ability_id AND p.hero_id <> NEW.hero_id
    ) THEN
        RAISE EXCEPTION 'Ability already used by another hero' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;

CREATE OR REPLACE TRIGGER trg_ability_owner
BEFORE UPDATE OF hero_id ON public.abilities
FOR EACH ROW EXECUTE FUNCTION public.check_ability_owner();

-- Also applies to databases restored from the original coursework snapshot.
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'public.match_players'::regclass
                   AND conname = 'valid_slot_and_level') THEN
        ALTER TABLE public.match_players ADD CONSTRAINT valid_slot_and_level
            CHECK (player_slot >= 0 AND level >= 0) NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'public.player_snapshots'::regclass
                   AND conname = 'valid_snapshot_level') THEN
        ALTER TABLE public.player_snapshots ADD CONSTRAINT valid_snapshot_level
            CHECK (level >= 0) NOT VALID;
    END IF;
END $$;
COMMIT;
