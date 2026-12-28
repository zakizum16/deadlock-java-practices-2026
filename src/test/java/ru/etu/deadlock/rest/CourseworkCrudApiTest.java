package ru.etu.deadlock.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never",
        "spring.flyway.enabled=false"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser(username = "coursework-test-admin", roles = "ADMIN")
class CourseworkCrudApiTest {
    @Autowired
    MockMvc api;
    @Autowired
    ObjectMapper json;

    private String save(String table, Object values) throws Exception {
        return api.perform(post("/api/" + table).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(values)))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void allNineResourcesSupportCreateListGetReplaceAndDelete() throws Exception {
        var inputs = new LinkedHashMap<String, Map<String, Object>>();
        inputs.put("heroes", Map.of("heroId", 811, "name", "Hero", "className", "heroclass"));
        inputs.put("players", Map.of("accountId", 812, "name", "Player"));
        inputs.put("items", Map.of("itemId", 813, "name", "Item", "className", "itm", "cost", 100));
        inputs.put("matches", Map.of("matchId", 814, "startedAt", "2026-02-01T00:00:00Z",
                "durationS", 500, "winningTeam", 1, "gameMode", 1, "matchMode", 1));
        inputs.put("abilities", Map.of("abilityId", 815, "heroId", 811, "name", "Ability", "className", "abl"));
        var keys = new LinkedHashMap<String, String>();
        keys.put("heroes", "811");
        keys.put("players", "812");
        keys.put("items", "813");
        keys.put("matches", "814");
        keys.put("abilities", "815");
        for (var entry : inputs.entrySet()) save(entry.getKey(), entry.getValue());

        Map<String, Object> part = Map.of("matchId", 814, "accountId", 812, "heroId", 811, "playerSlot", 0,
                "team", 1, "kills", 3, "deaths", 0, "assists", 1, "netWorth", 100, "level", 1);
        long pid = json.readTree(save("match-players", part)).get("participantId").asLong();
        inputs.put("match-players", part);
        keys.put("match-players", String.valueOf(pid));
        inputs.put("item-purchases", Map.of("participantId", pid, "eventNo", 1, "itemId", 813, "gameTimeS", 42, "flags", 0));
        inputs.put("ability-upgrades", Map.of("participantId", pid, "eventNo", 2, "abilityId", 815,
                "gameTimeS", 3, "upgradeInfo", 1));
        inputs.put("player-snapshots", Map.of("participantId", pid, "timeStampS", 0, "kills", 0,
                "deaths", 0, "assists", 0, "netWorth", 0));
        for (String t : new String[]{"item-purchases", "ability-upgrades", "player-snapshots"}) save(t, inputs.get(t));
        keys.put("item-purchases", pid + ":1");
        keys.put("ability-upgrades", pid + ":2");
        keys.put("player-snapshots", pid + ":0");

        var changes = Map.of(
                "heroes", Map.of("name", "New Hero"),
                "players", Map.of("name", "New Player"),
                "items", Map.of("cost", 350),
                "matches", Map.of("durationS", 555),
                "abilities", Map.of("name", "New Ability"),
                "match-players", Map.of("kills", 6),
                "item-purchases", Map.of("flags", 1),
                "ability-upgrades", Map.of("upgradeInfo", 2),
                "player-snapshots", Map.of("netWorth", 30));
        for (var entry : inputs.entrySet()) {
            String url = "/api/" + entry.getKey();
            String key = keys.get(entry.getKey());
            api.perform(get(url).param("size", "1")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(1));
            api.perform(get(url + "/" + key)).andExpect(status().isOk());
            var change = changes.get(entry.getKey()).entrySet().iterator().next();
            var updated = new LinkedHashMap<>(entry.getValue());
            updated.put(change.getKey(), change.getValue());
            api.perform(put(url + "/" + key).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsBytes(updated))).andExpect(status().isOk());
            api.perform(get(url + "/" + key)).andExpect(status().isOk())
                    .andExpect(jsonPath("$." + change.getKey()).value(change.getValue()));
        }
        api.perform(get("/api/heroes/search").param("name", "eR")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].heroId").value(811));
        api.perform(get("/api/heroes/search").param("name", "unmatched")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        api.perform(get("/api/match-players/by-match/814")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].accountId").value(812));
        api.perform(get("/api/stats/overview")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mostPlayedHeroes[0].heroId").value(811))
                .andExpect(jsonPath("$.mostPlayedHeroes[0].victories").value(1));
        api.perform(get("/api/stats/matches/814")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].player").value("New Player"))
                .andExpect(jsonPath("$[0].hero").value("New Hero"))
                .andExpect(jsonPath("$[0].kills").value(6));
        api.perform(get("/api/stats/participants/" + pid + "/events")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("upgrade"))
                .andExpect(jsonPath("$[1].name").value("Item"))
                .andExpect(jsonPath("$[1].seconds").value(42));
        // Delete children first to satisfy foreign keys.
        for (String table : new String[]{"player-snapshots", "ability-upgrades", "item-purchases", "match-players",
                "abilities", "matches", "items", "players", "heroes"}) {
            String url = "/api/" + table + "/" + keys.get(table);
            api.perform(delete(url).with(csrf())).andExpect(status().isNoContent());
            api.perform(get(url)).andExpect(status().isNotFound());
        }
    }

    @Test
    void rejectsOffsetsTooLargeForJpa() throws Exception {
        for (String url : new String[]{"/api/heroes", "/api/heroes/search", "/api/match-players/by-match/1"}) {
            api.perform(get(url).param("page", "2147483647").param("name", "Hero"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void rejectsNegativePlayerSlotAndLevelOnBothWriteMethods() throws Exception {
        for (String field : new String[]{"playerSlot", "level"}) {
            var data = new LinkedHashMap<String, Integer>(Map.of("matchId", 1, "accountId", 2, "heroId", 3,
                    "playerSlot", 0, "team", 1, "kills", 0, "deaths", 0, "assists", 0, "netWorth", 0, "level", 1));
            data.put(field, -1);
            for (var request : java.util.List.of(post("/api/match-players"), put("/api/match-players/1"))) {
                api.perform(request.with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(data))).andExpect(status().isBadRequest());
            }
        }
    }

    @Test
    void enforcesValidationIdentifiersAndConflicts() throws Exception {
        api.perform(get("/api/heroes/not-a-number")).andExpect(status().isBadRequest());
        api.perform(get("/api/item-purchases/not-a-pair")).andExpect(status().isBadRequest());
        api.perform(get("/api/heroes").param("size", "500")).andExpect(status().isBadRequest());
        api.perform(post("/api/heroes").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest());
        var hero = Map.of("heroId", 990, "name", "Fixture", "className", "fixture");
        api.perform(post("/api/heroes").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(hero))).andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/heroes/990")));
        api.perform(post("/api/heroes").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(hero))).andExpect(status().isConflict());
        api.perform(put("/api/heroes/991").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(hero))).andExpect(status().isBadRequest());
    }
}
