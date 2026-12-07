package com.saladay.domain.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class OrderStatusTest {

    private static final Instant NOW = Instant.parse("2026-01-01T03:00:00Z");

    @Test
    void createdCanBePaidFailedOrCancelled() {
        assertThat(OrderStatus.CREATED.nextStatuses())
                .containsExactlyInAnyOrder(OrderStatus.PAID, OrderStatus.PAYMENT_FAILED, OrderStatus.CANCELLED);
        assertThat(OrderStatus.PAID.nextStatuses())
                .containsExactlyInAnyOrder(OrderStatus.COMPLETED, OrderStatus.CANCELLED);
        assertThat(OrderStatus.PAYMENT_FAILED.nextStatuses()).containsExactly(OrderStatus.CANCELLED);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"COMPLETED", "CANCELLED"})
    void terminalStatusesHaveNoTransitions(OrderStatus status) {
        assertThat(status.isTerminal()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"CREATED", "PAID", "PAYMENT_FAILED"})
    void nonTerminalStatuses(OrderStatus status) {
        assertThat(status.isTerminal()).isFalse();
    }

    @Test
    void happyPath() {
        Order order = new Order("ORD-1", null, 10_000, 1_000, 500);
        assertThat(order.getPayableAmount()).isEqualTo(8_500);

        order.markPaid("pk_1", "CARD", NOW);
        order.complete(NOW.plusSeconds(600));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(order.getPaidAt()).isEqualTo(NOW);
        assertThat(order.isPaidWith("pk_1")).isTrue();
        assertThat(order.isPaidWith("pk_other")).isFalse();
    }

    @Test
    void cannotCompleteUnpaidOrder() {
        Order order = new Order("ORD-2", null, 5_000, 0, 0);
        assertThatIllegalStateException().isThrownBy(() -> order.complete(NOW));
    }

    @Test
    void cannotPayAfterFailureButCanCancel() {
        Order order = new Order("ORD-3", null, 5_000, 0, 0);
        order.markPaymentFailed("card declined");
        assertThatIllegalStateException().isThrownBy(() -> order.markPaid("pk", "CARD", NOW));

        order.cancel(NOW);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getFailureReason()).isEqualTo("card declined");
    }

    @Test
    void cancelledOrderCannotBePaid() {
        Order order = new Order("ORD-5", null, 5_000, 0, 0);
        order.cancel(NOW);
        assertThatIllegalStateException().isThrownBy(() -> order.markPaid("pk", "CARD", NOW));
        assertThatIllegalStateException().isThrownBy(() -> order.markPaymentFailed("x"));
    }

    @Test
    void failureReasonIsCutToColumnSize() {
        Order order = new Order("ORD-6", null, 5_000, 0, 0);
        order.markPaymentFailed("x".repeat(600));
        assertThat(order.getFailureReason()).hasSize(500);
    }

    @Test
    void rejectsDiscountsAboveSubtotal() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Order("ORD-4", null, 1_000, 900, 200));
    }

    @Test
    void lineTotalIncludesOptionsAndDiscount() {
        assertThat(OrderItem.calculateLineTotal(6_800, 1_500, 2, 1_000)).isEqualTo(15_600);
    }
}
