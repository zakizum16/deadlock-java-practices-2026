-- Optional, entirely invented demonstration fixture. NEVER mix with the real local snapshot.
BEGIN;
DO $guard$
BEGIN
 IF current_database() NOT IN ('deadlock_coursework','deadlock_coursework_test') THEN RAISE EXCEPTION 'Unexpected database'; END IF;
 IF EXISTS (SELECT 1 FROM public.matches LIMIT 1) OR EXISTS (SELECT 1 FROM public.players LIMIT 1)
 OR EXISTS (SELECT 1 FROM public.heroes LIMIT 1) OR EXISTS (SELECT 1 FROM public.items LIMIT 1)
 OR EXISTS (SELECT 1 FROM public.abilities LIMIT 1) THEN RAISE EXCEPTION 'Demo seed requires empty domain tables'; END IF;
END $guard$;
INSERT INTO public.heroes(hero_id,name,class_name,hero_type,complexity,isingame)
SELECT 2000000000+n,'DEMO Hero '||n,'demo_hero_'||n,'demo',1,true FROM generate_series(1,12) AS n;
INSERT INTO public.players(account_id,name) SELECT 900000000000000+n,'DEMO Player '||n FROM generate_series(1,12) AS n;
INSERT INTO public.items(item_id,name,class_name,item_slot_type,item_tier,cost) VALUES(800000000000001,'DEMO Item','demo_item','demo',1,500);
INSERT INTO public.abilities(ability_id,hero_id,name,class_name) SELECT 700000000000000+n,2000000000+n,'DEMO Ability '||n,'demo_ability_'||n FROM generate_series(1,12) AS n;
INSERT INTO public.matches(match_id,started_at,duration_s,winning_team,game_mode,match_mode) VALUES (600000000000001,'2000-01-01T00:00:00Z',600,0,1,1);
INSERT INTO public.match_players(match_id,account_id,hero_id,player_slot,team,kills,deaths,assists,net_worth,level)
SELECT 600000000000001,900000000000000+n,2000000000+n,n-1,(n-1)/6,n%3,(n+1)%3,2,900+n*100,3 FROM generate_series(1,12) AS n;
INSERT INTO public.item_purchases(participant_id,event_no,item_id,game_time_s,flags)
SELECT participant_id,1,800000000000001,90,0 FROM public.match_players WHERE match_id=600000000000001;
INSERT INTO public.ability_upgrades(participant_id,event_no,ability_id,game_time_s,upgrade_info)
SELECT participant_id,2,700000000000001+player_slot,75,1 FROM public.match_players WHERE match_id=600000000000001;
INSERT INTO public.player_snapshots(participant_id,time_stamp_s,net_worth,kills,deaths,assists,level)
SELECT participant_id,300,net_worth,kills,deaths,assists,level FROM public.match_players WHERE match_id=600000000000001;
COMMIT;
