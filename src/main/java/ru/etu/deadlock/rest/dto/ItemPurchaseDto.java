package ru.etu.deadlock.rest.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ItemPurchaseDto(
        @NotNull @Positive Long participantId,
        @NotNull @Positive Integer eventNo,
        @NotNull @Positive Long itemId,
        @NotNull Integer gameTimeS,
        Integer soldTimeS,
        @NotNull Integer flags,
        Long upgradeId) {
    @AssertTrue(message = "soldTimeS must be greater than or equal to gameTimeS")
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isSaleChronological() {
        return soldTimeS == null || gameTimeS == null || soldTimeS >= gameTimeS;
    }
}
