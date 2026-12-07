package com.saladay.domain.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.saladay.domain.discount.Discount;

/** Discount applied to one order line (amount in KRW, snapshot of discount name). */
@Entity
@Table(name = "applied_discounts")
public class AppliedDiscount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "discount_id")
    private Discount discount;

    @Column(name = "discount_name", nullable = false, length = 100)
    private String discountName;

    @Column(nullable = false)
    private int amount;

    protected AppliedDiscount() {
    }

    public AppliedDiscount(Discount discount, String discountName, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        this.discount = discount;
        this.discountName = discountName;
        this.amount = amount;
    }

    void assignTo(OrderItem orderItem) {
        this.orderItem = orderItem;
    }

    public Long getId() { return id; }
    public OrderItem getOrderItem() { return orderItem; }
    public Discount getDiscount() { return discount; }
    public String getDiscountName() { return discountName; }
    public int getAmount() { return amount; }
}
