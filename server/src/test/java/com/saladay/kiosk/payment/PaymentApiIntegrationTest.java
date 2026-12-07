package com.saladay.kiosk.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.saladay.common.web.ApiException;
import com.saladay.kiosk.order.dto.OrderResponse;
import com.saladay.support.KioskApiTestSupport;

class PaymentApiIntegrationTest extends KioskApiTestSupport {

    @Autowired
    PaymentService paymentService;

    private static String confirmJson(String paymentKey, String orderNumber, int amount) {
        return "{\"paymentKey\":\"" + paymentKey + "\",\"orderId\":\"" + orderNumber + "\",\"amount\":" + amount + "}";
    }

    private int payableOf(String orderNumber) {
        return jdbc.sql("SELECT payable_amount FROM orders WHERE order_number = :n").param("n", orderNumber)
                .query(Integer.class).single();
    }

    private List<String> ledgerOf(String orderNumber) {
        return jdbc.sql("""
                        SELECT p.transaction_type || ':' || p.amount FROM point_transactions p
                        JOIN orders o ON o.id = p.order_id WHERE o.order_number = :n ORDER BY p.id""")
                .param("n", orderNumber).query(String.class).list();
    }

    @Test
    void confirmSuccessPaysOrderTakesStockAndRecordsPoints() {
        long menu = createMenu("결제 샐러드", 9_650, 10);
        long member = createMember(1_000);
        String order = createOrder(member, 300, item(menu, 2));
        int payable = payableOf(order);
        assertThat(payable).isEqualTo(19_000);

        var result = post("/api/payments/toss/confirm", confirmJson("pk_success_" + order, order, payable));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        assertThat((String) json(result, "$.status")).isEqualTo("PAID");
        assertThat((String) json(result, "$.orderNumber")).isEqualTo(order);
        assertThat(stockOf(menu)).isEqualTo(8);
        assertThat(ledgerOf(order)).containsExactly("USE:-300", "EARN:950");   // 5% of 19000
        assertThat(balanceOf(member)).isEqualTo(1_000 - 300 + 950);

        assertThat(TOSS.calls()).isEqualTo(1);
        assertThat(TOSS.lastIdempotencyKey()).isEqualTo(order);
        assertThat(TOSS.lastAuthorization()).isEqualTo("Basic "
                + Base64.getEncoder().encodeToString("test_sk_dummy:".getBytes(StandardCharsets.UTF_8)));
        assertThat(TOSS.lastRequestBody()).contains("\"amount\":19000").contains("\"orderId\":\"" + order + "\"");
        assertThat(jdbc.sql("SELECT payment_method || '/' || payment_key FROM orders WHERE order_number = :n")
                .param("n", order).query(String.class).single()).isEqualTo("카드/pk_success_" + order);
    }

    @Test
    void amountMismatchIsRejectedWithoutCallingToss() {
        long menu = createMenu("금액 위조", 5_000, 10);
        String order = createOrder(null, 0, item(menu, 1));

        assertProblem(post("/api/payments/toss/confirm", confirmJson("pk_tamper", order, 100)), 400,
                "AMOUNT_MISMATCH");

        assertThat(TOSS.calls()).isZero();
        assertThat(statusOf(order)).isEqualTo("CREATED");
    }

    @Test
    void tossRejectionMarksOrderFailed() {
        long menu = createMenu("거절 메뉴", 5_000, 10);
        String order = createOrder(null, 0, item(menu, 1));
        TOSS.respond(400, """
                {"code":"REJECT_CARD_COMPANY","message":"카드사에서 결제를 거절했습니다."}""");

        var result = post("/api/payments/toss/confirm", confirmJson("pk_reject", order, 5_000));

        assertProblem(result, 402, "PAYMENT_REJECTED");
        assertThat((String) json(result, "$.tossCode")).isEqualTo("REJECT_CARD_COMPANY");
        assertThat((String) json(result, "$.detail")).isEqualTo("카드사에서 결제를 거절했습니다.");
        var fetched = get("/api/orders/" + order);
        assertThat((String) json(fetched, "$.status")).isEqualTo("PAYMENT_FAILED");
        assertThat((String) json(fetched, "$.failureReason")).startsWith("[REJECT_CARD_COMPANY]");
        assertThat(stockOf(menu)).isEqualTo(10);

        // a failed order cannot be confirmed again
        TOSS.approve();
        assertProblem(post("/api/payments/toss/confirm", confirmJson("pk_reject", order, 5_000)), 409,
                "ORDER_NOT_PAYABLE");
    }

    @Test
    void gatewayTimeoutKeepsOrderCreatedAndCanBeRetried() {
        long menu = createMenu("타임아웃 메뉴", 5_000, 10);
        long member = createMember(0);
        String order = createOrder(member, 0, item(menu, 1));
        TOSS.delay(2_500);   // client read timeout is 1s in tests

        assertProblem(post("/api/payments/toss/confirm", confirmJson("pk_slow", order, 5_000)), 502,
                "PAYMENT_GATEWAY_ERROR");
        assertThat(statusOf(order)).isEqualTo("CREATED");
        assertThat(stockOf(menu)).isEqualTo(10);
        assertThat(ledgerOf(order)).isEmpty();

        TOSS.delay(0);
        var retry = post("/api/payments/toss/confirm", confirmJson("pk_slow", order, 5_000));
        assertThat(retry.getResponse().getStatus()).as(body(retry)).isEqualTo(200);
        assertThat(statusOf(order)).isEqualTo("PAID");
        assertThat(ledgerOf(order)).containsExactly("EARN:250");
    }

    @Test
    void gatewayServerErrorKeepsOrderCreated() {
        long menu = createMenu("5xx 메뉴", 5_000, 10);
        String order = createOrder(null, 0, item(menu, 1));
        TOSS.respond(500, """
                {"code":"FAILED_INTERNAL_SYSTEM_PROCESSING","message":"내부 오류"}""");

        assertProblem(post("/api/payments/toss/confirm", confirmJson("pk_500", order, 5_000)), 502,
                "PAYMENT_GATEWAY_ERROR");
        assertThat(statusOf(order)).isEqualTo("CREATED");
    }

    @Test
    void repeatedConfirmIsIdempotent() {
        long menu = createMenu("중복 확인", 4_000, 10);
        long member = createMember(0);
        String order = createOrder(member, 0, item(menu, 1));
        String json = confirmJson("pk_twice", order, 4_000);

        assertThat(post("/api/payments/toss/confirm", json).getResponse().getStatus()).isEqualTo(200);
        var again = post("/api/payments/toss/confirm", json);

        assertThat(again.getResponse().getStatus()).isEqualTo(200);
        assertThat((String) json(again, "$.status")).isEqualTo("PAID");
        assertThat(TOSS.calls()).isEqualTo(1);
        assertThat(stockOf(menu)).isEqualTo(9);
        assertThat(ledgerOf(order)).containsExactly("EARN:200");

        // a different payment key on a paid order is not accepted
        assertProblem(post("/api/payments/toss/confirm", confirmJson("pk_other", order, 4_000)), 409,
                "ORDER_NOT_PAYABLE");
    }

    @Test
    void concurrentConfirmsSettleOnce() throws Exception {
        long menu = createMenu("동시 확인", 3_000, 10);
        long member = createMember(500);
        String order = createOrder(member, 500, item(menu, 2));
        TossConfirmRequest request = new TossConfirmRequest("pk_concurrent", order, 5_500);
        TOSS.delay(300);

        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<OrderResponse>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                return paymentService.confirm(request);
            }));
        }
        start.countDown();
        List<String> statuses = new ArrayList<>();
        for (Future<OrderResponse> f : futures) {
            try {
                statuses.add(f.get(20, TimeUnit.SECONDS).status().name());
            } catch (java.util.concurrent.ExecutionException e) {
                statuses.add(e.getCause() instanceof ApiException api ? api.getErrorCode().name() : e.toString());
            }
        }
        pool.shutdown();

        assertThat(statuses).containsOnly("PAID");
        assertThat(statusOf(order)).isEqualTo("PAID");
        assertThat(stockOf(menu)).isEqualTo(8);
        assertThat(ledgerOf(order)).containsExactly("USE:-500", "EARN:275");
        assertThat(balanceOf(member)).isEqualTo(275);
    }

    @Test
    void confirmOnMissingOrCancelledOrder() {
        assertProblem(post("/api/payments/toss/confirm", confirmJson("pk_x", "SD20000101-999998", 1_000)), 404,
                "ORDER_NOT_FOUND");

        long menu = createMenu("취소 후 결제", 1_000, 10);
        String order = createOrder(null, 0, item(menu, 1));
        post("/api/orders/" + order + "/cancel", "");
        assertProblem(post("/api/payments/toss/confirm", confirmJson("pk_y", order, 1_000)), 409,
                "ORDER_NOT_PAYABLE");
        assertThat(TOSS.calls()).isZero();
    }

    @Test
    void confirmValidation() {
        assertProblem(post("/api/payments/toss/confirm", "{\"orderId\":\"SD1\",\"amount\":1}"), 400,
                "VALIDATION_FAILED");
    }

    @Test
    void failUrlMarksCreatedOrderFailed() {
        long menu = createMenu("실패 기록", 1_000, 10);
        String order = createOrder(null, 0, item(menu, 1));

        var result = post("/api/payments/toss/fail",
                "{\"orderId\":\"" + order + "\",\"code\":\"PAY_PROCESS_CANCELED\",\"message\":\"사용자가 결제를 취소했습니다\"}");

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat((String) json(result, "$.status")).isEqualTo("PAYMENT_FAILED");
        assertThat((String) json(result, "$.failureReason"))
                .isEqualTo("[PAY_PROCESS_CANCELED] 사용자가 결제를 취소했습니다");
        assertProblem(post("/api/payments/toss/fail", "{\"orderId\":\"SD20000101-999997\"}"), 404,
                "ORDER_NOT_FOUND");
    }
}
