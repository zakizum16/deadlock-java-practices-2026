package ru.etu.deadlock.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "item_purchases")
@IdClass(EventKey.class)
public class ItemPurchase extends PersistableRow<EventKey> {
    @Id
    @Column(name = "participant_id", nullable = false)
    private Long participantId;

    @Id
    @Column(name = "event_no", nullable = false)
    private Integer eventNo;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(name = "game_time_s", nullable = false)
    private Integer gameTimeS;

    @Column(name = "sold_time_s")
    private Integer soldTimeS;

    @Column(name = "flags", nullable = false)
    private Integer flags;

    @Column(name = "upgrade_id")
    private Long upgradeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "participant_id", insertable = false, updatable = false)
    private MatchPlayer participant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id", insertable = false, updatable = false)
    private Item item;

    @Override
    public EventKey getId() { return new EventKey(participantId, eventNo); }

    public Long getParticipantId() { return participantId; }

    public void setParticipantId(Long value) { participantId = value; }

    public Integer getEventNo() { return eventNo; }

    public void setEventNo(Integer value) { eventNo = value; }

    public Long getItemId() { return itemId; }

    public void setItemId(Long value) { itemId = value; }

    public Integer getGameTimeS() { return gameTimeS; }

    public void setGameTimeS(Integer value) { gameTimeS = value; }

    public Integer getSoldTimeS() { return soldTimeS; }

    public void setSoldTimeS(Integer value) { soldTimeS = value; }

    public Integer getFlags() { return flags; }

    public void setFlags(Integer value) { flags = value; }

    public Long getUpgradeId() { return upgradeId; }

    public void setUpgradeId(Long value) { upgradeId = value; }
}
