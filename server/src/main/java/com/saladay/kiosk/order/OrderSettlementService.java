package com.saladay.kiosk.order;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.common.config.AppProperties;
import com.saladay.domain.member.Member;
import com.saladay.domain.member.MemberRepository;
import com.saladay.domain.menu.MenuInventory;
import com.saladay.domain.menu.MenuInventoryRepository;
import com.saladay.domain.order.Order;
import com.saladay.domain.order.OrderItem;
import com.saladay.domain.order.OrderPaidEvent;
import com.saladay.kiosk.member.MemberPointService;

/**
 * Side effects of an order becoming PAID: point use and earn ledger rows, stock decrement,
 * status change. Runs inside the caller's transaction; the caller must hold the order row
 * lock (or own a brand new order) so this runs at most once per order.
 */
@Service
public class OrderSettlementService {

    private static final Logger log = LoggerFactory.getLogger(OrderSettlementService.class);

    private final MemberRepository memberRepository;
    private final MenuInventoryRepository inventoryRepository;
    private final MemberPointService pointService;
    private final AppProperties.Order settings;
    private final ApplicationEventPublisher events;

    public OrderSettlementService(MemberRepository memberRepository, MenuInventoryRepository inventoryRepository,
                                  MemberPointService pointService, AppProperties properties,
                                  ApplicationEventPublisher events) {
        this.events = events;
        this.memberRepository = memberRepository;
        this.inventoryRepository = inventoryRepository;
        this.pointService = pointService;
        this.settings = properties.order();
    }

    /** Points earned for a paid amount: {@code floor(paid * percent / 100)}. */
    public static int earnedPoints(int paidAmount, int percent) {
        return (int) ((long) paidAmount * percent / 100);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void settlePaid(Order order, String paymentKey, String paymentMethod, Instant now) {
        if (order.getMember() != null) {
            Member member = memberRepository.findByIdForUpdate(order.getMember().getId()).orElseThrow();
            if (order.getPointsUsed() > 0) {
                int balance = pointService.balance(member.getId());
                if (balance < order.getPointsUsed()) {
                    // Only possible if points were spent elsewhere between confirm check and approval.
                    log.error("Order {}: member {} uses {} points but has {}; recorded anyway (admin follow-up)",
                            order.getOrderNumber(), member.getId(), order.getPointsUsed(), balance);
                }
                pointService.recordUse(member, order, order.getPointsUsed());
            }
            Instant expiresAt = now.plus(settings.pointValidity());
            pointService.recordEarn(member, order,
                    earnedPoints(order.getPayableAmount(), settings.pointEarnPercent()), expiresAt);
        }

        decreaseStock(order);
        order.markPaid(paymentKey, paymentMethod, now);
        events.publishEvent(OrderPaidEvent.of(order));   // admin new-order alert, delivered after commit
    }

    private void decreaseStock(Order order) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (OrderItem item : order.getItems()) {
            if (item.getMenu() != null) {
                quantities.merge(item.getMenu().getId(), item.getQuantity(), Integer::sum);
            }
        }
        if (quantities.isEmpty()) {
            return;
        }
        List<MenuInventory> inventories = inventoryRepository.findAllByMenuIdInForUpdate(quantities.keySet());
        for (MenuInventory inventory : inventories) {
            int shortage = inventory.decreaseUpTo(quantities.get(inventory.getMenuId()));
            if (shortage > 0) {
                // Payment is already approved: keep the order, flag it for the admin.
                log.warn("STOCK_SHORTAGE order={} menuId={} shortage={}",
                        order.getOrderNumber(), inventory.getMenuId(), shortage);
            }
        }
    }
}
