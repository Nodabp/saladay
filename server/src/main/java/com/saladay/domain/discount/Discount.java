package com.saladay.domain.discount;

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

import com.saladay.domain.common.BaseTimeEntity;
import com.saladay.domain.menu.Category;
import com.saladay.domain.menu.Menu;

@Entity
@Table(name = "discounts")
public class Discount extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 20)
    private DiscountType type;

    @Column(name = "discount_value", nullable = false)
    private int value;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private DiscountTargetType targetType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_menu_id")
    private Menu targetMenu;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_category_id")
    private Category targetCategory;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private boolean stackable;

    /** Lower value is applied first. */
    @Column(nullable = false)
    private int priority;

    protected Discount() {
    }

    public Discount(String name, DiscountType type, int value, DiscountTargetType targetType, Menu targetMenu,
                    Category targetCategory, Instant startsAt, Instant endsAt, boolean active, boolean stackable,
                    int priority) {
        update(name, type, value, targetType, targetMenu, targetCategory, startsAt, endsAt, active, stackable, priority);
    }

    /** Admin edit; enforces the same rules as the {@code ck_discounts_*} constraints. */
    public void update(String name, DiscountType type, int value, DiscountTargetType targetType, Menu targetMenu,
                       Category targetCategory, Instant startsAt, Instant endsAt, boolean active, boolean stackable,
                       int priority) {
        if (value <= 0 || (type == DiscountType.PERCENT && value > 100)) {
            throw new IllegalArgumentException("invalid discount value " + value + " for " + type);
        }
        boolean targetOk = switch (targetType) {
            case ALL -> targetMenu == null && targetCategory == null;
            case CATEGORY -> targetMenu == null && targetCategory != null;
            case MENU -> targetMenu != null && targetCategory == null;
        };
        if (!targetOk) {
            throw new IllegalArgumentException("target does not match target type " + targetType);
        }
        if (startsAt != null && endsAt != null && !startsAt.isBefore(endsAt)) {
            throw new IllegalArgumentException("startsAt must be before endsAt");
        }
        this.name = name;
        this.type = type;
        this.value = value;
        this.targetType = targetType;
        this.targetMenu = targetMenu;
        this.targetCategory = targetCategory;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.active = active;
        this.stackable = stackable;
        this.priority = priority;
    }

    public boolean isApplicableAt(Instant now) {
        return active
                && (startsAt == null || !now.isBefore(startsAt))
                && (endsAt == null || now.isBefore(endsAt));
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public DiscountType getType() { return type; }
    public int getValue() { return value; }
    public DiscountTargetType getTargetType() { return targetType; }
    public Menu getTargetMenu() { return targetMenu; }
    public Category getTargetCategory() { return targetCategory; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public boolean isActive() { return active; }
    public boolean isStackable() { return stackable; }
    public int getPriority() { return priority; }
}
