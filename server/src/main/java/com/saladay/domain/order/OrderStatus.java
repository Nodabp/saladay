package com.saladay.domain.order;

import java.util.EnumSet;
import java.util.Set;

/**
 * Kiosk order life cycle.
 *
 * <pre>
 * CREATED --pay ok--> PAID --hand over--> COMPLETED
 *    |                  \--refund-------> CANCELLED
 *    |--pay failed----> PAYMENT_FAILED --kiosk cancel--> CANCELLED
 *    \--abandon / expired--> CANCELLED
 * </pre>
 * A failed payment is not retried on the same order (the kiosk creates a new one),
 * but the kiosk may still close it as cancelled.
 */
public enum OrderStatus {
    CREATED, PAID, PAYMENT_FAILED, COMPLETED, CANCELLED;

    public Set<OrderStatus> nextStatuses() {
        return switch (this) {
            case CREATED -> EnumSet.of(PAID, PAYMENT_FAILED, CANCELLED);
            case PAID -> EnumSet.of(COMPLETED, CANCELLED);
            case PAYMENT_FAILED -> EnumSet.of(CANCELLED);
            case COMPLETED, CANCELLED -> EnumSet.noneOf(OrderStatus.class);
        };
    }

    public boolean canTransitionTo(OrderStatus target) {
        return nextStatuses().contains(target);
    }

    public boolean isTerminal() {
        return nextStatuses().isEmpty();
    }
}
