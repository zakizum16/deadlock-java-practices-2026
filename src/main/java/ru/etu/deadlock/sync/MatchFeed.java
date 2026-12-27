package ru.etu.deadlock.sync;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.util.List;

interface MatchFeed {
    List<Long> recent() throws IOException;

    JsonNode metadata(long matchId) throws IOException;

    AssetCatalog catalog() throws IOException;
}
