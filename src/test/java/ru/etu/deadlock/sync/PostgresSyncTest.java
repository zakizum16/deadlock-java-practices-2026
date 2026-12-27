package ru.etu.deadlock.sync;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static ru.etu.deadlock.sync.SyncFixtures.*;

/**
 * Actual PostgreSQL, including its identity columns, trigger and constraints, not an H2 emulation.
 */
@EnabledIfEnvironmentVariable(named = "DEADLOCK_SYNC_PG_TEST", matches = "true")
class PostgresSyncTest {
    private static final List<String> TABLES = List.of("matches", "heroes", "players", "items", "abilities", "match_players",
            "item_purchases", "ability_upgrades", "player_snapshots");

    @TestConfiguration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class Config {
        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(
                    System.getenv().getOrDefault("DEADLOCK_SYNC_TEST_URL", "jdbc:postgresql://127.0.0.1:5432/deadlock_coursework_test"),
                    System.getenv().getOrDefault("DEADLOCK_SYNC_TEST_USER", "coursework_app"),
                    System.getenv("DEADLOCK_SYNC_TEST_PASSWORD"));
        }

        @Bean
        JdbcTemplate template(DataSource ds) {return new JdbcTemplate(ds);}

        @Bean
        MatchWriter writer(JdbcTemplate jdbc) {return new MatchWriter(jdbc);}

        @Bean
        DataSourceTransactionManager transactionManager(DataSource ds) {return new DataSourceTransactionManager(ds);}
    }

    private static List<Long> counts(JdbcTemplate db) {
        return TABLES.stream().map(t -> db.queryForObject("select count(*) from public." + t, Long.class)).toList();
    }

    @Test
    void rejectsConflictsOnBothSidesOfEachRelationship() {
        try (var ctx = new AnnotationConfigApplicationContext(Config.class)) {
            var db = ctx.getBean(JdbcTemplate.class);
            assertEquals("deadlock_coursework_test", db.queryForObject("select current_database()", String.class));
            var tx = new TransactionTemplate(ctx.getBean(DataSourceTransactionManager.class));
            tx.executeWithoutResult(status -> {
                status.setRollbackOnly();
                assertTrue(ctx.getBean(MatchWriter.class).insert(MATCH, match(MATCH), catalog()));
                long pid = db.queryForObject("select min(participant_id) from match_players where match_id=?",
                        Long.class, MATCH);
                db.update("insert into heroes(hero_id, name, class_name) values (778902, 'Other', 'other')");
                db.update("insert into abilities(ability_id, hero_id, name, class_name) values (9,778902,'B','b')");
                db.update("insert into matches(match_id,started_at,duration_s,winning_team,game_mode,match_mode) "
                        + "values (9, now(), 10, 0, 1, 1)");
                db.update("update item_purchases set sold_time_s=40 where participant_id=?", pid);
                for (String sql : List.of(
                        "update matches set duration_s=39 where match_id=" + MATCH,
                        "update match_players set match_id=9 where participant_id=" + pid,
                        "update match_players set player_slot=-1 where participant_id=" + pid,
                        "update match_players set level=-1 where participant_id=" + pid,
                        "update match_players set hero_id=778902 where participant_id=" + pid,
                        "update abilities set hero_id=778902 where ability_id=" + ABILITY,
                        "update ability_upgrades set ability_id=9 where participant_id=" + pid,
                        "insert into ability_upgrades values (" + pid + ",77,9,10,1)")) {
                    Object point = status.createSavepoint();
                    var failure = assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                            () -> db.update(sql), sql);
                    assertEquals("23514", ((java.sql.SQLException) failure.getMostSpecificCause()).getSQLState(), sql);
                    status.rollbackToSavepoint(point);
                    status.releaseSavepoint(point);
                }
                assertEquals(1, db.update("update matches set duration_s=40 where match_id=?", MATCH));
            });
        }
    }

    @Test
    void lateBadEventRollsBackAllNineTablesAndCompleteImportIsIdempotent() {
        try (var ctx = new AnnotationConfigApplicationContext(Config.class)) {
            var db = ctx.getBean(JdbcTemplate.class);
            assertEquals("deadlock_coursework_test", db.queryForObject("select current_database()", String.class));
            var writer = ctx.getBean(MatchWriter.class);
            var before = counts(db);
            assertFalse(writer.exists(MATCH), "This isolated test database already has the fixture ID");
            var invalid = match(MATCH);
            ((ObjectNode) invalid.path("players").get(11).path("items").get(1)).put("item_id", 23L);
            assertThrows(IllegalArgumentException.class, () -> writer.insert(MATCH, invalid, catalog()));
            assertEquals(before, counts(db), "A failed match must leave zero partial rows");
            var tx = new TransactionTemplate(ctx.getBean(DataSourceTransactionManager.class));
            tx.executeWithoutResult(status -> {
                assertTrue(writer.insert(MATCH, match(MATCH), catalog()));
                var filled = counts(db);
                assertEquals(1, filled.get(0) - before.get(0));
                assertEquals(12, filled.get(5) - before.get(5));
                for (int i = 6; i < 9; i++) assertEquals(12, filled.get(i) - before.get(i));
                assertFalse(writer.insert(MATCH, match(MATCH), catalog()));
                assertEquals(filled, counts(db));
                status.setRollbackOnly(); // User data never accumulates synthetic test rows.
            });
            assertEquals(before, counts(db));
        }
    }
}
