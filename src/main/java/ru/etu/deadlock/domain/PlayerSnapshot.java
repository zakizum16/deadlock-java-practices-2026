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
@Table(name = "player_snapshots")
@IdClass(SnapshotKey.class)
public class PlayerSnapshot extends PersistableRow<SnapshotKey> {
    @Id
    @Column(name = "participant_id", nullable = false)
    private Long participantId;

    @Id
    @Column(name = "time_stamp_s", nullable = false)
    private Integer timeStampS;

    @Column(name = "net_worth", nullable = false)
    private Integer netWorth;

    @Column(name = "kills", nullable = false)
    private Integer kills;

    @Column(name = "deaths", nullable = false)
    private Integer deaths;

    @Column(name = "assists", nullable = false)
    private Integer assists;

    @Column(name = "player_damage")
    private Integer playerDamage;

    @Column(name = "player_damage_taken")
    private Integer playerDamageTaken;

    @Column(name = "player_healing")
    private Integer playerHealing;

    @Column(name = "level")
    private Short level;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "participant_id", insertable = false, updatable = false)
    private MatchPlayer participant;

    @Override
    public SnapshotKey getId() { return new SnapshotKey(participantId, timeStampS); }

    public Long getParticipantId() { return participantId; }

    public void setParticipantId(Long value) { participantId = value; }

    public Integer getTimeStampS() { return timeStampS; }

    public void setTimeStampS(Integer value) { timeStampS = value; }

    public Integer getNetWorth() { return netWorth; }

    public void setNetWorth(Integer value) { netWorth = value; }

    public Integer getKills() { return kills; }

    public void setKills(Integer value) { kills = value; }

    public Integer getDeaths() { return deaths; }

    public void setDeaths(Integer value) { deaths = value; }

    public Integer getAssists() { return assists; }

    public void setAssists(Integer value) { assists = value; }

    public Integer getPlayerDamage() { return playerDamage; }

    public void setPlayerDamage(Integer value) { playerDamage = value; }

    public Integer getPlayerDamageTaken() { return playerDamageTaken; }

    public void setPlayerDamageTaken(Integer value) { playerDamageTaken = value; }

    public Integer getPlayerHealing() { return playerHealing; }

    public void setPlayerHealing(Integer value) { playerHealing = value; }

    public Short getLevel() { return level; }

    public void setLevel(Short value) { level = value; }
}
