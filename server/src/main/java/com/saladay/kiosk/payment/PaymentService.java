package com.saladay.kiosk.payment;

import java.time.Clock;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.order.Order;
import com.saladay.domain.order.OrderRepository;
import com.saladay.domain.order.OrderStatus;
import com.saladay.kiosk.member.MemberPointService;
import com.saladay.kiosk.order.OrderSettlementService;
import com.saladay.kiosk.order.dto.OrderResponse;

/**
 * Toss payment confirmation. No database transaction is held open across the HTTP call:
 * <ol>
 *   <li>tx 1: load and validate the order, record the payment key as "in progress";</li>
 *   <li>call Toss (idempotent per order number);</li>
 *   <li>tx 2: lock the order row, re-check its state, then settle (PAID, stock, points) or
 *       record the failure. The row lock makes concurrent duplicate confirms settle once.</li>
 * </ol>
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final OrderRepository orderRepository;
    private final OrderSettlementService settlement;
    private final MemberPointService pointService;
    private final TossPaymentsClient toss;
    private final TransactionTemplate tx;
    private final Clock clock;

    public PaymentService(OrderRepository orderRepository, OrderSettlementService settlement,
                          MemberPointService pointService, TossPaymentsClient toss,
                          TransactionTemplate tx, Clock clock) {
        this.orderRepository = orderRepository;
        this.settlement = settlement;
        this.pointService = pointService;
        this.toss = toss;
        this.tx = tx;
        this.clock = clock;
    }

    public OrderResponse confirm(TossConfirmRequest request) {
        if (!toss.isConfigured()) {
            throw new ApiException(ErrorCode.PAYMENT_NOT_CONFIGURED);
        }
        String orderNumber = request.orderId();
        String paymentKey = request.paymentKey();

        Optional<OrderResponse> alreadyPaid;
        try {
            alreadyPaid = tx.execute(status -> prepare(orderNumber, paymentKey, request.amount()));
        } catch (DataIntegrityViolationException e) {
            // payment_key is unique: this key already belongs to another order.
            throw new ApiException(ErrorCode.ORDER_NOT_PAYABLE, "이미 다른 주문에 사용된 결제입니다.");
        }
        if (alreadyPaid.isPresent()) {
            return alreadyPaid.get();
        }

        TossConfirmResult result;
        try {
            result = toss.confirm(paymentKey, orderNumber, request.amount());
        } catch (TossGatewayException e) {
            log.warn("Toss gateway error for order {}: {}", orderNumber, e.getMessage());
            throw new ApiException(ErrorCode.PAYMENT_GATEWAY_ERROR);
        }

        return switch (result) {
            case TossConfirmResult.Approved approved ->
                    tx.execute(status -> applyApproved(orderNumber, paymentKey, approved.method()));
            case TossConfirmResult.Rejected rejected -> {
                Optional<OrderResponse> paid = tx.execute(status -> applyRejected(orderNumber, paymentKey, rejected));
                if (paid.isPresent()) {
                    yield paid.get();
                }
                throw new ApiException(ErrorCode.PAYMENT_REJECTED,
                        rejected.message() == null || rejected.message().isBlank()
                                ? ErrorCode.PAYMENT_REJECTED.defaultDetail() : rejected.message())
                        .with("tossCode", rejected.code());
            }
        };
    }

    /** Records the failUrl result: CREATED becomes PAYMENT_FAILED, other states are left as they are. */
    public OrderResponse fail(TossFailRequest request) {
        return tx.execute(status -> {
            Order order = orderRepository.findByOrderNumberForUpdate(request.orderId())
                    .orElseThrow(() -> new ApiException(ErrorCode.ORDER_NOT_FOUND));
            if (order.getStatus() == OrderStatus.CREATED) {
                order.markPaymentFailed(reason(request.code(), request.message()));
            }
            return OrderResponse.from(order);
        });
    }

    /** @return the current state if this payment key already paid the order, empty to go on */
    private Optional<OrderResponse> prepare(String orderNumber, String paymentKey, int amount) {
        // Short row lock (released before the HTTP call): waits for a concurrent settlement so
        // the status and the point balance below are read consistently.
        Order order = orderRepository.findByOrderNumberForUpdate(orderNumber)
                .orElseThrow(() -> new ApiException(ErrorCode.ORDER_NOT_FOUND));
        if (order.isPaidWith(paymentKey)) {
            return Optional.of(OrderResponse.from(order));
        }
        if (order.getStatus() != OrderStatus.CREATED || order.getPayableAmount() == 0) {
            throw new ApiException(ErrorCode.ORDER_NOT_PAYABLE, notPayableDetail(order.getStatus()))
                    .with("status", order.getStatus().name());
        }
        if (amount != order.getPayableAmount()) {
            throw new ApiException(ErrorCode.AMOUNT_MISMATCH);
        }
        if (order.getMember() != null && order.getPointsUsed() > 0
                && pointService.balance(order.getMember().getId()) < order.getPointsUsed()) {
            throw new ApiException(ErrorCode.INSUFFICIENT_POINTS,
                    "주문 후 포인트 잔액이 바뀌어 결제할 수 없습니다. 주문을 다시 진행해 주세요.");
        }
        orderRepository.markPaymentInProgress(order.getId(), paymentKey, clock.instant());
        return Optional.empty();
    }

    private OrderResponse applyApproved(String orderNumber, String paymentKey, String method) {
        Order order = orderRepository.findByOrderNumberForUpdate(orderNumber).orElseThrow();
        if (order.isPaidWith(paymentKey)) {
            return OrderResponse.from(order);  // a concurrent confirm settled it first
        }
        if (order.getStatus() != OrderStatus.CREATED) {
            log.error("PAYMENT_APPROVED_ON_CLOSED_ORDER order={} status={} paymentKey={}: needs manual refund",
                    orderNumber, order.getStatus(), paymentKey);
            throw new ApiException(ErrorCode.ORDER_NOT_PAYABLE, notPayableDetail(order.getStatus()))
                    .with("status", order.getStatus().name());
        }
        settlement.settlePaid(order, paymentKey, method, clock.instant());
        log.info("Order {} paid ({} KRW, {})", orderNumber, order.getPayableAmount(), method);
        return OrderResponse.from(order);
    }

    private Optional<OrderResponse> applyRejected(String orderNumber, String paymentKey,
                                                  TossConfirmResult.Rejected rejected) {
        Order order = orderRepository.findByOrderNumberForUpdate(orderNumber).orElseThrow();
        if (order.isPaidWith(paymentKey)) {
            return Optional.of(OrderResponse.from(order));
        }
        if (order.getStatus() == OrderStatus.CREATED) {
            order.markPaymentFailed(reason(rejected.code(), rejected.message()));
        }
        return Optional.empty();
    }

    private static String reason(String code, String message) {
        String c = code == null || code.isBlank() ? "UNKNOWN" : code;
        return message == null || message.isBlank() ? "[" + c + "]" : "[" + c + "] " + message;
    }

    private static String notPayableDetail(OrderStatus status) {
        return switch (status) {
            case PAID, COMPLETED -> "이미 결제된 주문입니다.";
            case CANCELLED -> "취소된 주문입니다. 다시 주문해 주세요.";
            case PAYMENT_FAILED -> "결제에 실패한 주문입니다. 다시 주문해 주세요.";
            case CREATED -> "결제할 금액이 없는 주문입니다.";
        };
    }
}
