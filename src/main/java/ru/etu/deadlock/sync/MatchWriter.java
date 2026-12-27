package ru.etu.deadlock.sync;

import com.fasterxml.jackson.databind.JsonNode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static ru.etu.deadlock.sync.JsonFields.*;

/**
 * One PostgreSQL transaction contains the match, twelve players and every relevant event.
 */
@Service
class MatchWriter {
    private final JdbcTemplate db;

    MatchWriter(JdbcTemplate db) {this.db = db;}

    void checkTarget() {
        String actual = db.queryForObject("SELECT current_database()", String.class);
        if (!Set.of("deadlock_coursework", "deadlock_coursework_test").contains(actual)) {
            throw new IllegalStateException("Import allowed only into a coursework copy, not " + actual);
        }
    }

    boolean exists(long id) {
        return Boolean.TRUE.equals(db.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM public.matches WHERE match_id=?)", Boolean.class, id));
    }

    /**
     * The PK is the final cross-process guard, even if a different importer checked simultaneously.
     */
    @Transactional
    public boolean insert(long id, JsonNode m, AssetCatalog assets) {
        checkTarget();
        validateHeader(id, m);
        int inserted = db.update("""
                        INSERT INTO public.matches (match_id,started_at,duration_s,winning_team,game_mode,
                            match_mode,game_mode_version,average_badge_team0,average_badge_team1)
                        VALUES (?,?,?,?,?,?,?,?,?) ON CONFLICT (match_id) DO NOTHING
                        """, id, Timestamp.from(Instant.ofEpochSecond(number(m, "start_time"))), small(m, "duration_s"),
                small(m, "winning_team"), small(m, "game_mode"), small(m, "match_mode"), optionalInt(m, "game_mode_version"),
                optionalInt(m, "average_badge_team0"), optionalInt(m, "average_badge_team1"));
        if (inserted == 0) return false;

        var seenHeroes = new HashSet<Integer>();
        var seenItems = new HashSet<Long>();
        var seenAbilities = new HashSet<Long>();
        for (JsonNode p : m.path("players")) {
            int heroId = small(p, "hero_id");
            JsonNode h = assets.hero(heroId);
            if (seenHeroes.add(heroId)) {
                db.update("""
                                INSERT INTO public.heroes(hero_id,name,class_name,hero_type,complexity,lore,isingame)
                                VALUES (?,?,?,?,?,?,true) ON CONFLICT(hero_id) DO NOTHING
                                """, heroId, word(h, "name"), word(h, "class_name"), h.path("hero_type").textValue(),
                        optionalInt(h, "complexity"), h.path("description").path("lore").textValue());
            }
            long account = number(p, "account_id");
            db.update("INSERT INTO public.players(account_id) VALUES (?) ON CONFLICT(account_id) DO NOTHING", account);
            Long participant = db.queryForObject("""
                            INSERT INTO public.match_players(match_id,account_id,hero_id,player_slot,team,assigned_lane,
                                kills,deaths,assists,net_worth,level,last_hits,denies)
                            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?) RETURNING participant_id
                            """, Long.class, id, account, heroId, small(p, "player_slot"), small(p, "team"), optionalInt(p, "assigned_lane"),
                    small(p, "kills"), small(p, "deaths"), small(p, "assists"), small(p, "net_worth"),
                    small(p, "level"), optionalInt(p, "last_hits"), optionalInt(p, "denies"));
            var buys = new ArrayList<Object[]>();
            var upgrades = new ArrayList<Object[]>();
            int n = 0;
            for (JsonNode event : array(p, "items")) {
                n++; // Original event index is shared by purchases and signature upgrades.
                long itemId = number(event, "item_id");
                JsonNode asset = assets.item(itemId);
                String kind = word(asset, "type");
                int time = small(event, "game_time_s");
                if (kind.equals("upgrade")) {
                    if (seenItems.add(itemId)) {
                        db.update("""
                                        INSERT INTO public.items(item_id,name,class_name,item_slot_type,item_tier,cost)
                                        VALUES(?,?,?,?,?,?) ON CONFLICT(item_id) DO NOTHING
                                        """, itemId, word(asset, "name"), word(asset, "class_name"), asset.path("item_slot_type").textValue(),
                                optionalInt(asset, "item_tier"), optionalInt(asset, "cost"));
                    }
                    Integer sold = optionalInt(event, "sold_time_s");
                    buys.add(new Object[]{participant, n, itemId, time, sold == null || sold == 0 ? null : sold,
                            small(event, "flags"), optionalLong(event, "upgrade_id")});
                } else if (kind.equals("ability")) {
                    // Ignore non-signature skills (passives etc.), exactly like the original curated dataset.
                    if (!assets.isSignature(heroId, asset)) continue;
                    if (seenAbilities.add(itemId)) {
                        db.update("""
                                INSERT INTO public.abilities(ability_id,hero_id,name,class_name)
                                VALUES(?,?,?,?) ON CONFLICT(ability_id) DO NOTHING
                                """, itemId, heroId, word(asset, "name"), word(asset, "class_name"));
                    }
                    upgrades.add(new Object[]{participant, n, itemId, time, number(event, "upgrade_info")});
                } else throw bad("unknown event type " + kind);
            }
            if (!buys.isEmpty()) db.batchUpdate("""
                    INSERT INTO public.item_purchases(participant_id,event_no,item_id,game_time_s,sold_time_s,flags,upgrade_id)
                    VALUES (?,?,?,?,?,?,?)
                    """, buys);
            if (!upgrades.isEmpty()) db.batchUpdate("""
                    INSERT INTO public.ability_upgrades(participant_id,event_no,ability_id,game_time_s,upgrade_info)
                    VALUES (?,?,?,?,?)
                    """, upgrades);
            var snapshots = new ArrayList<Object[]>();
            var times = new HashSet<Integer>();
            for (JsonNode stat : array(p, "stats")) {
                int t = small(stat, "time_stamp_s");
                if (!times.add(t)) throw bad("duplicate time_stamp_s");
                snapshots.add(new Object[]{participant, t, small(stat, "net_worth"), small(stat, "kills"), small(stat, "deaths"),
                        small(stat, "assists"), optionalInt(stat, "player_damage"), optionalInt(stat, "player_damage_taken"),
                        optionalInt(stat, "player_healing"), optionalInt(stat, "level")});
            }
            db.batchUpdate("""
                    INSERT INTO public.player_snapshots(participant_id,time_stamp_s,net_worth,kills,deaths,assists,
                        player_damage,player_damage_taken,player_healing,level) VALUES (?,?,?,?,?,?,?,?,?,?)
                    """, snapshots);
        }
        return true;
    }

    static void validateHeader(long id, JsonNode m) {
        if (id <= 0 || number(m, "match_id") != id || number(m, "start_time") <= 0
                || small(m, "duration_s") <= 0 || small(m, "game_mode") != 1 || small(m, "match_mode") != 1
                || !Set.of(0, 1).contains(small(m, "winning_team"))) throw bad("match header or mode");
        JsonNode players = array(m, "players");
        if (players.size() != 12) throw bad("expected twelve participants");
        var accounts = new HashSet<Long>();
        var slots = new HashSet<Integer>();
        int team0 = 0;
        for (JsonNode p : players) {
            long account = number(p, "account_id");
            int slot = small(p, "player_slot");
            int team = small(p, "team");
            if (account <= 0 || slot < 0 || !accounts.add(account) || !slots.add(slot)
                    || (team != 0 && team != 1)) throw bad("participant identity/team");
            if (team == 0) team0++;
        }
        if (team0 != 6) throw bad("expected 6 vs 6");
    }
}
