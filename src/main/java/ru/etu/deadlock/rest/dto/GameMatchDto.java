package ru.etu.deadlock.rest.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.OffsetDateTime;

public record GameMatchDto(
        @NotNull @Positive Long matchId,
        @NotNull OffsetDateTime startedAt,
        @NotNull @Positive Integer durationS,
        @NotNull @Min(0) @Max(1) Short winningTeam,
        @NotNull Integer gameMode,
        @NotNull Integer matchMode,
        Integer gameModeVersion,
        Short averageBadgeTeam0,
        Short averageBadgeTeam1) {
}
