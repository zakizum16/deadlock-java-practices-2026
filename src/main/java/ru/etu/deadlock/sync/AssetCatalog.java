package ru.etu.deadlock.sync;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import static ru.etu.deadlock.sync.JsonFields.*;

/**
 * Maps the API asset IDs to source entities without guessing names or foreign keys.
 */
record AssetCatalog(Map<Integer, JsonNode> heroes, Map<Long, JsonNode> items,
                    Map<Integer, java.util.Set<String>> signatureClasses) {
    static AssetCatalog parse(JsonNode heroList, JsonNode itemList) {
        if (!heroList.isArray() || heroList.isEmpty() || !itemList.isArray() || itemList.isEmpty()) {
            throw bad("assets");
        }
        var heroes = new HashMap<Integer, JsonNode>();
        var items = new HashMap<Long, JsonNode>();
        var signatures = new HashMap<Integer, java.util.Set<String>>();
        for (JsonNode h : heroList) {
            var id = small(h, "id");
            if (heroes.put(id, h) != null) throw bad("duplicate hero");
            var classes = new java.util.HashSet<String>();
            for (int i = 1; i <= 4; i++) {
                var value = h.path("items").path("signature" + i).textValue();
                if (value != null && !value.isBlank()) classes.add(value);
            }
            signatures.put(id, java.util.Set.copyOf(classes));
        }
        for (JsonNode it : itemList) {
            long id = number(it, "id");
            if (items.put(id, it) != null) throw bad("duplicate item");
        }
        return new AssetCatalog(Map.copyOf(heroes), Map.copyOf(items), Map.copyOf(signatures));
    }

    JsonNode hero(int id) {
        JsonNode h = heroes.get(id);
        if (h == null || !h.path("player_selectable").asBoolean() || h.path("disabled").asBoolean())
            throw bad("unknown or non-playable hero " + id);
        return h;
    }

    JsonNode item(long id) {
        var item = items.get(id);
        if (item == null) throw bad("unknown item " + id);
        return item;
    }

    boolean isSignature(int hero, JsonNode ability) {
        return signatureClasses.getOrDefault(hero, java.util.Set.of()).contains(word(ability, "class_name"));
    }
}
