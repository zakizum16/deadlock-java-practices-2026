package ru.etu.deadlock.sync;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Strict parsing prevents an absent API statistic from silently becoming zero.
 */
final class JsonFields {
    private JsonFields() {}

    static IllegalArgumentException bad(String field) {
        return new IllegalArgumentException("Invalid match or catalog field: " + field);
    }

    static long number(JsonNode node, String field) {
        JsonNode v = node.path(field);
        if (!v.isIntegralNumber() || !v.canConvertToLong()) throw bad(field);
        return v.longValue();
    }

    static int small(JsonNode node, String field) {
        long v = number(node, field);
        if (v < Integer.MIN_VALUE || v > Integer.MAX_VALUE) throw bad(field);
        return (int) v;
    }

    static Integer optionalInt(JsonNode node, String field) {
        return node.path(field).isMissingNode() || node.path(field).isNull() ? null : small(node, field);
    }

    static Long optionalLong(JsonNode node, String field) {
        return node.path(field).isMissingNode() || node.path(field).isNull() ? null : number(node, field);
    }

    static String word(JsonNode node, String field) {
        String v = node.path(field).textValue();
        if (v == null || v.isBlank()) throw bad(field);
        return v;
    }

    static JsonNode array(JsonNode node, String field) {
        JsonNode v = node.path(field);
        if (!v.isArray() || v.isEmpty()) throw bad(field);
        return v;
    }
}
