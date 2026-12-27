package ru.etu.deadlock.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "matches")
public class GameMatch extends PersistableRow<Long> {
    @Id
    @Column(name = "match_id", nullable = false)
    private Long matchId;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "duration_s", nullable = false)
    private Integer durationS;

    @Column(name = "winning_team", nullable = false)
    private Short winningTeam;

    @Column(name = "game_mode", nullable = false)
    private Integer gameMode;

    @Column(name = "match_mode", nullable = false)
    private Integer matchMode;

    @Column(name = "game_mode_version")
    private Integer gameModeVersion;

    @Column(name = "average_badge_team0")
    private Short averageBadgeTeam0;

    @Column(name = "average_badge_team1")
    private Short averageBadgeTeam1;

    @Override
    public Long getId() { return matchId; }

    public Long getMatchId() { return matchId; }

    public void setMatchId(Long value) { matchId = value; }

    public OffsetDateTime getStartedAt() { return startedAt; }

    public void setStartedAt(OffsetDateTime value) { startedAt = value; }

    public Integer getDurationS() { return durationS; }

    public void setDurationS(Integer value) { durationS = value; }

    public Short getWinningTeam() { return winningTeam; }

    public void setWinningTeam(Short value) { winningTeam = value; }

    public Integer getGameMode() { return gameMode; }

    public void setGameMode(Integer value) { gameMode = value; }

    public Integer getMatchMode() { return matchMode; }

    public void setMatchMode(Integer value) { matchMode = value; }

    public Integer getGameModeVersion() { return gameModeVersion; }

    public void setGameModeVersion(Integer value) { gameModeVersion = value; }

    public Short getAverageBadgeTeam0() { return averageBadgeTeam0; }

    public void setAverageBadgeTeam0(Short value) { averageBadgeTeam0 = value; }

    public Short getAverageBadgeTeam1() { return averageBadgeTeam1; }

    public void setAverageBadgeTeam1(Short value) { averageBadgeTeam1 = value; }
}
