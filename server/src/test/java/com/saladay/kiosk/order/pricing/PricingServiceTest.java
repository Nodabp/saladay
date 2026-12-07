package com.saladay.kiosk.order.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.discount.DiscountTargetType;
import com.saladay.domain.discount.DiscountType;
import com.saladay.domain.menu.OptionType;
import com.saladay.kiosk.order.OrderSettlementService;
import com.saladay.kiosk.order.dto.OrderItemRequest;
import com.saladay.kiosk.order.dto.OrderItemRequest.OptionRequest;
import com.saladay.kiosk.order.dto.QuoteResponse;

/** Pure unit tests of the pricing rules (no Spring, no database). */
class PricingServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T03:00:00Z");

    private static final PricedMenu SALAD = new PricedMenu(1L, "연어 샐러드", 8_000, 10L, true, 10, List.of(
            new PricedMenu.Option(11L, "아보카도 추가", OptionType.TOPPING, 1_000, false, 2),
            new PricedMenu.Option(12L, "레귤러", OptionType.SIZE, 0, true, 1),
            new PricedMenu.Option(13L, "라지", OptionType.SIZE, 1_500, true, 1)));
    private static final PricedMenu DRINK = new PricedMenu(2L, "콜라", 2_000, 20L, true, 5, List.of());
    private static final PricedMenu SOLD_OUT = new PricedMenu(3L, "품절 메뉴", 3_000, 20L, false, 0, List.of());
    private static final PricedMenu ODD = new PricedMenu(4L, "할인 메뉴", 6_850, 20L, true, 50, List.of());

    private static final Map<Long, PricedMenu> MENUS = Map.of(1L, SALAD, 2L, DRINK, 3L, SOLD_OUT, 4L, ODD);

    private final PricingService pricing = new PricingService();

    private static OrderItemRequest salad(int quantity, OptionRequest... options) {
        return new OrderItemRequest(1L, quantity, List.of(options));
    }

    private static OrderItemRequest drink(int quantity) {
        return new OrderItemRequest(2L, quantity, null);
    }

    private static OptionRequest opt(long id, int quantity) {
        return new OptionRequest(id, quantity);
    }

    private static DiscountRule discount(long id, DiscountType type, int value, DiscountTargetType target,
                                         Long menuId, Long categoryId, boolean stackable, int priority) {
        return new DiscountRule(id, "할인" + id, type, value, target, menuId, categoryId, null, null, true,
                stackable, priority);
    }

    private QuoteResponse quote(List<OrderItemRequest> items, List<DiscountRule> discounts) {
        return pricing.quote(items, 0, null, MENUS, discounts, NOW);
    }

    private static void assertCode(Runnable call, ErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Nested
    class OptionsAndQuantity {

        @Test
        void optionsArePricedPerUnitAndMultipliedByQuantity() {
            QuoteResponse q = quote(List.of(salad(2, opt(11, 2), opt(13, 1))), List.of());

            QuoteResponse.QuoteLine line = q.lines().getFirst();
            assertThat(line.unitPrice()).isEqualTo(8_000);
            assertThat(line.optionsPrice()).isEqualTo(3_500);   // 1000 x 2 + 1500
            assertThat(line.lineTotal()).isEqualTo(23_000);     // (8000 + 3500) x 2
            assertThat(line.options()).extracting(QuoteResponse.QuoteOption::name).containsExactly("아보카도 추가", "라지");
            assertThat(q.subtotalAmount()).isEqualTo(23_000);
            assertThat(q.payableAmount()).isEqualTo(23_000);
            assertThat(q.availablePoints()).isNull();
        }

        @Test
        void optionQuantityDefaultsToOne() {
            QuoteResponse q = quote(List.of(new OrderItemRequest(1L, 1,
                    List.of(new OptionRequest(11L, null), new OptionRequest(12L, null)))), List.of());
            assertThat(q.lines().getFirst().optionsPrice()).isEqualTo(1_000);
        }

        @Test
        void emptyCart() {
            assertCode(() -> quote(List.of(), List.of()), ErrorCode.EMPTY_CART);
            assertCode(() -> pricing.quote(null, 0, null, MENUS, List.of(), NOW), ErrorCode.EMPTY_CART);
        }

        @Test
        void unknownAndSoldOutMenusAreUnavailable() {
            assertThatThrownBy(() -> quote(List.of(new OrderItemRequest(99L, 1, null)), List.of()))
                    .isInstanceOfSatisfying(ApiException.class, e -> {
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MENU_UNAVAILABLE);
                        assertThat(e.getProperties()).containsEntry("menuId", 99L);
                    });
            assertCode(() -> quote(List.of(new OrderItemRequest(3L, 1, null)), List.of()), ErrorCode.MENU_UNAVAILABLE);
        }

        @Test
        void stockIsCheckedAgainstTheSumOfAllLinesOfAMenu() {
            assertThat(quote(List.of(drink(5)), List.of()).subtotalAmount()).isEqualTo(10_000);
            assertCode(() -> quote(List.of(drink(3), drink(3)), List.of()), ErrorCode.MENU_UNAVAILABLE);
        }

        @Test
        void optionOfAnotherMenuIsInvalid() {
            assertCode(() -> quote(List.of(new OrderItemRequest(2L, 1, List.of(opt(11, 1)))), List.of()),
                    ErrorCode.INVALID_OPTION);
        }

        @Test
        void optionQuantityAboveMaxIsInvalid() {
            assertCode(() -> quote(List.of(salad(1, opt(11, 3), opt(12, 1))), List.of()), ErrorCode.INVALID_OPTION);
        }

        @Test
        void duplicateOptionIsInvalid() {
            assertCode(() -> quote(List.of(salad(1, opt(11, 1), opt(11, 1), opt(12, 1))), List.of()),
                    ErrorCode.INVALID_OPTION);
        }

        @Test
        void requiredGroupNeedsExactlyOneOption() {
            assertCode(() -> quote(List.of(salad(1, opt(11, 1))), List.of()), ErrorCode.REQUIRED_OPTION_MISSING);
            assertCode(() -> quote(List.of(salad(1, opt(12, 1), opt(13, 1))), List.of()), ErrorCode.INVALID_OPTION);
        }

        @Test
        void orderNameNamesFirstMenuAndCountsOtherLines() {
            assertThat(quote(List.of(drink(2)), List.of()).orderName()).isEqualTo("콜라");
            assertThat(quote(List.of(salad(1, opt(12, 1)), drink(1), drink(1)), List.of()).orderName())
                    .isEqualTo("연어 샐러드 외 2건");
        }
    }

    @Nested
    class Discounts {

        @Test
        void menuPercentDiscountIsPerUnitBasePriceTimesQuantity() {
            DiscountRule tenPercent = discount(1, DiscountType.PERCENT, 10, DiscountTargetType.MENU, 1L, null, false, 0);

            QuoteResponse q = quote(List.of(salad(2, opt(13, 1)), drink(1)), List.of(tenPercent));

            QuoteResponse.QuoteLine line = q.lines().getFirst();
            assertThat(line.discountAmount()).isEqualTo(1_600);          // 800 x 2, options not discounted
            assertThat(line.lineTotal()).isEqualTo((8_000 + 1_500) * 2 - 1_600);
            assertThat(line.discounts()).containsExactly(new QuoteResponse.QuoteDiscount(1L, "할인1", 1_600));
            assertThat(q.lines().get(1).discountAmount()).isZero();
            assertThat(q.discountAmount()).isEqualTo(1_600);
            assertThat(q.payableAmount()).isEqualTo(q.subtotalAmount() - 1_600);
        }

        @Test
        void categoryFixedDiscount() {
            DiscountRule drinks = discount(2, DiscountType.FIXED_AMOUNT, 300, DiscountTargetType.CATEGORY, null, 20L,
                    false, 0);
            QuoteResponse q = quote(List.of(salad(1, opt(12, 1)), drink(3)), List.of(drinks));
            assertThat(q.lines().get(0).discountAmount()).isZero();
            assertThat(q.lines().get(1).discountAmount()).isEqualTo(900);
        }

        @Test
        void allTargetDiscountAppliesToEveryMenu() {
            DiscountRule all = discount(3, DiscountType.PERCENT, 50, DiscountTargetType.ALL, null, null, false, 0);
            QuoteResponse q = quote(List.of(salad(1, opt(12, 1)), drink(1)), List.of(all));
            assertThat(q.discountAmount()).isEqualTo(4_000 + 1_000);
        }

        @Test
        void percentRoundsDownToTheWon() {
            DiscountRule fifteen = discount(4, DiscountType.PERCENT, 15, DiscountTargetType.MENU, 4L, null, false, 0);
            QuoteResponse q = quote(List.of(new OrderItemRequest(4L, 2, null)), List.of(fifteen));
            assertThat(q.lines().getFirst().discountAmount()).isEqualTo(1_027 * 2);   // 6850 x 15% = 1027.5
        }

        @Test
        void nonStackableWinsAndOnlyTheHighestPriorityOneApplies() {
            DiscountRule stackable = discount(5, DiscountType.FIXED_AMOUNT, 100, DiscountTargetType.ALL, null, null,
                    true, 0);
            DiscountRule lowPriority = discount(6, DiscountType.FIXED_AMOUNT, 900, DiscountTargetType.MENU, 2L, null,
                    false, 5);
            DiscountRule highPriority = discount(7, DiscountType.FIXED_AMOUNT, 200, DiscountTargetType.CATEGORY, null,
                    20L, false, 1);

            QuoteResponse q = quote(List.of(drink(1)), List.of(stackable, lowPriority, highPriority));

            assertThat(q.lines().getFirst().discounts()).extracting(QuoteResponse.QuoteDiscount::discountId)
                    .containsExactly(7L);
            assertThat(q.discountAmount()).isEqualTo(200);
        }

        @Test
        void stackableDiscountsCombineInPriorityOrderAndAreCappedAtThePrice() {
            DiscountRule a = discount(8, DiscountType.PERCENT, 60, DiscountTargetType.ALL, null, null, true, 2);
            DiscountRule b = discount(9, DiscountType.FIXED_AMOUNT, 1_500, DiscountTargetType.MENU, 2L, null, true, 1);

            QuoteResponse q = quote(List.of(drink(2)), List.of(a, b));

            // b first: 1500, then a: 60% of 2000 = 1200 capped to the remaining 500
            assertThat(q.lines().getFirst().discounts()).containsExactly(
                    new QuoteResponse.QuoteDiscount(9L, "할인9", 3_000),
                    new QuoteResponse.QuoteDiscount(8L, "할인8", 1_000));
            assertThat(q.lines().getFirst().lineTotal()).isZero();
        }

        @Test
        void expiredFutureAndInactiveDiscountsAreIgnored() {
            DiscountRule expired = new DiscountRule(10L, "지난 할인", DiscountType.FIXED_AMOUNT, 100,
                    DiscountTargetType.ALL, null, null, NOW.minusSeconds(7200), NOW.minusSeconds(3600), true, false, 0);
            DiscountRule future = new DiscountRule(11L, "예정 할인", DiscountType.FIXED_AMOUNT, 100,
                    DiscountTargetType.ALL, null, null, NOW.plusSeconds(60), null, true, false, 0);
            DiscountRule inactive = new DiscountRule(12L, "꺼진 할인", DiscountType.FIXED_AMOUNT, 100,
                    DiscountTargetType.ALL, null, null, null, null, false, false, 0);
            DiscountRule endsNow = new DiscountRule(13L, "방금 끝난 할인", DiscountType.FIXED_AMOUNT, 100,
                    DiscountTargetType.ALL, null, null, null, NOW, true, false, 0);

            assertThat(quote(List.of(drink(1)), List.of(expired, future, inactive, endsNow)).discountAmount()).isZero();
        }
    }

    @Nested
    class Points {

        private QuoteResponse withPoints(int points, Integer balance) {
            return pricing.quote(List.of(drink(2)), points, balance, MENUS, List.of(), NOW);
        }

        @Test
        void memberCanUsePointsUpToBalanceAndPayable() {
            QuoteResponse q = withPoints(1_500, 3_000);
            assertThat(q.pointsUsed()).isEqualTo(1_500);
            assertThat(q.payableAmount()).isEqualTo(2_500);
            assertThat(q.availablePoints()).isEqualTo(3_000);
        }

        @Test
        void pointsCanCoverTheWholeAmount() {
            assertThat(withPoints(4_000, 5_000).payableAmount()).isZero();
        }

        @Test
        void guestsCannotUsePoints() {
            assertCode(() -> withPoints(100, null), ErrorCode.INSUFFICIENT_POINTS);
            assertThat(withPoints(0, null).payableAmount()).isEqualTo(4_000);
        }

        @Test
        void pointsAboveBalanceOrPayableAreRejected() {
            assertCode(() -> withPoints(3_001, 3_000), ErrorCode.INSUFFICIENT_POINTS);
            assertCode(() -> withPoints(4_001, 10_000), ErrorCode.INSUFFICIENT_POINTS);
        }

        @Test
        void pointsAreCappedByTheDiscountedAmount() {
            DiscountRule half = discount(1, DiscountType.PERCENT, 50, DiscountTargetType.ALL, null, null, false, 0);
            assertCode(() -> pricing.quote(List.of(drink(2)), 2_001, 10_000, MENUS, List.of(half), NOW),
                    ErrorCode.INSUFFICIENT_POINTS);
            assertThat(pricing.quote(List.of(drink(2)), 2_000, 10_000, MENUS, List.of(half), NOW).payableAmount())
                    .isZero();
        }

        @Test
        void earnRateIsFivePercentRoundedDown() {
            assertThat(OrderSettlementService.earnedPoints(19_300, 5)).isEqualTo(965);
            assertThat(OrderSettlementService.earnedPoints(19, 5)).isZero();
            assertThat(OrderSettlementService.earnedPoints(0, 5)).isZero();
        }
    }
}
