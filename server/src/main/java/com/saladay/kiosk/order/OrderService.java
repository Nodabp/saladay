package com.saladay.kiosk.order;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.common.config.AppProperties;
import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.discount.DiscountRepository;
import com.saladay.domain.member.Member;
import com.saladay.domain.member.MemberRepository;
import com.saladay.domain.menu.Menu;
import com.saladay.domain.menu.MenuInventory;
import com.saladay.domain.menu.MenuInventoryRepository;
import com.saladay.domain.menu.MenuOption;
import com.saladay.domain.menu.MenuOptionRepository;
import com.saladay.domain.menu.MenuRepository;
import com.saladay.domain.order.AppliedDiscount;
import com.saladay.domain.order.Order;
import com.saladay.domain.order.OrderItem;
import com.saladay.domain.order.OrderItemOption;
import com.saladay.domain.order.OrderRepository;
import com.saladay.domain.order.OrderStatus;
import com.saladay.kiosk.member.MemberPointService;
import com.saladay.kiosk.order.dto.CreateOrderResponse;
import com.saladay.kiosk.order.dto.OrderItemRequest;
import com.saladay.kiosk.order.dto.OrderResponse;
import com.saladay.kiosk.order.dto.QuoteRequest;
import com.saladay.kiosk.order.dto.QuoteResponse;
import com.saladay.kiosk.order.pricing.DiscountRule;
import com.saladay.kiosk.order.pricing.PricedMenu;
import com.saladay.kiosk.order.pricing.PricingService;

/** Quote, create, read, cancel and expire kiosk orders. Prices are always recomputed here. */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final DateTimeFormatter ORDER_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final OrderRepository orderRepository;
    private final MenuRepository menuRepository;
    private final MenuInventoryRepository inventoryRepository;
    private final MenuOptionRepository optionRepository;
    private final DiscountRepository discountRepository;
    private final MemberRepository memberRepository;
    private final MemberPointService pointService;
    private final PricingService pricingService;
    private final PickupNumberAllocator pickupNumbers;
    private final OrderSettlementService settlement;
    private final AppProperties.Order settings;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository, MenuRepository menuRepository,
                        MenuInventoryRepository inventoryRepository, MenuOptionRepository optionRepository,
                        DiscountRepository discountRepository, MemberRepository memberRepository,
                        MemberPointService pointService, PricingService pricingService,
                        PickupNumberAllocator pickupNumbers, OrderSettlementService settlement,
                        AppProperties properties, Clock clock) {
        this.orderRepository = orderRepository;
        this.menuRepository = menuRepository;
        this.inventoryRepository = inventoryRepository;
        this.optionRepository = optionRepository;
        this.discountRepository = discountRepository;
        this.memberRepository = memberRepository;
        this.pointService = pointService;
        this.pricingService = pricingService;
        this.pickupNumbers = pickupNumbers;
        this.settlement = settlement;
        this.settings = properties.order();
        this.clock = clock;
    }

    /** Price preview; nothing is stored. */
    @Transactional(readOnly = true)
    public QuoteResponse quote(QuoteRequest request) {
        Member member = findMember(request.memberId(), false);
        return price(request, member, clock.instant()).quote();
    }

    /**
     * Stores a CREATED order with server computed amounts. An order with nothing to pay
     * (points / discounts cover everything) is settled immediately and returned as PAID.
     */
    @Transactional
    public CreateOrderResponse create(QuoteRequest request) {
        Instant now = clock.instant();
        // Lock the member when spending points so two orders cannot spend the same balance.
        Member member = findMember(request.memberId(), request.pointsToUseOrZero() > 0);
        Priced priced = price(request, member, now);
        QuoteResponse quote = priced.quote();

        LocalDate businessDate = LocalDate.ofInstant(now, settings.zone());
        int pickupNumber = pickupNumbers.next(businessDate);
        String orderNumber = "SD" + businessDate.format(ORDER_DATE) + "-" + String.format("%06d", pickupNumber);

        Order order = new Order(orderNumber, businessDate, pickupNumber, quote.orderName(), member,
                quote.subtotalAmount(), quote.discountAmount(), quote.pointsUsed());
        for (QuoteResponse.QuoteLine line : quote.lines()) {
            OrderItem item = new OrderItem(priced.menus().get(line.menuId()), line.menuName(), line.unitPrice(),
                    line.optionsPrice(), line.quantity(), line.discountAmount());
            for (QuoteResponse.QuoteOption option : line.options()) {
                item.addOption(new OrderItemOption(optionRepository.getReferenceById(option.optionId()),
                        option.name(), option.extraPrice(), option.quantity()));
            }
            for (QuoteResponse.QuoteDiscount discount : line.discounts()) {
                item.addAppliedDiscount(new AppliedDiscount(discountRepository.getReferenceById(discount.discountId()),
                        discount.name(), discount.amount()));
            }
            order.addItem(item);
        }
        orderRepository.save(order);

        if (order.getPayableAmount() == 0) {
            settlement.settlePaid(order, null, order.getPointsUsed() > 0 ? "POINT" : "FREE", now);
            log.info("Order {} paid without payment gateway (points {})", orderNumber, order.getPointsUsed());
        }
        return new CreateOrderResponse(order.getOrderNumber(), order.getPickupNumber(), order.getStatus(),
                order.getPayableAmount(), order.getOrderName(), quote);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(String orderNumber) {
        return OrderResponse.from(orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ApiException(ErrorCode.ORDER_NOT_FOUND)));
    }

    /** Kiosk side cancel before payment: CREATED or PAYMENT_FAILED only. Repeating it is harmless. */
    @Transactional
    public OrderResponse cancel(String orderNumber) {
        Order order = orderRepository.findByOrderNumberForUpdate(orderNumber)
                .orElseThrow(() -> new ApiException(ErrorCode.ORDER_NOT_FOUND));
        switch (order.getStatus()) {
            case CANCELLED -> { /* already cancelled */ }
            case CREATED, PAYMENT_FAILED -> order.cancel(clock.instant());
            default -> throw new ApiException(ErrorCode.ORDER_NOT_CANCELLABLE,
                    order.getStatus() == OrderStatus.PAID
                            ? "결제가 완료된 주문은 키오스크에서 취소할 수 없습니다. 직원에게 문의해 주세요."
                            : ErrorCode.ORDER_NOT_CANCELLABLE.defaultDetail());
        }
        return OrderResponse.from(order);
    }

    /** Cancels CREATED orders older than {@code app.order.unpaid-expiry}. Returns the count. */
    @Transactional
    public int expireUnpaidOrders() {
        Instant now = clock.instant();
        int cancelled = orderRepository.cancelUnpaidCreatedBefore(now.minus(settings.unpaidExpiry()), now,
                "결제 대기 시간 초과로 자동 취소");
        if (cancelled > 0) {
            log.info("Expired {} unpaid order(s)", cancelled);
        }
        return cancelled;
    }

    private Member findMember(Long memberId, boolean lock) {
        if (memberId == null) {
            return null;
        }
        return (lock ? memberRepository.findByIdForUpdate(memberId) : memberRepository.findById(memberId))
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND).with("memberId", memberId));
    }

    private record Priced(QuoteResponse quote, Map<Long, Menu> menus) {
    }

    private Priced price(QuoteRequest request, Member member, Instant now) {
        List<OrderItemRequest> items = request.itemsOrEmpty();
        Set<Long> menuIds = items.stream().map(OrderItemRequest::menuId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, Menu> menus = menuRepository.findAllById(menuIds).stream()
                .collect(Collectors.toMap(Menu::getId, Function.identity()));
        Map<Long, MenuInventory> inventories = inventoryRepository.findAllById(menuIds).stream()
                .collect(Collectors.toMap(MenuInventory::getMenuId, Function.identity()));
        Map<Long, PricedMenu> priced = menus.values().stream()
                .collect(Collectors.toMap(Menu::getId, m -> toPriced(m, inventories.get(m.getId()), now)));
        List<DiscountRule> discounts = discountRepository.findByActiveTrueOrderByPriorityAscIdAsc().stream()
                .map(DiscountRule::from)
                .toList();
        Integer balance = member == null ? null : pointService.balance(member.getId());

        QuoteResponse quote = pricingService.quote(items, request.pointsToUseOrZero(), balance, priced, discounts, now);
        return new Priced(quote, menus);
    }

    private static PricedMenu toPriced(Menu menu, MenuInventory inventory, Instant now) {
        boolean orderable = menu.isVisibleAt(now)
                && menu.getCategory().isActive()
                && inventory != null
                && !inventory.isSoldOut();
        List<PricedMenu.Option> options = menu.getOptions().stream()
                .filter(MenuOption::isActive)
                .map(o -> new PricedMenu.Option(o.getId(), o.getName(), o.getType(), o.getExtraPrice(),
                        o.isRequired(), o.getMaxQuantity()))
                .toList();
        return new PricedMenu(menu.getId(), menu.getName(), menu.getPrice(), menu.getCategory().getId(), orderable,
                inventory == null ? 0 : inventory.getStockQuantity(), options);
    }
}
