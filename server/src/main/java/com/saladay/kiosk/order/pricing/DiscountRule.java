package com.saladay.kiosk.order.pricing;

import java.time.Instant;

import com.saladay.domain.discount.Discount;
import com.saladay.domain.discount.DiscountTargetType;
import com.saladay.domain.discount.DiscountType;

/** Discount as the pricing rules need it (no JPA). */
public record DiscountRule(Long id, String name, DiscountType type, int value, DiscountTargetType targetType,
                           Long targetMenuId, Long targetCategoryId, Instant startsAt, Instant endsAt,
                           boolean active, boolean stackable, int priority) {

    public static DiscountRule from(Discount d) {
        return new DiscountRule(d.getId(), d.getName(), d.getType(), d.getValue(), d.getTargetType(),
                d.getTargetMenu() == null ? null : d.getTargetMenu().getId(),
                d.getTargetCategory() == null ? null : d.getTargetCategory().getId(),
                d.getStartsAt(), d.getEndsAt(), d.isActive(), d.isStackable(), d.getPriority());
    }

    public boolean isApplicableAt(Instant now) {
        return active
                && (startsAt == null || !now.isBefore(startsAt))
                && (endsAt == null || now.isBefore(endsAt));
    }

    public boolean targets(PricedMenu menu) {
        return switch (targetType) {
            case ALL -> true;
            case CATEGORY -> targetCategoryId != null && targetCategoryId.equals(menu.categoryId());
            case MENU -> targetMenuId != null && targetMenuId.equals(menu.id());
        };
    }

    /** Discount for ONE unit of the menu's base price (options are never discounted). */
    int amountPerUnit(int basePrice) {
        return switch (type) {
            case PERCENT -> basePrice * value / 100;
            case FIXED_AMOUNT -> value;
        };
    }
}
