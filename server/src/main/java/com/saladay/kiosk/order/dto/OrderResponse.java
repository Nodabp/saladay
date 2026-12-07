package com.saladay.kiosk.order.dto;

import com.saladay.domain.order.Order;
import com.saladay.domain.order.OrderStatus;

/** Order state as seen by the kiosk (GET order, cancel, payment confirm / fail). */
public record OrderResponse(
        String orderNumber,
        int pickupNumber,
        OrderStatus status,
        int payableAmount,
        String orderName,
        String failureReason) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(order.getOrderNumber(), order.getPickupNumber(), order.getStatus(),
                order.getPayableAmount(), order.getOrderName(), order.getFailureReason());
    }
}
