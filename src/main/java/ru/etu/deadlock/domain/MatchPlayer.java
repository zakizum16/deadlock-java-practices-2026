package ru.etu.deadlock.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "match_players", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"match_id", "player_slot"}),
        @UniqueConstraint(columnNames = {"match_id", "account_id"})})
public class MatchPlayer extends PersistableRow<Long> {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "participant_id", nullable = false)
    private Long participantId;

    @Column(name = "match_id", nullable = false)
    private Long matchId;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "hero_id", nullable = false)
    private Integer heroId;

    @Column(name = "player_slot", nullable = false)
    private Short playerSlot;

    @Column(name = "team", nullable = false)
    private Short team;

    @Column(name = "assigned_lane")
    private Short assignedLane;

    @Column(name = "kills", nullable = false)
    private Integer kills;

    @Column(name = "deaths", nullable = false)
    private Integer deaths;

    @Column(name = "assists", nullable = false)
    private Integer assists;

    @Column(name = "net_worth", nullable = false)
    private Integer netWorth;

    @Column(name = "level", nullable = false)
    private Short level;

    @Column(name = "last_hits")
    private Integer lastHits;

    @Column(name = "denies")
    private Integer denies;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id", insertable = false, updatable = false)
    private GameMatch match;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", insertable = false, updatable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hero_id", insertable = false, updatable = false)
    private Hero hero;

    @Override
    public Long getId() { return participantId; }

    public Long getParticipantId() { return participantId; }

    public void setParticipantId(Long value) { participantId = value; }

    public Long getMatchId() { return matchId; }

    public void setMatchId(Long value) { matchId = value; }

    public Long getAccountId() { return accountId; }

    public void setAccountId(Long value) { accountId = value; }

    public Integer getHeroId() { return heroId; }

    public void setHeroId(Integer value) { heroId = value; }

    public Short getPlayerSlot() { return playerSlot; }

    public void setPlayerSlot(Short value) { playerSlot = value; }

    public Short getTeam() { return team; }

    public void setTeam(Short value) { team = value; }

    public Short getAssignedLane() { return assignedLane; }

    public void setAssignedLane(Short value) { assignedLane = value; }

    public Integer getKills() { return kills; }

    public void setKills(Integer value) { kills = value; }

    public Integer getDeaths() { return deaths; }

    public void setDeaths(Integer value) { deaths = value; }

    public Integer getAssists() { return assists; }

    public void setAssists(Integer value) { assists = value; }

    public Integer getNetWorth() { return netWorth; }

    public void setNetWorth(Integer value) { netWorth = value; }

    public Short getLevel() { return level; }

    public void setLevel(Short value) { level = value; }

    public Integer getLastHits() { return lastHits; }

    public void setLastHits(Integer value) { lastHits = value; }

    public Integer getDenies() { return denies; }

    public void setDenies(Integer value) { denies = value; }
}
