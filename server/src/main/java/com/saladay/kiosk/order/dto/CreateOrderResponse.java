package com.saladay.kiosk.order.dto;

import com.saladay.domain.order.OrderStatus;

/** Response of {@code POST /api/orders} (201). */
public record CreateOrderResponse(
        String orderNumber,
        int pickupNumber,
        OrderStatus status,
        int payableAmount,
        String orderName,
        QuoteResponse quote) {
}
