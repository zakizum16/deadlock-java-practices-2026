package ru.etu.deadlock.sync;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Read-only public API. Offline replay is explicit and never mistaken for a live download.
 */
@Component
class DeadlockFeed implements MatchFeed {
    private static final String BASE = "https://api.deadlock-api.com/v1/";
    private static final int MAX_BYTES = 32 * 1024 * 1024;
    private static final Pattern FILE = Pattern.compile("m-([1-9][0-9]{0,17})[.]json");
    private final ObjectMapper json;
    private final Path replay;
    private AssetCatalog cache;
    private Instant expires = Instant.MIN;
    private Instant nextRequest = Instant.EPOCH;
    private Instant cooldown = Instant.MIN;

    DeadlockFeed(ObjectMapper json, @Value("${deadlock.sync.replay-dir:}") String replayDir) {
        this.json = json;
        this.replay = replayDir.isBlank() ? null : Path.of(replayDir).toAbsolutePath().normalize();
    }

    @Override
    public List<Long> recent() throws IOException {
        if (replay != null) {
            try (var names = Files.list(replay)) {
                return names.map(p -> FILE.matcher(p.getFileName().toString())).filter(m -> m.matches())
                        .map(m -> Long.valueOf(m.group(1))).sorted(Comparator.reverseOrder()).limit(200).toList();
            }
        }
        return matchIds(read("matches/recently-fetched", null));
    }

    static List<Long> matchIds(JsonNode data) {
        if (!data.isArray()) throw JsonFields.bad("recently-fetched array");
        var ids = new LinkedHashSet<Long>();
        for (JsonNode x : data) {
            // Summary filters avoid consuming metadata quota on clearly incompatible game modes.
            if (x.isObject() && ((x.hasNonNull("game_mode") && x.path("game_mode").asInt(-1) != 1)
                    || (x.hasNonNull("match_mode") && x.path("match_mode").asInt(-1) != 1)
                    || (x.path("players").isArray() && x.path("players").size() != 12))) continue;
            long id = x.isIntegralNumber() && x.canConvertToLong() ? x.longValue() : JsonFields.number(x, "match_id");
            if (id > 0) ids.add(id);
            if (ids.size() == 200) break;
        }
        return List.copyOf(ids);
    }

    @Override
    public JsonNode metadata(long id) throws IOException {
        return read("matches/" + id + "/metadata?disable_steam=true", "m-" + id + ".json").path("match_info");
    }

    @Override
    public synchronized AssetCatalog catalog() throws IOException {
        if (cache == null || Instant.now().isAfter(expires)) {
            cache = AssetCatalog.parse(read("assets/heroes", "heroes.json"), read("assets/items", "items.json"));
            expires = Instant.now().plusSeconds(21600);
        }
        return cache;
    }

    private JsonNode read(String route, String file) throws IOException {
        if (replay != null && file != null) {
            try (InputStream in = Files.newInputStream(replay.resolve(file))) {
                return parse(in);
            }
        }
        if (Instant.now().isBefore(cooldown)) throw new IOException("Provider cooldown until " + cooldown);
        for (int attempt = 0; attempt < 2; attempt++) {
            long pause = nextRequest.toEpochMilli() - System.currentTimeMillis();
            if (pause > 0) sleep(pause);
            nextRequest = Instant.now().plusMillis(500);
            HttpURLConnection conn = (HttpURLConnection) URI.create(BASE + route).toURL().openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "Deadlock-Coursework/1.0");
            try {
                int status = conn.getResponseCode();
                if (status == 404) throw new FileNotFoundException("Match or resource unavailable (404)");
                if (status == 429 || status == 503 || status == 504) {
                    cooldown = retryAt(conn.getHeaderField("Retry-After"), Instant.now());
                    throw new IOException("Deadlock API HTTP " + status + "; next request after " + cooldown);
                }
                if (status >= 500 && attempt == 0) {
                    sleep(1000);
                    continue;
                }
                if (status != 200) throw new IOException("Deadlock API HTTP " + status);
                try (var in = conn.getInputStream()) {
                    return parse(in);
                }
            } finally {
                conn.disconnect();
            }
        }
        throw new IOException("Deadlock API request failed");
    }

    static Instant retryAt(String header, Instant now) {
        try {
            if (header != null && header.matches("[0-9]{1,10}"))
                return now.plusSeconds(Math.max(1, Long.parseLong(header)));
            if (header != null) {
                var instant = ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
                if (instant.isAfter(now)) return instant;
            }
        } catch (RuntimeException ignored) { /* use conservative default below */ }
        return now.plusSeconds(60);
    }

    private JsonNode parse(InputStream in) throws IOException {
        byte[] bytes = in.readNBytes(MAX_BYTES + 1);
        if (bytes.length > MAX_BYTES) throw new IOException("Deadlock API response exceeds size limit");
        JsonNode out = json.readTree(bytes);
        if (out == null) throw new IOException("Empty Deadlock API response");
        return out;
    }

    private static void sleep(long millis) throws IOException {
        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Import interrupted", e);
        }
    }
}
