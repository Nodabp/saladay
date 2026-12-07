package com.saladay.kiosk.order.pricing;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.menu.OptionType;
import com.saladay.kiosk.order.dto.OrderItemRequest;
import com.saladay.kiosk.order.dto.QuoteResponse;
import com.saladay.kiosk.order.dto.QuoteResponse.QuoteDiscount;
import com.saladay.kiosk.order.dto.QuoteResponse.QuoteLine;
import com.saladay.kiosk.order.dto.QuoteResponse.QuoteOption;

/**
 * Pure price calculation (no database, no clock): cart lines + catalogue snapshot + discount
 * rules + point balance in, {@link QuoteResponse} out. Business rule violations are thrown as
 * {@link ApiException}.
 *
 * <h2>Rules</h2>
 * <ul>
 *   <li><b>Availability</b>: unknown or non-orderable menu, or total requested quantity of a menu
 *       above its stock, fails with {@code MENU_UNAVAILABLE} ({@code menuId}).</li>
 *   <li><b>Options</b>: only active options of the line's menu, each at most once per line,
 *       quantity 1..{@code maxQuantity}, otherwise {@code INVALID_OPTION}. Required options form a
 *       group per option type (e.g. SIZE: regular / large): exactly one option of each required
 *       group must be chosen; none is {@code REQUIRED_OPTION_MISSING}, more than one is
 *       {@code INVALID_OPTION}. {@code optionsPrice} is per unit: sum of extraPrice x option qty.</li>
 *   <li><b>Discounts</b> (ported from the old api {@code DiscountService}): candidates are active
 *       discounts inside their period that target the menu (MENU id, CATEGORY id, or ALL), ordered
 *       by priority (lower first), then id. If any candidate is non-stackable, only the first
 *       non-stackable one applies; otherwise all stackable ones apply. Each is computed on the
 *       menu's base unit price (PERCENT rounds down to the won, FIXED_AMOUNT is the value),
 *       applied in order and capped so the unit price never goes below 0. The line discount is
 *       the per-unit discount x quantity; options are never discounted.</li>
 *   <li><b>Points</b>: only members; {@code pointsToUse} must not exceed the balance or
 *       {@code subtotal - discount}, otherwise {@code INSUFFICIENT_POINTS}.</li>
 * </ul>
 */
@Component
public class PricingService {

    static final int ORDER_NAME_MAX = 120;

    /**
     * @param availablePoints point balance of the member, or null for a guest
     */
    public QuoteResponse quote(List<OrderItemRequest> items, int pointsToUse, Integer availablePoints,
                               Map<Long, PricedMenu> menus, List<DiscountRule> discounts, Instant now) {
        if (items == null || items.isEmpty()) {
            throw new ApiException(ErrorCode.EMPTY_CART);
        }
        checkStock(items, menus);

        List<DiscountRule> activeDiscounts = discounts.stream()
                .filter(d -> d.isApplicableAt(now))
                .sorted(Comparator.comparingInt(DiscountRule::priority)
                        .thenComparing(DiscountRule::id, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        List<QuoteLine> lines = new ArrayList<>(items.size());
        int subtotal = 0;
        int discountTotal = 0;
        for (OrderItemRequest item : items) {
            PricedMenu menu = menus.get(item.menuId());
            QuoteLine line = priceLine(item, menu, activeDiscounts);
            lines.add(line);
            subtotal = Math.addExact(subtotal,
                    Math.multiplyExact(line.unitPrice() + line.optionsPrice(), line.quantity()));
            discountTotal = Math.addExact(discountTotal, line.discountAmount());
        }

        int afterDiscount = subtotal - discountTotal;
        if (pointsToUse < 0) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "포인트 사용액은 0 이상이어야 합니다.");
        }
        if (pointsToUse > 0) {
            if (availablePoints == null) {
                throw new ApiException(ErrorCode.INSUFFICIENT_POINTS, "포인트는 회원만 사용할 수 있습니다.");
            }
            if (pointsToUse > availablePoints) {
                throw new ApiException(ErrorCode.INSUFFICIENT_POINTS,
                        "보유 포인트(" + availablePoints + "P)보다 많이 사용할 수 없습니다.")
                        .with("availablePoints", availablePoints);
            }
            if (pointsToUse > afterDiscount) {
                throw new ApiException(ErrorCode.INSUFFICIENT_POINTS,
                        "결제 금액(" + afterDiscount + "원)보다 많은 포인트를 사용할 수 없습니다.")
                        .with("availablePoints", availablePoints);
            }
        }
        int payable = afterDiscount - pointsToUse;
        return new QuoteResponse(List.copyOf(lines), subtotal, discountTotal, pointsToUse, payable,
                availablePoints, orderName(lines));
    }

    /** "first menu 외 N건" (N = other lines), cut to the column size. */
    static String orderName(List<QuoteLine> lines) {
        String first = lines.getFirst().menuName();
        String name = lines.size() == 1 ? first : first + " 외 " + (lines.size() - 1) + "건";
        return name.length() > ORDER_NAME_MAX ? name.substring(0, ORDER_NAME_MAX) : name;
    }

    private static void checkStock(List<OrderItemRequest> items, Map<Long, PricedMenu> menus) {
        Map<Long, Integer> requested = new LinkedHashMap<>();
        for (OrderItemRequest item : items) {
            PricedMenu menu = menus.get(item.menuId());
            if (menu == null || !menu.orderable()) {
                throw new ApiException(ErrorCode.MENU_UNAVAILABLE,
                        (menu == null ? "판매하지 않는 메뉴입니다." : "'" + menu.name() + "'은(는) 지금 주문할 수 없습니다."))
                        .with("menuId", item.menuId());
            }
            requested.merge(item.menuId(), item.quantity(), Integer::sum);
        }
        requested.forEach((menuId, quantity) -> {
            PricedMenu menu = menus.get(menuId);
            if (quantity > menu.stock()) {
                throw new ApiException(ErrorCode.MENU_UNAVAILABLE,
                        "'" + menu.name() + "'의 남은 수량은 " + menu.stock() + "개입니다.")
                        .with("menuId", menuId);
            }
        });
    }

    private static QuoteLine priceLine(OrderItemRequest item, PricedMenu menu, List<DiscountRule> discounts) {
        Map<Long, PricedMenu.Option> byId = menu.options().stream()
                .collect(Collectors.toMap(PricedMenu.Option::id, Function.identity()));

        List<QuoteOption> selected = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        Map<OptionType, Integer> requiredPicked = new HashMap<>();
        int optionsPrice = 0;
        for (OrderItemRequest.OptionRequest req : item.optionsOrEmpty()) {
            PricedMenu.Option option = byId.get(req.optionId());
            if (option == null) {
                throw invalidOption(menu, req.optionId(), "'" + menu.name() + "'에 선택할 수 없는 옵션입니다.");
            }
            if (!seen.add(option.id())) {
                throw invalidOption(menu, option.id(), "옵션 '" + option.name() + "'이(가) 중복되었습니다.");
            }
            int quantity = req.quantityOrOne();
            if (quantity < 1 || quantity > option.maxQuantity()) {
                throw invalidOption(menu, option.id(),
                        "옵션 '" + option.name() + "'은(는) 최대 " + option.maxQuantity() + "개까지 선택할 수 있습니다.");
            }
            if (option.required()) {
                requiredPicked.merge(option.type(), 1, Integer::sum);
            }
            optionsPrice = Math.addExact(optionsPrice, Math.multiplyExact(option.extraPrice(), quantity));
            selected.add(new QuoteOption(option.id(), option.name(), option.extraPrice(), quantity));
        }

        Set<OptionType> requiredGroups = menu.options().stream()
                .filter(PricedMenu.Option::required)
                .map(PricedMenu.Option::type)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
        for (OptionType group : requiredGroups) {
            int picked = requiredPicked.getOrDefault(group, 0);
            if (picked == 0) {
                throw new ApiException(ErrorCode.REQUIRED_OPTION_MISSING,
                        "'" + menu.name() + "'의 필수 옵션(" + group + ")을 선택해 주세요.")
                        .with("menuId", menu.id()).with("optionType", group.name());
            }
            if (picked > 1) {
                throw new ApiException(ErrorCode.INVALID_OPTION,
                        "'" + menu.name() + "'의 " + group + " 옵션은 하나만 선택할 수 있습니다.")
                        .with("menuId", menu.id()).with("optionType", group.name());
            }
        }

        int quantity = item.quantity();
        List<QuoteDiscount> applied = new ArrayList<>();
        int perUnitDiscount = 0;
        for (DiscountRule rule : selectDiscounts(menu, discounts)) {
            int amount = Math.min(rule.amountPerUnit(menu.price()), menu.price() - perUnitDiscount);
            if (amount <= 0) {
                continue;
            }
            perUnitDiscount += amount;
            applied.add(new QuoteDiscount(rule.id(), rule.name(), amount * quantity));
        }
        int lineDiscount = perUnitDiscount * quantity;
        int lineTotal = Math.multiplyExact(menu.price() + optionsPrice, quantity) - lineDiscount;
        return new QuoteLine(menu.id(), menu.name(), menu.price(), optionsPrice, quantity, lineDiscount, lineTotal,
                List.copyOf(selected), List.copyOf(applied));
    }

    /** Candidates are already filtered by period and sorted by priority. */
    static List<DiscountRule> selectDiscounts(PricedMenu menu, List<DiscountRule> sortedActive) {
        List<DiscountRule> targeted = sortedActive.stream().filter(d -> d.targets(menu)).toList();
        return targeted.stream()
                .filter(d -> !d.stackable())
                .findFirst()
                .map(List::of)
                .orElseGet(() -> targeted.stream().filter(DiscountRule::stackable).toList());
    }

    private static ApiException invalidOption(PricedMenu menu, Long optionId, String detail) {
        return new ApiException(ErrorCode.INVALID_OPTION, detail).with("menuId", menu.id()).with("optionId", optionId);
    }
}
