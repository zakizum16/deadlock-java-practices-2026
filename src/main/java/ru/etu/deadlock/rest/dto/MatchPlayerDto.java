package ru.etu.deadlock.rest.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record MatchPlayerDto(
        @Positive Long participantId,
        @NotNull @Positive Long matchId,
        @NotNull @Positive Long accountId,
        @NotNull @Positive Integer heroId,
        @NotNull @PositiveOrZero Short playerSlot,
        @NotNull @Min(0) @Max(1) Short team,
        Short assignedLane,
        @NotNull @PositiveOrZero Integer kills,
        @NotNull @PositiveOrZero Integer deaths,
        @NotNull @PositiveOrZero Integer assists,
        @NotNull @PositiveOrZero Integer netWorth,
        @NotNull @PositiveOrZero Short level,
        @PositiveOrZero Integer lastHits,
        @PositiveOrZero Integer denies) {
}
