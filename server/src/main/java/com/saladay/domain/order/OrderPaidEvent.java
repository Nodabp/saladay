package com.saladay.domain.order;

/** Published inside the transaction that marks an order PAID; listeners act after commit. */
public record OrderPaidEvent(Long orderId, String orderNumber, int pickupNumber, String orderName, int payableAmount) {

    public static OrderPaidEvent of(Order order) {
        return new OrderPaidEvent(order.getId(), order.getOrderNumber(), order.getPickupNumber(), order.getOrderName(),
                order.getPayableAmount());
    }
}
