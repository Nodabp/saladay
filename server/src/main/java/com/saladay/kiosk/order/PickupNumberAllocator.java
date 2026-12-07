package com.saladay.kiosk.order;

import java.time.LocalDate;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Allocates the next pickup number of a business day with one atomic upsert on
 * {@code pickup_counters}. The counter row stays locked until the calling transaction ends,
 * so numbers are gap free for committed orders and never duplicated.
 */
@Component
class PickupNumberAllocator {

    private final JdbcClient jdbc;

    PickupNumberAllocator(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    int next(LocalDate businessDate) {
        return jdbc.sql("""
                        INSERT INTO pickup_counters (business_date, last_number) VALUES (:day, 1)
                        ON CONFLICT (business_date)
                        DO UPDATE SET last_number = pickup_counters.last_number + 1
                        RETURNING last_number""")
                .param("day", businessDate)
                .query(Integer.class)
                .single();
    }
}
