package ru.etu.deadlock.rest.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PlayerDto(
        @NotNull @Positive Long accountId,
        String name) {
}
