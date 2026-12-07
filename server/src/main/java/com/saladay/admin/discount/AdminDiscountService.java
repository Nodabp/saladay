package com.saladay.admin.discount;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.common.config.AppProperties;
import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.discount.Discount;
import com.saladay.domain.discount.DiscountRepository;
import com.saladay.domain.discount.DiscountTargetType;
import com.saladay.domain.menu.Category;
import com.saladay.domain.menu.CategoryRepository;
import com.saladay.domain.menu.Menu;
import com.saladay.domain.menu.MenuRepository;

/** Discount policies read by the kiosk price calculation ({@code PricingService}). */
@Service
@Transactional
public class AdminDiscountService {

    private final DiscountRepository discounts;
    private final MenuRepository menus;
    private final CategoryRepository categories;
    private final ZoneId zone;
    private final Clock clock;

    public AdminDiscountService(DiscountRepository discounts, MenuRepository menus, CategoryRepository categories,
                                AppProperties properties, Clock clock) {
        this.discounts = discounts;
        this.menus = menus;
        this.categories = categories;
        this.zone = properties.order().zone();
        this.clock = clock;
    }

    public enum State { ACTIVE, SCHEDULED, ENDED, OFF }

    public record DiscountRow(Long id, String name, String valueLabel, String targetLabel, Instant startsAt,
                              Instant endsAt, boolean stackable, int priority, State state) {
    }

    @Transactional(readOnly = true)
    public List<DiscountRow> rows() {
        Instant now = clock.instant();
        return discounts.findAllForAdmin().stream().map(d -> new DiscountRow(d.getId(), d.getName(),
                switch (d.getType()) {
                    case PERCENT -> d.getValue() + "%";
                    case FIXED_AMOUNT -> String.format("%,d원", d.getValue());
                },
                switch (d.getTargetType()) {
                    case ALL -> "전체 메뉴";
                    case CATEGORY -> "카테고리: " + d.getTargetCategory().getName();
                    case MENU -> "메뉴: " + d.getTargetMenu().getName();
                },
                d.getStartsAt(), d.getEndsAt(), d.isStackable(), d.getPriority(), state(d, now))).toList();
    }

    private static State state(Discount d, Instant now) {
        if (!d.isActive()) {
            return State.OFF;
        }
        if (d.getStartsAt() != null && now.isBefore(d.getStartsAt())) {
            return State.SCHEDULED;
        }
        if (d.getEndsAt() != null && !now.isBefore(d.getEndsAt())) {
            return State.ENDED;
        }
        return State.ACTIVE;
    }

    @Transactional(readOnly = true)
    public DiscountForm form(Long id) {
        return DiscountForm.from(discount(id), zone);
    }

    public Long create(DiscountForm form) {
        Discount d = new Discount(form.getName().strip(), form.getType(), form.getValue(), form.getTargetType(),
                targetMenu(form), targetCategory(form), instant(form.getStartsAt()), instant(form.getEndsAt()),
                form.isActive(), form.isStackable(), form.getPriority());
        return discounts.save(d).getId();
    }

    public void update(Long id, DiscountForm form) {
        discount(id).update(form.getName().strip(), form.getType(), form.getValue(), form.getTargetType(),
                targetMenu(form), targetCategory(form), instant(form.getStartsAt()), instant(form.getEndsAt()),
                form.isActive(), form.isStackable(), form.getPriority());
    }

    /** Past orders keep their applied discount rows (name and amount); the link becomes null. */
    public void delete(Long id) {
        discounts.delete(discount(id));
    }

    private Discount discount(Long id) {
        return discounts.findById(id).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "할인을 찾을 수 없습니다."));
    }

    private Menu targetMenu(DiscountForm form) {
        if (form.getTargetType() != DiscountTargetType.MENU) {
            return null;
        }
        return menus.findById(form.getTargetMenuId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "메뉴를 찾을 수 없습니다."));
    }

    private Category targetCategory(DiscountForm form) {
        if (form.getTargetType() != DiscountTargetType.CATEGORY) {
            return null;
        }
        return categories.findById(form.getTargetCategoryId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "카테고리를 찾을 수 없습니다."));
    }

    private Instant instant(LocalDateTime local) {
        return local == null ? null : local.atZone(zone).toInstant();
    }
}
