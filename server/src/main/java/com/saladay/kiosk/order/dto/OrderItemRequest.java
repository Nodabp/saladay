package com.saladay.kiosk.order.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** One cart line: menu, quantity (1..99) and selected options. */
public record OrderItemRequest(
        @NotNull Long menuId,
        @NotNull @Min(1) @Max(99) Integer quantity,
        @Valid @Size(max = 20) List<OptionRequest> options) {

    public List<OptionRequest> optionsOrEmpty() {
        return options == null ? List.of() : options;
    }

    /** Selected option; quantity defaults to 1, the upper bound is the option's max_quantity. */
    public record OptionRequest(@NotNull Long optionId, @Min(1) @Max(99) Integer quantity) {

        public int quantityOrOne() {
            return quantity == null ? 1 : quantity;
        }
    }
}
