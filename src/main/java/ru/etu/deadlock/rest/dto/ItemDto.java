package ru.etu.deadlock.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record ItemDto(
        @NotNull @Positive Long itemId,
        @NotBlank String name,
        @NotBlank String className,
        String itemSlotType,
        Short itemTier,
        @PositiveOrZero Integer cost) {
}
