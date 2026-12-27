package ru.etu.deadlock.domain;

import java.io.Serializable;
import java.util.Objects;

/**
 * JDBC column pair identifying one participant's event.
 */
public class EventKey implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long participantId;
    private Integer eventNo;

    public EventKey() {}

    public EventKey(Long participantId, Integer eventNo) {
        this.participantId = participantId;
        this.eventNo = eventNo;
    }

    public static EventKey parse(String value) {
        String[] parts = value.split(":", -1);
        if (parts.length != 2) throw new IllegalArgumentException("Expected participantId:eventNo");
        return new EventKey(Long.valueOf(parts[0]), Integer.valueOf(parts[1]));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof EventKey key && Objects.equals(participantId, key.participantId)
                && Objects.equals(eventNo, key.eventNo);
    }

    @Override
    public int hashCode() { return Objects.hash(participantId, eventNo); }

    @Override
    public String toString() { return participantId + ":" + eventNo; }
}
