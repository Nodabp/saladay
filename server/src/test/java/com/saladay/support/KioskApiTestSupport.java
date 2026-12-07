package com.saladay.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Full application against PostgreSQL with the Toss API replaced by {@link TossStubServer}.
 * All subclasses share one Spring context. Each test creates its own menus / members, so the
 * order of tests and the seed catalogue do not matter.
 */
@SpringBootTest(properties = {
        "app.order.expiry-job-enabled=false",
        "app.point.expiry-job-enabled=false",
        "app.toss.secret-key=test_sk_dummy",
        "app.toss.read-timeout=1s",
        "app.toss.connect-timeout=1s",
        "app.storage.root=build/test-uploads"
})
@AutoConfigureMockMvc
public abstract class KioskApiTestSupport extends PostgresContainerSupport {

    protected static final TossStubServer TOSS = TossStubServer.start();
    private static final AtomicInteger SEQ = new AtomicInteger((int) (System.nanoTime() % 1_000_000));

    @DynamicPropertySource
    static void tossProperties(DynamicPropertyRegistry registry) {
        registry.add("app.toss.base-url", TOSS::baseUrl);
    }

    @Autowired
    protected MockMvcTester mvc;

    @Autowired
    protected JdbcClient jdbc;

    @BeforeEach
    void resetToss() {
        TOSS.reset();
    }

    // ------------------------------------------------------------------ test data

    protected long testCategoryId() {
        jdbc.sql("INSERT INTO categories (name, sort_order) VALUES ('테스트', 99) ON CONFLICT (name) DO NOTHING")
                .update();
        return jdbc.sql("SELECT id FROM categories WHERE name = '테스트'").query(Long.class).single();
    }

    /** New active menu in the test category with the given stock. */
    protected long createMenu(String name, int price, int stock) {
        long menuId = jdbc.sql("INSERT INTO menus (category_id, name, price) VALUES (:c, :n, :p) RETURNING id")
                .param("c", testCategoryId()).param("n", name + "-" + SEQ.incrementAndGet()).param("p", price)
                .query(Long.class).single();
        jdbc.sql("INSERT INTO menu_inventories (menu_id, stock_quantity) VALUES (:m, :s)")
                .param("m", menuId).param("s", stock).update();
        return menuId;
    }

    protected long createOption(long menuId, String name, String type, int extraPrice, boolean required,
                                int maxQuantity) {
        return jdbc.sql("""
                        INSERT INTO menu_options (menu_id, name, option_type, extra_price, required, max_quantity)
                        VALUES (:m, :n, :t, :p, :r, :q) RETURNING id""")
                .param("m", menuId).param("n", name).param("t", type).param("p", extraPrice)
                .param("r", required).param("q", maxQuantity)
                .query(Long.class).single();
    }

    protected int stockOf(long menuId) {
        return jdbc.sql("SELECT stock_quantity FROM menu_inventories WHERE menu_id = :m").param("m", menuId)
                .query(Integer.class).single();
    }

    protected String uniquePhone() {
        return "010" + String.format("%08d", SEQ.incrementAndGet() % 100_000_000);
    }

    /** New member with an optional starting balance (one ADJUST ledger row). */
    protected long createMember(int points) {
        long memberId = jdbc.sql("INSERT INTO members (phone_number) VALUES (:p) RETURNING id")
                .param("p", uniquePhone()).query(Long.class).single();
        if (points > 0) {
            jdbc.sql("""
                            INSERT INTO point_transactions (member_id, transaction_type, source, amount, description)
                            VALUES (:m, 'ADJUST', 'ADMIN', :a, 'test')""")
                    .param("m", memberId).param("a", points).update();
        }
        return memberId;
    }

    protected int balanceOf(long memberId) {
        return jdbc.sql("SELECT coalesce(sum(amount), 0) FROM point_transactions WHERE member_id = :m")
                .param("m", memberId).query(Integer.class).single();
    }

    // ------------------------------------------------------------------ HTTP helpers

    protected MvcTestResult post(String uri, String json) {
        return mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    protected MvcTestResult get(String uri) {
        return mvc.get().uri(uri).exchange();
    }

    protected static String body(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    protected static <T> T json(MvcTestResult result, String path) {
        return JsonPath.read(body(result), path);
    }

    /** Asserts a ProblemDetail response with the given status and {@code code}. */
    protected static void assertProblem(MvcTestResult result, int status, String code) {
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(status);
        assertThat(result.getResponse().getContentType()).startsWith("application/problem+json");
        assertThat((String) json(result, "$.code")).isEqualTo(code);
    }

    protected static String orderJson(Long memberId, int points, String itemsJson) {
        return "{\"memberId\":" + memberId + ",\"pointsToUse\":" + points + ",\"items\":[" + itemsJson + "]}";
    }

    protected static String item(long menuId, int quantity) {
        return "{\"menuId\":" + menuId + ",\"quantity\":" + quantity + ",\"options\":[]}";
    }

    protected static String item(long menuId, int quantity, long optionId, int optionQuantity) {
        return "{\"menuId\":" + menuId + ",\"quantity\":" + quantity + ",\"options\":[{\"optionId\":" + optionId
                + ",\"quantity\":" + optionQuantity + "}]}";
    }

    /** Creates a CREATED (or PAID if nothing to pay) order and returns its order number. */
    protected String createOrder(Long memberId, int points, String itemsJson) {
        MvcTestResult result = post("/api/orders", orderJson(memberId, points, itemsJson));
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(201);
        return json(result, "$.orderNumber");
    }

    protected String statusOf(String orderNumber) {
        return jdbc.sql("SELECT status FROM orders WHERE order_number = :n").param("n", orderNumber)
                .query(String.class).single();
    }
}
