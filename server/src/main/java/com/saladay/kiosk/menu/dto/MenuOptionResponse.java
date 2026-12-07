package com.saladay.kiosk.menu.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import com.saladay.domain.menu.OptionType;

/** JSON names {@code default} / {@code required} match the old API payload. */
public record MenuOptionResponse(
        Long id,
        String name,
        int extraPrice,
        OptionType type,
        @JsonProperty("default") boolean defaultSelected,
        boolean required,
        int maxQuantity,
        int displayOrder,
        String imageUrl) {
}
