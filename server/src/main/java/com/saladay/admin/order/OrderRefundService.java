package com.saladay.admin.order;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.member.Member;
import com.saladay.domain.member.MemberRepository;
import com.saladay.domain.menu.MenuInventory;
import com.saladay.domain.menu.MenuInventoryRepository;
import com.saladay.domain.order.Order;
import com.saladay.domain.order.OrderItem;
import com.saladay.domain.order.OrderRepository;
import com.saladay.domain.order.OrderStatus;
import com.saladay.domain.point.PointSource;
import com.saladay.domain.point.PointTransaction;
import com.saladay.domain.point.PointTransactionRepository;
import com.saladay.domain.point.PointTransactionType;
import com.saladay.kiosk.payment.TossCancelResult;
import com.saladay.kiosk.payment.TossGatewayException;
import com.saladay.kiosk.payment.TossPaymentsClient;

/**
 * Admin cancel of a PAID order with a full Toss refund. Same shape as the confirm flow:
 * no database transaction is held open across the HTTP call.
 * <ol>
 *   <li>tx 1: lock the order and check it is PAID;</li>
 *   <li>Toss cancel with {@code Idempotency-Key = cancel-<orderNumber>} (skipped when nothing was
 *       charged, e.g. paid fully with points);</li>
 *   <li>tx 2: lock the order again; if it is still PAID, reverse the order's point ledger,
 *       put the stock back and mark it CANCELLED. A concurrent duplicate refund finds it
 *       CANCELLED and just returns.</li>
 * </ol>
 */
@Service
public class OrderRefundService {

    private static final Logger log = LoggerFactory.getLogger(OrderRefundService.class);

    private final OrderRepository orders;
    private final MemberRepository members;
    private final MenuInventoryRepository inventories;
    private final PointTransactionRepository points;
    private final TossPaymentsClient toss;
    private final TransactionTemplate tx;
    private final Clock clock;

    public OrderRefundService(OrderRepository orders, MemberRepository members, MenuInventoryRepository inventories,
                              PointTransactionRepository points, TossPaymentsClient toss, TransactionTemplate tx,
                              Clock clock) {
        this.orders = orders;
        this.members = members;
        this.inventories = inventories;
        this.points = points;
        this.toss = toss;
        this.tx = tx;
        this.clock = clock;
    }

    private record Prepared(String orderNumber, String paymentKey, int payable, boolean alreadyCancelled) {
    }

    public void refund(Long orderId, String reason) {
        String cancelReason = reason == null || reason.isBlank() ? "관리자 취소" : reason.strip();
        Prepared prepared = tx.execute(status -> {
            Order order = orders.findByIdForUpdate(orderId).orElseThrow(() -> new ApiException(ErrorCode.ORDER_NOT_FOUND));
            if (order.getStatus() == OrderStatus.CANCELLED && order.getPaidAt() != null) {
                return new Prepared(order.getOrderNumber(), null, 0, true);   // double click
            }
            if (order.getStatus() != OrderStatus.PAID) {
                throw new ApiException(ErrorCode.ORDER_NOT_CANCELLABLE,
                        "결제 완료(PAID) 상태의 주문만 환불할 수 있습니다. 현재 상태: " + order.getStatus())
                        .with("status", order.getStatus().name());
            }
            return new Prepared(order.getOrderNumber(), order.getPaymentKey(), order.getPayableAmount(), false);
        });
        if (prepared.alreadyCancelled()) {
            return;
        }

        int refunded = 0;
        if (prepared.payable() > 0) {
            if (prepared.paymentKey() == null) {
                throw new IllegalStateException("paid order " + prepared.orderNumber() + " has no payment key");
            }
            if (!toss.isConfigured()) {
                throw new ApiException(ErrorCode.PAYMENT_NOT_CONFIGURED, "결제 설정이 없어 환불할 수 없습니다.");
            }
            TossCancelResult result;
            try {
                result = toss.cancel(prepared.paymentKey(), "cancel-" + prepared.orderNumber(), cancelReason);
            } catch (TossGatewayException e) {
                log.warn("Toss gateway error on refund of order {}: {}", prepared.orderNumber(), e.getMessage());
                throw new ApiException(ErrorCode.PAYMENT_GATEWAY_ERROR,
                        "결제사와 통신하지 못했습니다. 환불 여부가 확실하지 않으니 잠시 후 다시 시도해 주세요.");
            }
            switch (result) {
                case TossCancelResult.Rejected rejected -> throw new ApiException(ErrorCode.REFUND_REJECTED,
                        "결제사가 환불을 거절했습니다: " + (rejected.message() == null ? rejected.code() : rejected.message()))
                        .with("tossCode", rejected.code());
                case TossCancelResult.Cancelled cancelled -> refunded = prepared.payable();
            }
        }

        int refundedAmount = refunded;
        tx.executeWithoutResult(status -> settleCancelled(orderId, cancelReason, refundedAmount));
    }

    private void settleCancelled(Long orderId, String reason, int refundedAmount) {
        Order order = orders.findByIdForUpdate(orderId).orElseThrow();
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return;   // a concurrent refund settled it first
        }
        if (order.getStatus() != OrderStatus.PAID) {
            // e.g. marked COMPLETED while Toss was refunding: the money is back with the customer.
            log.error("REFUND_ON_NON_PAID_ORDER order={} status={}: refunded by Toss, needs manual follow-up",
                    order.getOrderNumber(), order.getStatus());
            throw new ApiException(ErrorCode.ORDER_NOT_CANCELLABLE,
                    "환불은 처리됐지만 그 사이 주문 상태가 " + order.getStatus() + "(으)로 바뀌었습니다. 확인이 필요합니다.");
        }
        reversePoints(order);
        restoreStock(order);
        order.cancelPaid(reason, refundedAmount, clock.instant());
        log.info("Order {} cancelled by admin, refunded {} KRW", order.getOrderNumber(), refundedAmount);
    }

    /** Writes one ADJUST row that cancels the net effect (use + earn) of the order on the balance. */
    private void reversePoints(Order order) {
        if (order.getMember() == null) {
            return;
        }
        Member member = members.findByIdForUpdate(order.getMember().getId()).orElseThrow();
        List<PointTransaction> ledger = points.findByOrderIdOrderByIdAsc(order.getId());
        int net = ledger.stream().mapToInt(PointTransaction::getAmount).sum();
        if (net != 0) {
            points.save(new PointTransaction(member, order, PointTransactionType.ADJUST, PointSource.ORDER, -net,
                    "주문 " + order.getOrderNumber() + " 취소 포인트 환원", null));
        }
    }

    private void restoreStock(Order order) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (OrderItem item : order.getItems()) {
            if (item.getMenu() != null) {
                quantities.merge(item.getMenu().getId(), item.getQuantity(), Integer::sum);
            }
        }
        if (quantities.isEmpty()) {
            return;
        }
        for (MenuInventory inventory : inventories.findAllByMenuIdInForUpdate(quantities.keySet())) {
            inventory.increase(quantities.get(inventory.getMenuId()));
        }
    }
}
