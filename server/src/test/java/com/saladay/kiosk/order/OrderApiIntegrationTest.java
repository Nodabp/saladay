package com.saladay.kiosk.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.saladay.support.KioskApiTestSupport;

class OrderApiIntegrationTest extends KioskApiTestSupport {

    @Autowired
    OrderService orderService;

    private long orderCount() {
        return jdbc.sql("SELECT count(*) FROM orders").query(Long.class).single();
    }

    @Test
    void quoteComputesPricesAndStoresNothing() {
        long salad = createMenu("견적 샐러드", 8_000, 10);
        long topping = createOption(salad, "아보카도", "TOPPING", 1_000, false, 2);
        jdbc.sql("""
                        INSERT INTO discounts (name, discount_type, discount_value, target_type, target_menu_id)
                        VALUES ('견적 할인', 'PERCENT', 10, 'MENU', :m)""")
                .param("m", salad).update();
        long member = createMember(1_000);
        long before = orderCount();

        var result = post("/api/orders/quote", orderJson(member, 500, item(salad, 2, topping, 2)));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        assertThat((Integer) json(result, "$.subtotalAmount")).isEqualTo(20_000);   // (8000 + 2000) x 2
        assertThat((Integer) json(result, "$.discountAmount")).isEqualTo(1_600);    // 800 x 2
        assertThat((Integer) json(result, "$.pointsUsed")).isEqualTo(500);
        assertThat((Integer) json(result, "$.payableAmount")).isEqualTo(17_900);
        assertThat((Integer) json(result, "$.availablePoints")).isEqualTo(1_000);
        assertThat((Integer) json(result, "$.lines[0].optionsPrice")).isEqualTo(2_000);
        assertThat((Integer) json(result, "$.lines[0].lineTotal")).isEqualTo(18_400);
        assertThat((String) json(result, "$.lines[0].discounts[0].name")).isEqualTo("견적 할인");
        assertThat((String) json(result, "$.orderName")).startsWith("견적 샐러드");
        assertThat(orderCount()).isEqualTo(before);
    }

    @Test
    void createStoresCreatedOrderWithSnapshotsAndPickupNumber() {
        long salad = createMenu("주문 샐러드", 7_000, 10);
        long size = createOption(salad, "라지", "SIZE", 1_500, true, 1);
        long drink = createMenu("주문 음료", 1_500, 10);

        var result = post("/api/orders", orderJson(null, 0, item(salad, 1, size, 1) + "," + item(drink, 2)));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(201);
        String orderNumber = json(result, "$.orderNumber");
        assertThat(orderNumber).matches("SD[0-9]{8}-[0-9]{6}");
        assertThat(result.getResponse().getHeader("Location")).isEqualTo("/api/orders/" + orderNumber);
        assertThat((String) json(result, "$.status")).isEqualTo("CREATED");
        assertThat((Integer) json(result, "$.payableAmount")).isEqualTo(8_500 + 3_000);
        assertThat((String) json(result, "$.orderName")).endsWith(" 외 1건");
        assertThat((Integer) json(result, "$.quote.subtotalAmount")).isEqualTo(11_500);
        int pickup = json(result, "$.pickupNumber");
        assertThat(orderNumber).endsWith(String.format("%06d", pickup));

        // stock is only taken when the order is paid
        assertThat(stockOf(salad)).isEqualTo(10);
        List<Integer> optionPrices = jdbc.sql("""
                        SELECT oio.extra_price FROM order_item_options oio
                        JOIN order_items oi ON oi.id = oio.order_item_id
                        JOIN orders o ON o.id = oi.order_id WHERE o.order_number = :n""")
                .param("n", orderNumber).query(Integer.class).list();
        assertThat(optionPrices).containsExactly(1_500);

        var fetched = get("/api/orders/" + orderNumber);
        assertThat(fetched.getResponse().getStatus()).isEqualTo(200);
        assertThat((Integer) json(fetched, "$.pickupNumber")).isEqualTo(pickup);
        assertThat((String) json(fetched, "$.status")).isEqualTo("CREATED");
        assertThat((Object) json(fetched, "$.failureReason")).isNull();

        String next = createOrder(null, 0, item(drink, 1));
        int nextPickup = jdbc.sql("SELECT pickup_number FROM orders WHERE order_number = :n").param("n", next)
                .query(Integer.class).single();
        assertThat(nextPickup).isGreaterThan(pickup);
    }

    @Test
    void unavailableMenusAreRejected() {
        long soldOut = createMenu("품절", 1_000, 0);
        long manual = createMenu("수동 품절", 1_000, 10);
        jdbc.sql("UPDATE menu_inventories SET sold_out_manually = true WHERE menu_id = :m").param("m", manual).update();
        long inactive = createMenu("비활성", 1_000, 10);
        jdbc.sql("UPDATE menus SET active = false WHERE id = :m").param("m", inactive).update();
        long few = createMenu("소량", 1_000, 2);

        var result = post("/api/orders", orderJson(null, 0, item(soldOut, 1)));
        assertProblem(result, 409, "MENU_UNAVAILABLE");
        assertThat(((Number) json(result, "$.menuId")).longValue()).isEqualTo(soldOut);
        assertProblem(post("/api/orders", orderJson(null, 0, item(manual, 1))), 409, "MENU_UNAVAILABLE");
        assertProblem(post("/api/orders", orderJson(null, 0, item(inactive, 1))), 409, "MENU_UNAVAILABLE");
        assertProblem(post("/api/orders", orderJson(null, 0, item(few, 3))), 409, "MENU_UNAVAILABLE");
        assertProblem(post("/api/orders/quote", orderJson(null, 0, item(999_999, 1))), 409, "MENU_UNAVAILABLE");
    }

    @Test
    void optionRulesAreEnforced() {
        long salad = createMenu("옵션 샐러드", 7_000, 10);
        long regular = createOption(salad, "레귤러", "SIZE", 0, true, 1);
        long cheese = createOption(salad, "치즈", "TOPPING", 500, false, 2);
        long other = createMenu("다른 메뉴", 1_000, 10);
        long otherOption = createOption(other, "다른 옵션", "EXTRA", 0, false, 1);

        assertProblem(post("/api/orders", orderJson(null, 0, item(salad, 1, cheese, 1))), 400,
                "REQUIRED_OPTION_MISSING");
        assertProblem(post("/api/orders", orderJson(null, 0, item(salad, 1, otherOption, 1))), 400,
                "INVALID_OPTION");
        String overMax = "{\"menuId\":" + salad + ",\"quantity\":1,\"options\":[{\"optionId\":" + regular
                + ",\"quantity\":1},{\"optionId\":" + cheese + ",\"quantity\":3}]}";
        assertProblem(post("/api/orders", orderJson(null, 0, overMax)), 400, "INVALID_OPTION");
        assertThat(post("/api/orders/quote", orderJson(null, 0, item(salad, 1, regular, 1))).getResponse()
                .getStatus()).isEqualTo(200);
    }

    @Test
    void requestShapeErrors() {
        long menu = createMenu("형식", 1_000, 10);
        assertProblem(post("/api/orders", orderJson(null, 0, "")), 400, "EMPTY_CART");
        assertProblem(post("/api/orders", "{\"pointsToUse\":0}"), 400, "EMPTY_CART");
        var zeroQuantity = post("/api/orders", orderJson(null, 0, item(menu, 0)));
        assertProblem(zeroQuantity, 400, "VALIDATION_FAILED");
        assertThat((String) json(zeroQuantity, "$.errors[0].field")).isEqualTo("items[0].quantity");
        assertProblem(post("/api/orders", orderJson(null, 0, item(menu, 100))), 400, "VALIDATION_FAILED");
        assertProblem(post("/api/orders", orderJson(null, -1, item(menu, 1))), 400, "VALIDATION_FAILED");
    }

    @Test
    void pointRulesAreEnforced() {
        long menu = createMenu("포인트 메뉴", 3_000, 10);
        long member = createMember(1_000);

        assertProblem(post("/api/orders", orderJson(null, 100, item(menu, 1))), 400, "INSUFFICIENT_POINTS");
        assertProblem(post("/api/orders", orderJson(member, 1_001, item(menu, 1))), 400, "INSUFFICIENT_POINTS");
        assertProblem(post("/api/orders", orderJson(999_999L, 0, item(menu, 1))), 404, "MEMBER_NOT_FOUND");
        // points are only deducted at PAID
        createOrder(member, 1_000, item(menu, 1));
        assertThat(balanceOf(member)).isEqualTo(1_000);
    }

    @Test
    void orderFullyPaidWithPointsIsPaidImmediately() {
        long menu = createMenu("포인트 전액", 2_000, 5);
        long member = createMember(5_000);

        var result = post("/api/orders", orderJson(member, 4_000, item(menu, 2)));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(201);
        assertThat((String) json(result, "$.status")).isEqualTo("PAID");
        assertThat((Integer) json(result, "$.payableAmount")).isZero();
        String orderNumber = json(result, "$.orderNumber");
        assertThat(stockOf(menu)).isEqualTo(3);
        assertThat(balanceOf(member)).isEqualTo(1_000);
        List<String> ledger = jdbc.sql("""
                        SELECT p.transaction_type || ':' || p.amount FROM point_transactions p
                        JOIN orders o ON o.id = p.order_id WHERE o.order_number = :n ORDER BY p.id""")
                .param("n", orderNumber).query(String.class).list();
        assertThat(ledger).containsExactly("USE:-4000");   // nothing paid in cash -> nothing earned
        assertThat(jdbc.sql("SELECT payment_method FROM orders WHERE order_number = :n").param("n", orderNumber)
                .query(String.class).single()).isEqualTo("POINT");
    }

    @Test
    void cancelRules() {
        long menu = createMenu("취소 메뉴", 1_000, 10);
        long member = createMember(1_000);

        String created = createOrder(null, 0, item(menu, 1));
        var cancelled = post("/api/orders/" + created + "/cancel", "");
        assertThat(cancelled.getResponse().getStatus()).isEqualTo(200);
        assertThat((String) json(cancelled, "$.status")).isEqualTo("CANCELLED");
        assertThat(post("/api/orders/" + created + "/cancel", "").getResponse().getStatus()).isEqualTo(200);

        String failed = createOrder(null, 0, item(menu, 1));
        post("/api/payments/toss/fail", "{\"orderId\":\"" + failed + "\",\"code\":\"PAY_PROCESS_CANCELED\"}");
        assertThat(statusOf(failed)).isEqualTo("PAYMENT_FAILED");
        assertThat((String) json(post("/api/orders/" + failed + "/cancel", ""), "$.status")).isEqualTo("CANCELLED");

        String paid = createOrder(member, 1_000, item(menu, 1));
        assertThat(statusOf(paid)).isEqualTo("PAID");
        assertProblem(post("/api/orders/" + paid + "/cancel", ""), 409, "ORDER_NOT_CANCELLABLE");

        assertProblem(post("/api/orders/SD20000101-999999/cancel", ""), 404, "ORDER_NOT_FOUND");
        assertProblem(get("/api/orders/SD20000101-999999"), 404, "ORDER_NOT_FOUND");
    }

    @Test
    void expiryJobCancelsOnlyStaleUnpaidOrders() {
        long menu = createMenu("만료 메뉴", 1_000, 10);
        String stale = createOrder(null, 0, item(menu, 1));
        String fresh = createOrder(null, 0, item(menu, 1));
        String staleButPaying = createOrder(null, 0, item(menu, 1));
        jdbc.sql("UPDATE orders SET created_at = now() - interval '31 minutes', updated_at = now() - interval "
                        + "'31 minutes' WHERE order_number = :n")
                .param("n", stale).update();
        // a confirm started a minute ago: payment key recorded, updated_at touched
        jdbc.sql("UPDATE orders SET created_at = now() - interval '40 minutes', payment_key = :k, "
                        + "updated_at = now() - interval '1 minute' WHERE order_number = :n")
                .param("k", "pk-" + staleButPaying).param("n", staleButPaying).update();

        int expired = orderService.expireUnpaidOrders();

        assertThat(expired).isGreaterThanOrEqualTo(1);
        assertThat(statusOf(stale)).isEqualTo("CANCELLED");
        assertThat(statusOf(fresh)).isEqualTo("CREATED");
        assertThat(statusOf(staleButPaying)).isEqualTo("CREATED");
        assertThat((String) json(get("/api/orders/" + stale), "$.failureReason")).contains("자동 취소");
    }
}
