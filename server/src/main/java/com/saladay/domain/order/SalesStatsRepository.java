package com.saladay.domain.order;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Sales statistics as native PostgreSQL aggregates (nothing is loaded into entities).
 * <p>
 * Sales = orders in {@code PAID} or {@code COMPLETED}, by store business day, amount = {@code payable_amount}
 * (what the customer actually paid). Paid orders that were later cancelled are refunds and are reported
 * separately. Aliases are quoted so the projections get camelCase names.
 */
public interface SalesStatsRepository extends Repository<Order, Long> {

    interface Summary {
        long getOrderCount();
        long getSales();
        long getSubtotal();
        long getDiscount();
        long getPointsUsed();
        long getQuantity();
    }

    interface Refunds {
        long getRefundCount();
        long getRefundAmount();
    }

    interface Bucket {
        LocalDate getBucket();
        long getOrderCount();
        long getSales();
    }

    interface KeyedTotal {
        String getKey();
        long getOrderCount();
        long getSales();
    }

    interface NumberedTotal {
        int getNumber();
        long getOrderCount();
        long getSales();
    }

    interface MenuTotal {
        String getMenuName();
        long getQuantity();
        long getSales();
    }

    @Query(value = """
            SELECT count(*)                           AS "orderCount",
                   coalesce(sum(o.payable_amount), 0)  AS "sales",
                   coalesce(sum(o.subtotal_amount), 0) AS "subtotal",
                   coalesce(sum(o.discount_amount), 0) AS "discount",
                   coalesce(sum(o.points_used), 0)     AS "pointsUsed",
                   coalesce((SELECT sum(oi.quantity) FROM order_items oi
                             JOIN orders x ON x.id = oi.order_id
                             WHERE x.status IN ('PAID', 'COMPLETED')
                               AND x.business_date BETWEEN :from AND :to), 0) AS "quantity"
            FROM orders o
            WHERE o.status IN ('PAID', 'COMPLETED') AND o.business_date BETWEEN :from AND :to""",
            nativeQuery = true)
    Summary summary(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(value = """
            SELECT count(*) AS "refundCount", coalesce(sum(o.refunded_amount), 0) AS "refundAmount"
            FROM orders o
            WHERE o.status = 'CANCELLED' AND o.paid_at IS NOT NULL AND o.business_date BETWEEN :from AND :to""",
            nativeQuery = true)
    Refunds refunds(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** @param unit {@code day}, {@code week} (ISO, Monday) or {@code month} */
    @Query(value = """
            SELECT CAST(date_trunc(:unit, o.business_date) AS date) AS "bucket",
                   count(*) AS "orderCount", coalesce(sum(o.payable_amount), 0) AS "sales"
            FROM orders o
            WHERE o.status IN ('PAID', 'COMPLETED') AND o.business_date BETWEEN :from AND :to
            GROUP BY 1 ORDER BY 1""", nativeQuery = true)
    List<Bucket> trend(@Param("unit") String unit, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Lines grouped by the menu name snapshot, so deleted menus stay in the ranking. */
    @Query(value = """
            SELECT oi.menu_name AS "menuName", sum(oi.quantity) AS "quantity", sum(oi.line_total) AS "sales"
            FROM order_items oi JOIN orders o ON o.id = oi.order_id
            WHERE o.status IN ('PAID', 'COMPLETED') AND o.business_date BETWEEN :from AND :to
            GROUP BY oi.menu_name
            ORDER BY 2 DESC, 3 DESC, 1
            LIMIT :limit""", nativeQuery = true)
    List<MenuTotal> topMenus(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("limit") int limit);

    /** Hour of payment (0-23) in the store time zone. */
    @Query(value = """
            SELECT CAST(extract(hour FROM o.paid_at AT TIME ZONE :zone) AS integer) AS "number",
                   count(*) AS "orderCount", coalesce(sum(o.payable_amount), 0) AS "sales"
            FROM orders o
            WHERE o.status IN ('PAID', 'COMPLETED') AND o.business_date BETWEEN :from AND :to
            GROUP BY 1 ORDER BY 1""", nativeQuery = true)
    List<NumberedTotal> byHour(@Param("zone") String zone, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** ISO day of week of the business day: 1 = Monday ... 7 = Sunday. */
    @Query(value = """
            SELECT CAST(extract(isodow FROM o.business_date) AS integer) AS "number",
                   count(*) AS "orderCount", coalesce(sum(o.payable_amount), 0) AS "sales"
            FROM orders o
            WHERE o.status IN ('PAID', 'COMPLETED') AND o.business_date BETWEEN :from AND :to
            GROUP BY 1 ORDER BY 1""", nativeQuery = true)
    List<NumberedTotal> byWeekday(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(value = """
            SELECT coalesce(o.payment_method, '기타') AS "key",
                   count(*) AS "orderCount", coalesce(sum(o.payable_amount), 0) AS "sales"
            FROM orders o
            WHERE o.status IN ('PAID', 'COMPLETED') AND o.business_date BETWEEN :from AND :to
            GROUP BY 1 ORDER BY 3 DESC, 1""", nativeQuery = true)
    List<KeyedTotal> byPaymentMethod(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
