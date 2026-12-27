package ru.etu.deadlock.rest.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AbilityUpgradeDto(
        @NotNull @Positive Long participantId,
        @NotNull @Positive Integer eventNo,
        @NotNull @Positive Long abilityId,
        @NotNull Integer gameTimeS,
        @NotNull Long upgradeInfo) {
}
