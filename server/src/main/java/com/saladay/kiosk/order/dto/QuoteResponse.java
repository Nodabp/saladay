package com.saladay.kiosk.order.dto;

import java.util.List;

/**
 * Server computed price breakdown.
 * {@code payableAmount = subtotalAmount - discountAmount - pointsUsed}.
 *
 * @param availablePoints member point balance, null for guests
 */
public record QuoteResponse(
        List<QuoteLine> lines,
        int subtotalAmount,
        int discountAmount,
        int pointsUsed,
        int payableAmount,
        Integer availablePoints,
        String orderName) {

    /** {@code lineTotal = (unitPrice + optionsPrice) * quantity - discountAmount}. */
    public record QuoteLine(
            Long menuId,
            String menuName,
            int unitPrice,
            int optionsPrice,
            int quantity,
            int discountAmount,
            int lineTotal,
            List<QuoteOption> options,
            List<QuoteDiscount> discounts) {
    }

    public record QuoteOption(Long optionId, String name, int extraPrice, int quantity) {
    }

    public record QuoteDiscount(Long discountId, String name, int amount) {
    }
}
