package ru.etu.deadlock.sync;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static ru.etu.deadlock.sync.SyncFixtures.*;

class SyncTest {
    @Test
    void idsPreserveFeedOrderAndExcludeDuplicates() throws Exception {
        assertEquals(List.of(23L, 17L), DeadlockFeed.matchIds(JSON.readTree("[{\"match_id\":23},{\"match_id\":17},{\"match_id\":23}]")));
    }

    @Test
    void doesNotCoerceUnexpectedPayloadToZero() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> DeadlockFeed.matchIds(JSON.readTree("[{\"match_id\":\"23\"}]")));
    }

    @Test
    void correctTeamSizesAndDistinctIdsAreMandatory() {
        var m = match(MATCH);
        MatchWriter.validateHeader(MATCH, m);
        ((ObjectNode) m.path("players").get(11)).put("account_id", 810000000);
        assertThrows(IllegalArgumentException.class, () -> MatchWriter.validateHeader(MATCH, m));
        var n = match(MATCH);
        ((ObjectNode) n.path("players").get(11)).put("team", 0);
        assertThrows(IllegalArgumentException.class, () -> MatchWriter.validateHeader(MATCH, n));
    }

    @Test
    void worksWithNewPatchVersionButRejectsNonstandardMode() {
        var m = match(MATCH).put("game_mode_version", 8);
        assertDoesNotThrow(() -> MatchWriter.validateHeader(MATCH, m));
        m.put("game_mode", 3);
        assertThrows(IllegalArgumentException.class, () -> MatchWriter.validateHeader(MATCH, m));
    }

    @Test
    void originalDatabaseRejectedBeforeLookingAtApi() {
        var db = mock(JdbcTemplate.class);
        when(db.queryForObject("SELECT current_database()", String.class)).thenReturn("deadlock");
        var feed = mock(MatchFeed.class);
        var importer = new MatchImporter(feed, new MatchWriter(db), 1);
        assertThrows(IllegalStateException.class, importer::run);
        verifyNoInteractions(feed);
    }

    @Test
    void neverFetchesMetadataForExistingMatch() throws Exception {
        var feed = mock(MatchFeed.class);
        var writer = mock(MatchWriter.class);
        when(feed.recent()).thenReturn(List.of(MATCH));
        when(writer.exists(MATCH)).thenReturn(true);
        var r = new MatchImporter(feed, writer, 1).run();
        assertEquals(1, r.existing());
        assertEquals(0, r.inserted());
        verify(feed, never()).metadata(anyLong());
        verify(feed, never()).catalog();
    }

    @Test
    void rejectsBadRecordAndStillInsertsNextEligibleMatch() throws Exception {
        var feed = mock(MatchFeed.class);
        var writer = mock(MatchWriter.class);
        var good = match(MATCH + 1);
        var assets = catalog();
        when(feed.recent()).thenReturn(List.of(MATCH, MATCH + 1, MATCH + 2));
        when(feed.metadata(MATCH)).thenReturn(match(MATCH).put("duration_s", 0));
        when(feed.metadata(MATCH + 1)).thenReturn(good);
        when(feed.catalog()).thenReturn(assets);
        when(writer.insert(MATCH + 1, good, assets)).thenReturn(true);
        var r = new MatchImporter(feed, writer, 1).run();
        assertEquals(1, r.rejected());
        assertEquals(1, r.inserted());
        verify(feed, never()).metadata(MATCH + 2);
    }

    @Test
    void failedProviderDoesNotLeaveImporterBusy() throws Exception {
        var feed = mock(MatchFeed.class);
        when(feed.recent()).thenThrow(new IOException("unavailable")).thenReturn(List.of());
        var importer = new MatchImporter(feed, mock(MatchWriter.class), 1);
        assertThrows(IOException.class, importer::run);
        assertFalse(importer.run().busy());
    }

    @Test
    void twoTicksCannotOverlapInOneProcess() throws Exception {
        var feed = mock(MatchFeed.class);
        var start = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        when(feed.recent()).thenAnswer(call -> {
            start.countDown();
            release.await(5, TimeUnit.SECONDS);
            return List.of();
        });
        var importer = new MatchImporter(feed, mock(MatchWriter.class), 1);
        var pool = Executors.newSingleThreadExecutor();
        try {
            var first = pool.submit(importer::run);
            assertTrue(start.await(5, TimeUnit.SECONDS));
            assertTrue(importer.run().busy());
            release.countDown();
            assertFalse(first.get(5, TimeUnit.SECONDS).busy());
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void doesNotSpendMetadataBudgetOnUnsupportedSummaries() throws Exception {
        var list = JSON.readTree("[{\"match_id\":12,\"game_mode\":4},{\"match_id\":13,\"match_mode\":1,\"game_mode\":1}]");
        assertEquals(List.of(13L), DeadlockFeed.matchIds(list));
    }

    @Test
    void badReplayDoesNotStarveFollowingMatchesOnNextTick() throws Exception {
        var feed = mock(MatchFeed.class);
        var writer = mock(MatchWriter.class);
        when(feed.recent()).thenReturn(List.of(MATCH));
        when(feed.metadata(MATCH)).thenReturn(match(MATCH).put("duration_s", 0));
        var importer = new MatchImporter(feed, writer, 1);
        assertEquals(1, importer.run().rejected());
        assertEquals(0, importer.run().rejected());
        verify(feed, times(1)).metadata(MATCH);
    }

    @Test
    void respectBothRetryAfterFormats() {
        var now = Instant.parse("2025-01-01T00:00:00Z");
        assertEquals(now.plusSeconds(180), DeadlockFeed.retryAt("180", now));
        assertEquals(now.plusSeconds(60), DeadlockFeed.retryAt("Wed, 01 Jan 2025 00:01:00 GMT", now));
        assertEquals(now.plusSeconds(60), DeadlockFeed.retryAt(null, now));
    }

    @Test
    void unknownAssetsAreNotInvented() {
        var assets = catalog();
        assertTrue(assets.isSignature(HERO, assets.item(ABILITY)));
        assertThrows(IllegalArgumentException.class, () -> assets.hero(0));
        assertThrows(IllegalArgumentException.class, () -> assets.item(1));
    }
}
