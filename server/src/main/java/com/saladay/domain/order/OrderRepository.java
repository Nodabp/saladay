package com.saladay.domain.order;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {

    /** Row lock by id (admin status changes). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    /** Orders of one business day in the given statuses, oldest pickup number first. */
    List<Order> findByBusinessDateAndStatusInOrderByPickupNumberAsc(LocalDate businessDate,
                                                                    Collection<OrderStatus> statuses);

    List<Order> findTop20ByMemberIdOrderByIdDesc(Long memberId);

    long countByBusinessDateAndStatus(LocalDate businessDate, OrderStatus status);

    Optional<Order> findByOrderNumber(String orderNumber);

    /** Row lock ({@code SELECT ... FOR UPDATE}): serialises payment results for one order. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.orderNumber = :orderNumber")
    Optional<Order> findByOrderNumberForUpdate(@Param("orderNumber") String orderNumber);

    /**
     * Records the payment key of a confirm in progress and touches {@code updated_at},
     * so the expiry job leaves the order alone while the gateway call runs.
     * Deliberately does not bump {@code version}.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Order o set o.paymentKey = :paymentKey, o.updatedAt = :now
            where o.id = :id and o.status = com.saladay.domain.order.OrderStatus.CREATED""")
    int markPaymentInProgress(@Param("id") Long id, @Param("paymentKey") String paymentKey,
                              @Param("now") Instant now);

    /**
     * Cancels unpaid orders created before {@code cutoff}. Orders with a confirm in progress
     * (payment key set and touched after the cutoff) are skipped.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Order o
               set o.status = com.saladay.domain.order.OrderStatus.CANCELLED,
                   o.cancelledAt = :now, o.updatedAt = :now,
                   o.failureReason = :reason, o.version = o.version + 1
             where o.status = com.saladay.domain.order.OrderStatus.CREATED
               and o.createdAt < :cutoff
               and (o.paymentKey is null or o.updatedAt < :cutoff)""")
    int cancelUnpaidCreatedBefore(@Param("cutoff") Instant cutoff, @Param("now") Instant now,
                                  @Param("reason") String reason);
}
