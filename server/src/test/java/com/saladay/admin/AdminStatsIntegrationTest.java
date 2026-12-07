package com.saladay.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.saladay.admin.stats.AdminStatsService;
import com.saladay.admin.stats.AdminStatsService.Bar;
import com.saladay.admin.stats.StatsSearch.Unit;

/**
 * Statistics over orders inserted directly with business days far in the past, so orders made
 * by other tests (today) never fall into the queried ranges.
 */
class AdminStatsIntegrationTest extends AdminTestSupport {

    @Autowired
    AdminStatsService stats;

    private record Line(String menu, int quantity, int unitPrice) {
    }

    private long insertOrder(LocalDate day, int pickup, String status, int subtotal, int discount, int points,
                             String method, Instant paidAt, Line... lines) {
        int payable = subtotal - discount - points;
        boolean paid = paidAt != null;
        long id = jdbc.sql("""
                        INSERT INTO orders (order_number, business_date, pickup_number, order_name, status,
                            subtotal_amount, discount_amount, points_used, payable_amount, payment_method, paid_at,
                            completed_at, cancelled_at, refunded_amount, created_at, updated_at)
                        VALUES (:no, :day, :pickup, 'stats', :status, :subtotal, :discount, :points, :payable,
                            :method, :paidAt, :completedAt, :cancelledAt, :refunded, :created, :created)
                        RETURNING id""")
                .param("no", "ST-" + UUID.randomUUID()).param("day", day).param("pickup", pickup)
                .param("status", status).param("subtotal", subtotal).param("discount", discount)
                .param("points", points).param("payable", payable).param("method", method)
                .param("paidAt", paidAt == null ? null : java.sql.Timestamp.from(paidAt))
                .param("completedAt", "COMPLETED".equals(status) ? java.sql.Timestamp.from(paidAt) : null)
                .param("cancelledAt", "CANCELLED".equals(status) ? java.sql.Timestamp.from(Instant.now()) : null)
                .param("refunded", "CANCELLED".equals(status) && paid ? payable : 0)
                .param("created", java.sql.Timestamp.from(paidAt != null ? paidAt : Instant.now()))
                .query(Long.class).single();
        for (Line line : lines) {
            jdbc.sql("""
                            INSERT INTO order_items (order_id, menu_id, menu_name, unit_price, quantity, line_total)
                            VALUES (:o, NULL, :n, :p, :q, :t)""")
                    .param("o", id).param("n", line.menu()).param("p", line.unitPrice()).param("q", line.quantity())
                    .param("t", line.unitPrice() * line.quantity()).update();
        }
        return id;
    }

    private static Instant kst(String localDateTime) {
        return java.time.LocalDateTime.parse(localDateTime).atZone(java.time.ZoneId.of("Asia/Seoul")).toInstant();
    }

    @Test
    void salesCountOnlyPaidAndCompletedAndRefundsAreSeparate() {
        LocalDate day = LocalDate.of(2001, 3, 5);
        insertOrder(day, 1, "PAID", 10_000, 0, 0, "카드", kst("2001-03-05T12:10:00"), new Line("시저", 1, 10_000));
        insertOrder(day, 2, "COMPLETED", 20_000, 1_000, 500, "간편결제", kst("2001-03-05T12:40:00"),
                new Line("시저", 2, 7_000), new Line("콥", 1, 6_000));
        insertOrder(day, 3, "CANCELLED", 8_000, 0, 0, "카드", kst("2001-03-05T13:00:00"), new Line("콥", 1, 8_000));
        insertOrder(day, 4, "CREATED", 5_000, 0, 0, null, null, new Line("시저", 1, 5_000));
        insertOrder(day, 5, "PAYMENT_FAILED", 5_000, 0, 0, null, null, new Line("시저", 1, 5_000));
        insertOrder(day, 6, "CANCELLED", 5_000, 0, 0, null, null, new Line("시저", 1, 5_000));

        var r = stats.report(day, day, Unit.DAY);

        assertThat(r.orderCount()).isEqualTo(2);
        assertThat(r.sales()).isEqualTo(10_000 + 18_500);
        assertThat(r.average()).isEqualTo(14_250);
        assertThat(r.quantity()).isEqualTo(4);
        assertThat(r.subtotal()).isEqualTo(30_000);
        assertThat(r.discount()).isEqualTo(1_000);
        assertThat(r.pointsUsed()).isEqualTo(500);
        assertThat(r.refundCount()).isEqualTo(1);
        assertThat(r.refundAmount()).isEqualTo(8_000);
        assertThat(r.menus()).extracting(m -> m.menuName(), m -> m.quantity(), m -> m.sales())
                .containsExactly(tuple("시저", 3L, 24_000L), tuple("콥", 1L, 6_000L));
        assertThat(r.paymentMethods()).extracting(Bar::label, Bar::orderCount, Bar::sales)
                .containsExactly(tuple("간편결제", 1L, 18_500L), tuple("카드", 1L, 10_000L));
        assertThat(r.hours()).extracting(Bar::label, Bar::orderCount).containsExactly(tuple("12시", 2L));
        assertThat(r.weekdays()).extracting(Bar::label).containsExactly("월", "화", "수", "목", "금", "토", "일");
        assertThat(r.weekdays().getFirst().sales()).isEqualTo(28_500);   // 2001-03-05 was a Monday
    }

    @Test
    void businessDayAndHourUseTheStoreTimeZone() {
        // 23:30 KST belongs to 2002-06-10; 00:10 KST the next morning belongs to 2002-06-11.
        insertOrder(LocalDate.of(2002, 6, 10), 1, "PAID", 7_000, 0, 0, "카드", kst("2002-06-10T23:30:00"),
                new Line("야식", 1, 7_000));
        insertOrder(LocalDate.of(2002, 6, 11), 1, "PAID", 9_000, 0, 0, "카드", kst("2002-06-11T00:10:00"),
                new Line("야식", 1, 9_000));

        var r = stats.report(LocalDate.of(2002, 6, 10), LocalDate.of(2002, 6, 10), Unit.DAY);

        assertThat(r.sales()).isEqualTo(7_000);
        assertThat(r.hours()).extracting(Bar::label).containsExactly("23시");
        var both = stats.report(LocalDate.of(2002, 6, 10), LocalDate.of(2002, 6, 11), Unit.DAY);
        assertThat(both.hours()).extracting(Bar::label).first().isEqualTo("0시");
        assertThat(both.hours()).extracting(Bar::label).last().isEqualTo("23시");
    }

    @Test
    void trendFillsEmptyBucketsAndGroupsByWeekAndMonth() {
        insertOrder(LocalDate.of(2003, 1, 6), 1, "PAID", 10_000, 0, 0, "카드", kst("2003-01-06T12:00:00"),
                new Line("A", 1, 10_000));
        insertOrder(LocalDate.of(2003, 1, 8), 1, "COMPLETED", 4_000, 0, 0, "카드", kst("2003-01-08T12:00:00"),
                new Line("A", 1, 4_000));
        insertOrder(LocalDate.of(2003, 2, 3), 1, "PAID", 6_000, 0, 0, "카드", kst("2003-02-03T12:00:00"),
                new Line("A", 1, 6_000));

        var daily = stats.report(LocalDate.of(2003, 1, 6), LocalDate.of(2003, 1, 9), Unit.DAY);
        assertThat(daily.trend()).extracting(Bar::label, Bar::sales)
                .containsExactly(tuple("1/6", 10_000L), tuple("1/7", 0L), tuple("1/8", 4_000L), tuple("1/9", 0L));
        assertThat(daily.trend().getFirst().percent()).isEqualTo(100);
        assertThat(daily.trend().get(2).percent()).isEqualTo(40);

        var weekly = stats.report(LocalDate.of(2003, 1, 6), LocalDate.of(2003, 2, 3), Unit.WEEK);
        assertThat(weekly.trend()).hasSize(5);
        assertThat(weekly.trend().getFirst().sales()).isEqualTo(14_000);
        assertThat(weekly.trend().getLast().sales()).isEqualTo(6_000);

        var monthly = stats.report(LocalDate.of(2003, 1, 1), LocalDate.of(2003, 2, 28), Unit.MONTH);
        assertThat(monthly.trend()).extracting(Bar::label, Bar::sales)
                .containsExactly(tuple("3.1월", 14_000L), tuple("3.2월", 6_000L));
    }

    @Test
    void pointsOnlyOrdersCountAsOrdersWithoutSales() {
        LocalDate day = LocalDate.of(2004, 4, 4);
        insertOrder(day, 1, "PAID", 3_000, 0, 3_000, "POINT", kst("2004-04-04T15:00:00"), new Line("음료", 1, 3_000));

        var r = stats.report(day, day, Unit.DAY);

        assertThat(r.orderCount()).isEqualTo(1);
        assertThat(r.sales()).isZero();
        assertThat(r.pointsUsed()).isEqualTo(3_000);
        assertThat(r.paymentMethods()).extracting(Bar::label).containsExactly("포인트 전액");
    }

    @Test
    void statsPageRendersAndRejectsReversedRange() {
        insertOrder(LocalDate.of(2005, 5, 5), 1, "PAID", 12_345, 0, 0, "카드", kst("2005-05-05T11:00:00"),
                new Line("페이지 샐러드", 1, 12_345));

        var page = adminGet("/admin/stats?from=2005-05-01&to=2005-05-07&unit=DAY");
        assertThat(page.getResponse().getStatus()).as(body(page)).isEqualTo(200);
        assertThat(body(page)).contains("매출 통계").contains("12,345원").contains("페이지 샐러드").contains("5/5");

        var empty = adminGet("/admin/stats?from=1990-01-01&to=1990-01-31&unit=MONTH");
        assertThat(body(empty)).contains("이 기간에는 결제된 주문이 없습니다.");

        assertThat(adminGet("/admin/stats").getResponse().getStatus()).isEqualTo(200);

        var reversed = adminGet("/admin/stats?from=2005-05-07&to=2005-05-01");
        assertThat(flash(reversed, "error")).isEqualTo("시작일이 종료일보다 늦습니다.");
    }
}
