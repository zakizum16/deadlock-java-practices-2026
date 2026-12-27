-- Coursework schema adapted from Roman's original DDL; do not run on the original database.
DO $guard$ BEGIN
 IF current_database() NOT IN ('deadlock_coursework','deadlock_coursework_test') THEN RAISE EXCEPTION 'Choose an isolated coursework database'; END IF;
END $guard$;

-- Run in the empty database selected for the project.
BEGIN;

CREATE TABLE public.heroes (
    hero_id integer PRIMARY KEY,
    name text NOT NULL,
    class_name text NOT NULL,
    hero_type text,
    complexity smallint,
    lore text,
    isingame boolean
);

CREATE TABLE public.players (
    account_id bigint PRIMARY KEY,
    name text
);

CREATE TABLE public.matches (
    match_id bigint PRIMARY KEY,
    started_at timestamptz NOT NULL,
    duration_s integer NOT NULL CHECK (duration_s > 0),
    winning_team smallint NOT NULL CHECK (winning_team IN (0, 1)),
    game_mode integer NOT NULL,
    match_mode integer NOT NULL,
    game_mode_version integer,
    average_badge_team0 smallint,
    average_badge_team1 smallint
);

CREATE TABLE public.items (
    item_id bigint PRIMARY KEY,
    name text NOT NULL,
    class_name text NOT NULL,
    item_slot_type text,
    item_tier smallint,
    cost integer CHECK (cost >= 0)
);

CREATE TABLE public.abilities (
    ability_id bigint PRIMARY KEY,
    hero_id integer NOT NULL REFERENCES public.heroes (hero_id),
    name text NOT NULL,
    class_name text NOT NULL
);

CREATE TABLE public.match_players (
    participant_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    match_id bigint NOT NULL REFERENCES public.matches (match_id),
    account_id bigint NOT NULL REFERENCES public.players (account_id),
    hero_id integer NOT NULL REFERENCES public.heroes (hero_id),
    player_slot smallint NOT NULL,
    team smallint NOT NULL CHECK (team IN (0, 1)),
    assigned_lane smallint,
    kills integer NOT NULL CHECK (kills >= 0),
    deaths integer NOT NULL CHECK (deaths >= 0),
    assists integer NOT NULL CHECK (assists >= 0),
    net_worth integer NOT NULL CHECK (net_worth >= 0),
    level smallint NOT NULL,
    last_hits integer CHECK (last_hits >= 0),
    denies integer CHECK (denies >= 0),
    UNIQUE (match_id, player_slot),
    UNIQUE (match_id, account_id)
);

CREATE TABLE public.item_purchases (
    participant_id bigint NOT NULL REFERENCES public.match_players (participant_id),
    event_no integer NOT NULL CHECK (event_no > 0),
    item_id bigint NOT NULL REFERENCES public.items (item_id),
    game_time_s integer NOT NULL,
    sold_time_s integer CHECK (sold_time_s >= game_time_s),
    flags integer NOT NULL,
    upgrade_id bigint,
    PRIMARY KEY (participant_id, event_no)
);

CREATE TABLE public.ability_upgrades (
    participant_id bigint NOT NULL REFERENCES public.match_players (participant_id),
    event_no integer NOT NULL CHECK (event_no > 0),
    ability_id bigint NOT NULL REFERENCES public.abilities (ability_id),
    game_time_s integer NOT NULL,
    upgrade_info bigint NOT NULL,
    PRIMARY KEY (participant_id, event_no)
);

CREATE TABLE public.player_snapshots (
    participant_id bigint NOT NULL REFERENCES public.match_players (participant_id),
    time_stamp_s integer NOT NULL CHECK (time_stamp_s >= 0),
    net_worth integer NOT NULL CHECK (net_worth >= 0),
    kills integer NOT NULL CHECK (kills >= 0),
    deaths integer NOT NULL CHECK (deaths >= 0),
    assists integer NOT NULL CHECK (assists >= 0),
    player_damage integer,
    player_damage_taken integer,
    player_healing integer,
    level smallint,
    PRIMARY KEY (participant_id, time_stamp_s)
);

COMMIT;
