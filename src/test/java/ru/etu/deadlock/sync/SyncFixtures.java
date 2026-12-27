package ru.etu.deadlock.sync;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Synthetic values are for repeatable tests, never a fallback for production data.
 */
final class SyncFixtures {
    static final ObjectMapper JSON = new ObjectMapper();
    static final long MATCH = 784501001L;
    static final int HERO = 778901;
    static final long ITEM = 4100012100L, ABILITY = 4100012101L;

    private SyncFixtures() {}

    static ObjectNode match(long id) {
        ObjectNode match = JSON.createObjectNode().put("match_id", id).put("start_time", 1712000000)
                .put("duration_s", 1200).put("game_mode", 1).put("match_mode", 1).put("winning_team", 0)
                .put("game_mode_version", 2);
        var players = match.putArray("players");
        for (int i = 0; i < 12; i++) {
            var player = players.addObject().put("account_id", 810000000L + i).put("hero_id", HERO).put("player_slot", i)
                    .put("team", i / 6).put("kills", 2).put("deaths", 1).put("assists", 3).put("net_worth", 4000).put("level", 4);
            var events = player.putArray("items");
            events.addObject().put("item_id", ITEM).put("game_time_s", 30).put("sold_time_s", 0).put("flags", 0);
            events.addObject().put("item_id", ABILITY).put("game_time_s", 35).put("upgrade_info", 65536);
            player.putArray("stats").addObject().put("time_stamp_s", 180).put("net_worth", 750)
                    .put("kills", 0).put("deaths", 0).put("assists", 0);
        }
        return match;
    }

    static AssetCatalog catalog() {
        var heroes = JSON.createArrayNode();
        var hero = heroes.addObject().put("id", HERO).put("class_name", "hero_test").put("name", "Fixture Hero")
                .put("player_selectable", true).put("disabled", false);
        hero.putObject("items").put("signature1", "ability_test");
        var items = JSON.createArrayNode();
        items.addObject().put("id", ITEM).put("name", "Fixture Item").put("class_name", "upgrade_test")
                .put("type", "upgrade").put("item_tier", 1).put("cost", 800);
        items.addObject().put("id", ABILITY).put("name", "Fixture Ability").put("class_name", "ability_test").put("type", "ability");
        return AssetCatalog.parse(heroes, items);
    }
}
