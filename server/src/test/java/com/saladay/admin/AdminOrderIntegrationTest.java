package com.saladay.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class AdminOrderIntegrationTest extends AdminTestSupport {

    private List<String> ledgerOf(String orderNumber) {
        return jdbc.sql("""
                        SELECT p.transaction_type || ':' || p.amount FROM point_transactions p
                        JOIN orders o ON o.id = p.order_id WHERE o.order_number = :n ORDER BY p.id""")
                .param("n", orderNumber).query(String.class).list();
    }

    @Test
    void orderListFiltersAndDetail() {
        long menu = createMenu("목록 샐러드", 8_000, 10);
        String paid = paidOrder(null, 0, item(menu, 1));
        String created = createOrder(null, 0, item(menu, 1));

        var all = adminGet("/admin/orders");
        assertThat(all.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(all)).contains(paid).contains(created);

        var onlyPaid = adminGet("/admin/orders?status=PAID&from=&to=&keyword=" + paid);
        assertThat(body(onlyPaid)).contains(paid).doesNotContain(created);

        var byStatus = adminGet("/admin/orders?status=CREATED&from=&to=&keyword=" + paid);
        assertThat(body(byStatus)).doesNotContain("href=\"/admin/orders/" + orderId(paid) + "\"")
                .contains("조건에 맞는 주문이 없습니다.");

        var detail = adminGet("/admin/orders/" + orderId(paid));
        assertThat(detail.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(detail)).contains(paid).contains("목록 샐러드").contains("전달 완료").contains("환불하고 취소");
    }

    @Test
    void completeMovesPaidToCompleted() {
        long menu = createMenu("전달 샐러드", 9_000, 10);
        String order = paidOrder(null, 0, item(menu, 1));

        var result = adminPost("/admin/orders/" + orderId(order) + "/complete", "returnTo", "/admin");

        assertThat(redirect(result)).isEqualTo("/admin");
        assertThat(statusOf(order)).isEqualTo("COMPLETED");
        assertThat(jdbc.sql("SELECT completed_at IS NOT NULL FROM orders WHERE order_number = :n")
                .param("n", order).query(Boolean.class).single()).isTrue();
        // double click is harmless
        assertThat(redirect(adminPost("/admin/orders/" + orderId(order) + "/complete"))).startsWith("/admin/orders/");
    }

    @Test
    void completeRejectsUnpaidOrderAndIgnoresForeignReturnTo() {
        long menu = createMenu("미결제", 9_000, 10);
        String order = createOrder(null, 0, item(menu, 1));

        var result = adminPost("/admin/orders/" + orderId(order) + "/complete");
        assertThat(flash(result, "error")).isEqualTo("결제 완료 상태의 주문만 완료 처리할 수 있습니다.");
        assertThat(statusOf(order)).isEqualTo("CREATED");

        String paid = paidOrder(null, 0, item(menu, 1));
        var external = adminPost("/admin/orders/" + orderId(paid) + "/complete", "returnTo", "https://evil.example");
        assertThat(redirect(external)).isEqualTo("/admin/orders/" + orderId(paid));
    }

    @Test
    void refundCancelsTossPaymentRestoresStockAndReversesPoints() {
        long menu = createMenu("환불 샐러드", 10_000, 10);
        long member = createMember(1_000);
        String order = paidOrder(member, 500, item(menu, 2));   // payable 19,500, earns 975
        assertThat(stockOf(menu)).isEqualTo(8);
        assertThat(balanceOf(member)).isEqualTo(1_000 - 500 + 975);

        var result = adminPost("/admin/orders/" + orderId(order) + "/refund", "reason", "고객 요청");

        assertThat(redirect(result)).isEqualTo("/admin/orders/" + orderId(order));
        assertThat(statusOf(order)).isEqualTo("CANCELLED");
        assertThat(stockOf(menu)).isEqualTo(10);
        assertThat(balanceOf(member)).isEqualTo(1_000);
        assertThat(ledgerOf(order)).containsExactly("USE:-500", "EARN:975", "ADJUST:-475");
        assertThat(jdbc.sql("""
                        SELECT cancel_reason || '/' || refunded_amount || '/' || (cancelled_at IS NOT NULL)
                        FROM orders WHERE order_number = :n""")
                .param("n", order).query(String.class).single()).isEqualTo("고객 요청/19500/true");

        assertThat(TOSS.cancelCalls()).isEqualTo(1);
        assertThat(TOSS.lastCancelPath()).isEqualTo("/v1/payments/pk_" + order + "/cancel");
        assertThat(TOSS.lastCancelIdempotencyKey()).isEqualTo("cancel-" + order);
        assertThat(TOSS.lastCancelBody()).contains("\"cancelReason\":\"고객 요청\"");

        // second click: nothing happens twice
        redirect(adminPost("/admin/orders/" + orderId(order) + "/refund", "reason", "again"));
        assertThat(TOSS.cancelCalls()).isEqualTo(1);
        assertThat(stockOf(menu)).isEqualTo(10);
        assertThat(balanceOf(member)).isEqualTo(1_000);
    }

    @Test
    void refundRejectedByTossLeavesOrderPaid() {
        long menu = createMenu("환불 거절", 10_000, 10);
        String order = paidOrder(null, 0, item(menu, 1));
        TOSS.respondCancel(400, """
                {"code":"NOT_CANCELABLE_PAYMENT","message":"취소 할 수 없는 결제 입니다."}""");

        var result = adminPost("/admin/orders/" + orderId(order) + "/refund");

        assertThat((String) flash(result, "error")).contains("취소 할 수 없는 결제 입니다.");
        assertThat(statusOf(order)).isEqualTo("PAID");
        assertThat(stockOf(menu)).isEqualTo(9);
    }

    @Test
    void refundGatewayErrorLeavesOrderPaidAndCanBeRetried() {
        long menu = createMenu("환불 장애", 10_000, 10);
        String order = paidOrder(null, 0, item(menu, 1));
        TOSS.respondCancel(500, "{}");

        var failed = adminPost("/admin/orders/" + orderId(order) + "/refund");
        assertThat((String) flash(failed, "error")).contains("결제사와 통신하지 못했습니다");
        assertThat(statusOf(order)).isEqualTo("PAID");

        // Toss already cancelled it on the first try: the retry gets ALREADY_CANCELED_PAYMENT
        TOSS.respondCancel(400, """
                {"code":"ALREADY_CANCELED_PAYMENT","message":"이미 취소된 결제 입니다."}""");
        redirect(adminPost("/admin/orders/" + orderId(order) + "/refund"));
        assertThat(statusOf(order)).isEqualTo("CANCELLED");
        assertThat(stockOf(menu)).isEqualTo(10);
    }

    @Test
    void pointsOnlyOrderIsRefundedWithoutCallingToss() {
        long menu = createMenu("포인트 전액", 3_000, 5);
        long member = createMember(5_000);
        String order = paidOrder(member, 3_000, item(menu, 1));
        assertThat(payableOf(order)).isZero();
        assertThat(balanceOf(member)).isEqualTo(2_000);

        redirect(adminPost("/admin/orders/" + orderId(order) + "/refund"));

        assertThat(statusOf(order)).isEqualTo("CANCELLED");
        assertThat(TOSS.cancelCalls()).isZero();
        assertThat(balanceOf(member)).isEqualTo(5_000);
        assertThat(stockOf(menu)).isEqualTo(5);
    }

    @Test
    void onlyPaidOrdersCanBeRefunded() {
        long menu = createMenu("환불 불가", 4_000, 5);
        String created = createOrder(null, 0, item(menu, 1));
        var result = adminPost("/admin/orders/" + orderId(created) + "/refund");
        assertThat((String) flash(result, "error")).startsWith("결제 완료(PAID) 상태의 주문만 환불할 수 있습니다.");
        assertThat(statusOf(created)).isEqualTo("CREATED");

        String completed = paidOrder(null, 0, item(menu, 1));
        adminPost("/admin/orders/" + orderId(completed) + "/complete");
        adminPost("/admin/orders/" + orderId(completed) + "/refund");
        assertThat(statusOf(completed)).isEqualTo("COMPLETED");
        assertThat(TOSS.cancelCalls()).isZero();
    }
}
