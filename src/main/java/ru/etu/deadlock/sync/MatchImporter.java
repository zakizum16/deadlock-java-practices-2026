package ru.etu.deadlock.sync;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
class MatchImporter {
    private static final Logger LOG = LoggerFactory.getLogger(MatchImporter.class);

    record Result(int inserted, int existing, int rejected, boolean busy) {
    }

    private final MatchFeed feed;
    private final MatchWriter writer;
    private final int limit;
    // Do not repeatedly spend the whole API budget on the same twelve incomplete replays.
    private final java.util.LinkedHashMap<Long, java.time.Instant> skipUntil = new java.util.LinkedHashMap<>();
    private final AtomicBoolean active = new AtomicBoolean();

    MatchImporter(MatchFeed feed, MatchWriter writer, @Value("${deadlock.sync.limit:2}") int limit) {
        this.feed = feed;
        this.writer = writer;
        if (limit < 1 || limit > 20) throw new IllegalArgumentException("deadlock.sync.limit must be 1..20");
        this.limit = limit;
    }

    Result run() throws IOException {
        if (!active.compareAndSet(false, true)) return new Result(0, 0, 0, true);
        int added = 0, existing = 0, rejected = 0, metadataRequests = 0;
        AssetCatalog assets = null;
        try {
            writer.checkTarget(); // Before any public HTTP request.
            var now = java.time.Instant.now();
            skipUntil.entrySet().removeIf(entry -> !entry.getValue().isAfter(now));
            for (long id : feed.recent()) {
                if (added >= limit || metadataRequests >= Math.min(20, limit * 4 + 4)) break;
                if (skipUntil.containsKey(id)) continue;
                if (writer.exists(id)) {
                    existing++;
                    continue;
                }
                metadataRequests++;
                try {
                    var match = feed.metadata(id);
                    MatchWriter.validateHeader(id, match);
                    if (assets == null) assets = feed.catalog();
                    if (writer.insert(id, match, assets)) added++;
                    else existing++;
                } catch (FileNotFoundException | IllegalArgumentException | DataIntegrityViolationException e) {
                    rejected++;
                    if (skipUntil.size() >= 512) skipUntil.remove(skipUntil.keySet().iterator().next());
                    skipUntil.put(id, now.plusSeconds(1800));
                    LOG.info("Skipping match {} (incomplete/unsupported or invalid), reason={}", id, e.getClass().getSimpleName());
                }
            }
            return new Result(added, existing, rejected, false);
        } finally {
            active.set(false);
        }
    }
}
