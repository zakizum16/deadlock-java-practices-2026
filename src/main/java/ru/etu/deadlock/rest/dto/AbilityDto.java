package ru.etu.deadlock.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AbilityDto(
        @NotNull @Positive Long abilityId,
        @NotNull @Positive Integer heroId,
        @NotBlank String name,
        @NotBlank String className) {
}
