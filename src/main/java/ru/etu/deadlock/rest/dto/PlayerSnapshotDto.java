package ru.etu.deadlock.rest.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record PlayerSnapshotDto(
        @NotNull @Positive Long participantId,
        @NotNull @PositiveOrZero Integer timeStampS,
        @NotNull @PositiveOrZero Integer netWorth,
        @NotNull @PositiveOrZero Integer kills,
        @NotNull @PositiveOrZero Integer deaths,
        @NotNull @PositiveOrZero Integer assists,
        Integer playerDamage,
        Integer playerDamageTaken,
        Integer playerHealing,
        @PositiveOrZero Short level) {
}
