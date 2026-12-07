package com.saladay.kiosk.order.pricing;

import java.util.List;

import com.saladay.domain.menu.OptionType;

/**
 * Menu as the pricing rules need it (no JPA).
 *
 * @param orderable active, inside its visibility window, has an inventory row and is not sold out
 * @param stock     current stock quantity
 * @param options   active options of the menu only
 */
public record PricedMenu(Long id, String name, int price, Long categoryId, boolean orderable, int stock,
                         List<Option> options) {

    public record Option(Long id, String name, OptionType type, int extraPrice, boolean required,
                         int maxQuantity) {
    }
}
