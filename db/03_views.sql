-- Coursework schema adapted from Roman's original DDL; do not run on the original database.
DO $guard$ BEGIN
 IF current_database() NOT IN ('deadlock_coursework','deadlock_coursework_test') THEN RAISE EXCEPTION 'Choose an isolated coursework database'; END IF;
END $guard$;

-- Run against the deadlock connection.
BEGIN;

CREATE OR REPLACE VIEW public.v_purchase_details AS
SELECT p.match_id,
       p.participant_id,
       p.account_id,
       h.name AS hero_name,
       e.event_no,
       i.item_id,
       i.name AS item_name,
       e.game_time_s AS purchase_time_s,
       e.sold_time_s AS removed_time_s
FROM public.item_purchases AS e
JOIN public.match_players AS p ON p.participant_id = e.participant_id
JOIN public.heroes AS h ON h.hero_id = p.hero_id
JOIN public.items AS i ON i.item_id = e.item_id;

CREATE OR REPLACE VIEW public.v_hero_match_stats AS
SELECT h.hero_id,
       h.name AS hero_name,
       count(*) AS appearances,
       count(*) FILTER (WHERE p.team = m.winning_team) AS wins,
       round(100.0 * count(*) FILTER (WHERE p.team = m.winning_team) / count(*), 2)
           AS win_rate_pct,
       round(avg(p.kills), 2) AS avg_kills,
       round(avg(p.deaths), 2) AS avg_deaths,
       round(avg(p.assists), 2) AS avg_assists
FROM public.match_players AS p
JOIN public.matches AS m ON m.match_id = p.match_id
JOIN public.heroes AS h ON h.hero_id = p.hero_id
GROUP BY h.hero_id, h.name;

COMMIT;
