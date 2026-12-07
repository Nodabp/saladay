package com.saladay.domain.order;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import com.saladay.domain.common.BaseTimeEntity;
import com.saladay.domain.member.Member;

/**
 * Kiosk order. Amounts are KRW: {@code payable = subtotal - discount - pointsUsed}.
 * Prices are computed by {@code PricingService}; this entity guards the state transitions.
 */
@Entity
@Table(name = "orders")
public class Order extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Public order id, also sent to the payment provider as its orderId. */
    @Column(name = "order_number", nullable = false, length = 64)
    private String orderNumber;

    /** Store business day (store time zone) the pickup number belongs to. */
    @Column(name = "business_date", nullable = false)
    private LocalDate businessDate;

    /** Per business day increasing number shown on the completion screen. */
    @Column(name = "pickup_number", nullable = false)
    private int pickupNumber;

    /** "first menu 외 N건", also sent to the payment provider. */
    @Column(name = "order_name", nullable = false, length = 120)
    private String orderName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.CREATED;

    @Column(name = "subtotal_amount", nullable = false)
    private int subtotalAmount;

    @Column(name = "discount_amount", nullable = false)
    private int discountAmount;

    @Column(name = "points_used", nullable = false)
    private int pointsUsed;

    @Column(name = "payable_amount", nullable = false)
    private int payableAmount;

    @Column(name = "payment_key", length = 200)
    private String paymentKey;

    @Column(name = "payment_method", length = 50)
    private String paymentMethod;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancel_reason", length = 200)
    private String cancelReason;

    /** Amount refunded through the payment provider when a paid order was cancelled. */
    @Column(name = "refunded_amount", nullable = false)
    private int refundedAmount;

    @Version
    @Column(nullable = false)
    private long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
    }

    /** For unit tests of the state machine (no pickup number / name). */
    Order(String orderNumber, Member member, int subtotalAmount, int discountAmount, int pointsUsed) {
        this(orderNumber, null, 0, orderNumber, member, subtotalAmount, discountAmount, pointsUsed);
    }

    public Order(String orderNumber, LocalDate businessDate, int pickupNumber, String orderName, Member member,
                 int subtotalAmount, int discountAmount, int pointsUsed) {
        if (subtotalAmount < 0 || discountAmount < 0 || pointsUsed < 0) {
            throw new IllegalArgumentException("amounts must be >= 0");
        }
        int payable = subtotalAmount - discountAmount - pointsUsed;
        if (payable < 0) {
            throw new IllegalArgumentException("discount and points exceed subtotal");
        }
        this.orderNumber = orderNumber;
        this.businessDate = businessDate;
        this.pickupNumber = pickupNumber;
        this.orderName = orderName;
        this.member = member;
        this.subtotalAmount = subtotalAmount;
        this.discountAmount = discountAmount;
        this.pointsUsed = pointsUsed;
        this.payableAmount = payable;
    }

    public void addItem(OrderItem item) {
        items.add(item);
        item.assignTo(this);
    }

    public void markPaid(String paymentKey, String paymentMethod, Instant at) {
        transitionTo(OrderStatus.PAID);
        this.paymentKey = paymentKey;
        this.paymentMethod = paymentMethod;
        this.paidAt = at;
    }

    public void markPaymentFailed(String reason) {
        transitionTo(OrderStatus.PAYMENT_FAILED);
        this.failureReason = reason != null && reason.length() > 500 ? reason.substring(0, 500) : reason;
    }

    /** Whether this order is already paid (or later) with the given payment key. */
    public boolean isPaidWith(String paymentKey) {
        return paymentKey != null && paymentKey.equals(this.paymentKey)
                && (status == OrderStatus.PAID || status == OrderStatus.COMPLETED);
    }

    public void complete(Instant at) {
        transitionTo(OrderStatus.COMPLETED);
        this.completedAt = at;
    }

    public void cancel(Instant at) {
        transitionTo(OrderStatus.CANCELLED);
        this.cancelledAt = at;
    }

    /** Admin cancel of a PAID order; {@code refundedAmount} is what the provider gave back. */
    public void cancelPaid(String reason, int refundedAmount, Instant at) {
        if (status != OrderStatus.PAID) {
            throw new IllegalStateException("order " + orderNumber + " is " + status + ", not PAID");
        }
        if (refundedAmount < 0 || refundedAmount > payableAmount) {
            throw new IllegalArgumentException("invalid refunded amount " + refundedAmount);
        }
        cancel(at);
        this.cancelReason = reason != null && reason.length() > 200 ? reason.substring(0, 200) : reason;
        this.refundedAmount = refundedAmount;
    }

    private void transitionTo(OrderStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalStateException("order " + orderNumber + ": " + status + " -> " + target + " not allowed");
        }
        this.status = target;
    }

    public Long getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public LocalDate getBusinessDate() { return businessDate; }
    public int getPickupNumber() { return pickupNumber; }
    public String getOrderName() { return orderName; }
    public Member getMember() { return member; }
    public OrderStatus getStatus() { return status; }
    public int getSubtotalAmount() { return subtotalAmount; }
    public int getDiscountAmount() { return discountAmount; }
    public int getPointsUsed() { return pointsUsed; }
    public int getPayableAmount() { return payableAmount; }
    public String getPaymentKey() { return paymentKey; }
    public String getPaymentMethod() { return paymentMethod; }
    public String getFailureReason() { return failureReason; }
    public Instant getPaidAt() { return paidAt; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public String getCancelReason() { return cancelReason; }
    public int getRefundedAmount() { return refundedAmount; }
    public long getVersion() { return version; }
    public List<OrderItem> getItems() { return Collections.unmodifiableList(items); }
}
