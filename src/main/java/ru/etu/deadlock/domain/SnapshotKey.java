package ru.etu.deadlock.domain;

import java.io.Serializable;
import java.util.Objects;

/**
 * JDBC column pair identifying one participant's event.
 */
public class SnapshotKey implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long participantId;
    private Integer timeStampS;

    public SnapshotKey() {}

    public SnapshotKey(Long participantId, Integer timeStampS) {
        this.participantId = participantId;
        this.timeStampS = timeStampS;
    }

    public static SnapshotKey parse(String value) {
        String[] parts = value.split(":", -1);
        if (parts.length != 2) throw new IllegalArgumentException("Expected participantId:timeStampS");
        return new SnapshotKey(Long.valueOf(parts[0]), Integer.valueOf(parts[1]));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SnapshotKey key && Objects.equals(participantId, key.participantId)
                && Objects.equals(timeStampS, key.timeStampS);
    }

    @Override
    public int hashCode() { return Objects.hash(participantId, timeStampS); }

    @Override
    public String toString() { return participantId + ":" + timeStampS; }
}
