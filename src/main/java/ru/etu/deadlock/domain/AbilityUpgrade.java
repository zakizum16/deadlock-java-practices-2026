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
@Table(name = "ability_upgrades")
@IdClass(EventKey.class)
public class AbilityUpgrade extends PersistableRow<EventKey> {
    @Id
    @Column(name = "participant_id", nullable = false)
    private Long participantId;

    @Id
    @Column(name = "event_no", nullable = false)
    private Integer eventNo;

    @Column(name = "ability_id", nullable = false)
    private Long abilityId;

    @Column(name = "game_time_s", nullable = false)
    private Integer gameTimeS;

    @Column(name = "upgrade_info", nullable = false)
    private Long upgradeInfo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "participant_id", insertable = false, updatable = false)
    private MatchPlayer participant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ability_id", insertable = false, updatable = false)
    private Ability ability;

    @Override
    public EventKey getId() { return new EventKey(participantId, eventNo); }

    public Long getParticipantId() { return participantId; }

    public void setParticipantId(Long value) { participantId = value; }

    public Integer getEventNo() { return eventNo; }

    public void setEventNo(Integer value) { eventNo = value; }

    public Long getAbilityId() { return abilityId; }

    public void setAbilityId(Long value) { abilityId = value; }

    public Integer getGameTimeS() { return gameTimeS; }

    public void setGameTimeS(Integer value) { gameTimeS = value; }

    public Long getUpgradeInfo() { return upgradeInfo; }

    public void setUpgradeInfo(Long value) { upgradeInfo = value; }
}
