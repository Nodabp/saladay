package com.saladay.domain.point;

import java.time.Instant;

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
import jakarta.persistence.Table;

import org.hibernate.annotations.CreationTimestamp;

import com.saladay.domain.member.Member;
import com.saladay.domain.order.Order;

/** Append-only point ledger entry; a member's balance is the sum of {@code amount}. */
@Entity
@Table(name = "point_transactions")
public class PointTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 20)
    private PointTransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PointSource source;

    /** Signed amount: positive adds to the balance, negative subtracts. */
    @Column(nullable = false)
    private int amount;

    private String description;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PointTransaction() {
    }

    public PointTransaction(Member member, Order order, PointTransactionType type, PointSource source,
                            int amount, String description, Instant expiresAt) {
        validateSign(type, amount);
        this.member = member;
        this.order = order;
        this.type = type;
        this.source = source;
        this.amount = amount;
        this.description = description;
        this.expiresAt = expiresAt;
    }

    static void validateSign(PointTransactionType type, int amount) {
        boolean ok = switch (type) {
            case EARN -> amount > 0;
            case USE, EXPIRE -> amount < 0;
            case ADJUST -> amount != 0;
        };
        if (!ok) {
            throw new IllegalArgumentException("invalid amount " + amount + " for " + type);
        }
    }

    public Long getId() { return id; }
    public Member getMember() { return member; }
    public Order getOrder() { return order; }
    public PointTransactionType getType() { return type; }
    public PointSource getSource() { return source; }
    public int getAmount() { return amount; }
    public String getDescription() { return description; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
}
