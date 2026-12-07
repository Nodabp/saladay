package com.saladay.admin.order;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.common.config.AppProperties;
import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.menu.MenuInventory;
import com.saladay.domain.menu.MenuInventoryRepository;
import com.saladay.domain.order.Order;
import com.saladay.domain.order.OrderRepository;
import com.saladay.domain.order.OrderStatus;
import com.saladay.domain.point.PointTransactionRepository;

/** Order list, detail, hand-over (PAID -> COMPLETED) and the dashboard numbers. */
@Service
@Transactional(readOnly = true)
public class AdminOrderService {

    static final int PAGE_SIZE = 30;

    private final OrderRepository orders;
    private final MenuInventoryRepository inventories;
    private final PointTransactionRepository points;
    private final Clock clock;
    private final AppProperties.Order settings;

    public AdminOrderService(OrderRepository orders, MenuInventoryRepository inventories,
                             PointTransactionRepository points, Clock clock, AppProperties properties) {
        this.orders = orders;
        this.inventories = inventories;
        this.points = points;
        this.clock = clock;
        this.settings = properties.order();
    }

    // ------------------------------------------------------------------ views

    public record OrderRow(Long id, String orderNumber, LocalDate businessDate, int pickupNumber, String orderName,
                           OrderStatus status, int payableAmount, String paymentMethod, Instant createdAt,
                           Instant paidAt, boolean member) {

        public static OrderRow from(Order o) {
            return new OrderRow(o.getId(), o.getOrderNumber(), o.getBusinessDate(), o.getPickupNumber(),
                    o.getOrderName(), o.getStatus(), o.getPayableAmount(), o.getPaymentMethod(), o.getCreatedAt(),
                    o.getPaidAt(), o.getMember() != null);
        }
    }

    public record ItemView(String menuName, int unitPrice, int optionsPrice, int quantity, int discountAmount,
                           int lineTotal, List<String> options) {
    }

    public record PointView(String type, int amount, String description, Instant createdAt) {
    }

    public record OrderDetail(OrderRow summary, int subtotalAmount, int discountAmount, int pointsUsed,
                              String memberPhone, String paymentKey, String failureReason, String cancelReason,
                              int refundedAmount, Instant completedAt, Instant cancelledAt, List<ItemView> items,
                              List<PointView> points) {
    }

    public record Dashboard(LocalDate today, Map<OrderStatus, Long> counts, List<OrderRow> waiting,
                            List<MenuInventory> lowStock) {
    }

    public LocalDate today() {
        return LocalDate.now(clock.withZone(settings.zone()));
    }

    public Page<OrderRow> search(OrderSearch search) {
        Specification<Order> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (search.getStatus() != null) {
                where.add(cb.equal(root.get("status"), search.getStatus()));
            }
            if (search.getFrom() != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("businessDate"), search.getFrom()));
            }
            if (search.getTo() != null) {
                where.add(cb.lessThanOrEqualTo(root.get("businessDate"), search.getTo()));
            }
            String keyword = search.getKeyword() == null ? "" : search.getKeyword().strip();
            if (!keyword.isEmpty()) {
                if (keyword.chars().allMatch(Character::isDigit) && keyword.length() <= 6) {
                    where.add(cb.equal(root.get("pickupNumber"), Integer.parseInt(keyword)));
                } else {
                    where.add(cb.like(cb.lower(root.get("orderNumber")),
                            "%" + keyword.toLowerCase().replace("%", "").replace("_", "") + "%"));
                }
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        PageRequest page = PageRequest.of(search.getPage(), PAGE_SIZE,
                Sort.by(Sort.Order.desc("businessDate"), Sort.Order.desc("pickupNumber"), Sort.Order.desc("id")));
        return orders.findAll(spec, page).map(OrderRow::from);
    }

    public OrderDetail detail(Long id) {
        Order o = orders.findById(id).orElseThrow(() -> new ApiException(ErrorCode.ORDER_NOT_FOUND));
        List<ItemView> items = o.getItems().stream()
                .map(i -> new ItemView(i.getMenuName(), i.getUnitPrice(), i.getOptionsPrice(), i.getQuantity(),
                        i.getDiscountAmount(), i.getLineTotal(),
                        i.getOptions().stream()
                                .map(opt -> opt.getOptionName() + (opt.getQuantity() > 1 ? " ×" + opt.getQuantity() : ""))
                                .toList()))
                .toList();
        List<PointView> ledger = points.findByOrderIdOrderByIdAsc(id).stream()
                .map(p -> new PointView(p.getType().name(), p.getAmount(), p.getDescription(), p.getCreatedAt()))
                .toList();
        return new OrderDetail(OrderRow.from(o), o.getSubtotalAmount(), o.getDiscountAmount(), o.getPointsUsed(),
                o.getMember() == null ? null : maskPhone(o.getMember().getPhoneNumber()), o.getPaymentKey(),
                o.getFailureReason(), o.getCancelReason(), o.getRefundedAmount(), o.getCompletedAt(),
                o.getCancelledAt(), items, ledger);
    }

    public Dashboard dashboard() {
        LocalDate today = today();
        Map<OrderStatus, Long> counts = new EnumMap<>(OrderStatus.class);
        for (OrderStatus status : OrderStatus.values()) {
            counts.put(status, orders.countByBusinessDateAndStatus(today, status));
        }
        List<OrderRow> waiting = orders.findByBusinessDateAndStatusInOrderByPickupNumberAsc(today,
                List.of(OrderStatus.PAID)).stream().map(OrderRow::from).toList();
        return new Dashboard(today, counts, waiting, inventories.findLowStock());
    }

    // ------------------------------------------------------------------ commands

    /** Hand-over: PAID -> COMPLETED. */
    @Transactional
    public void complete(Long id) {
        Order order = orders.findByIdForUpdate(id).orElseThrow(() -> new ApiException(ErrorCode.ORDER_NOT_FOUND));
        if (order.getStatus() == OrderStatus.COMPLETED) {
            return;   // double click
        }
        if (order.getStatus() != OrderStatus.PAID) {
            throw new ApiException(ErrorCode.ORDER_NOT_COMPLETABLE).with("status", order.getStatus().name());
        }
        order.complete(clock.instant());
    }

    /** 01012345678 -> 010-****-5678. */
    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 8) {
            return "***";
        }
        return phone.substring(0, 3) + "-****-" + phone.substring(phone.length() - 4);
    }
}
