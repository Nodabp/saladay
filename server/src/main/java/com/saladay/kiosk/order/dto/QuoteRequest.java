package com.saladay.kiosk.order.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/orders/quote} and {@code POST /api/orders}.
 * An empty or missing {@code items} list is reported as {@code EMPTY_CART}, not as a validation error.
 */
public record QuoteRequest(
        Long memberId,
        @Min(0) Integer pointsToUse,
        @Valid @Size(max = 50) List<@jakarta.validation.constraints.NotNull OrderItemRequest> items) {

    public int pointsToUseOrZero() {
        return pointsToUse == null ? 0 : pointsToUse;
    }

    public List<OrderItemRequest> itemsOrEmpty() {
        return items == null ? List.of() : items;
    }
}
