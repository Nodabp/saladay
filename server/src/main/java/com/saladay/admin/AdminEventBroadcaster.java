package com.saladay.admin;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.saladay.domain.order.OrderPaidEvent;

/**
 * Server-Sent Events to open back office pages: {@code order-paid} after a payment commits.
 * Browsers reconnect by themselves when an emitter times out, so no heartbeat is needed.
 */
@Component
public class AdminEventBroadcaster {

    private static final Logger log = LoggerFactory.getLogger(AdminEventBroadcaster.class);
    static final Duration TIMEOUT = Duration.ofMinutes(30);

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(TIMEOUT.toMillis());
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("hello").data("ok"));   // flushes headers to the browser
        } catch (IOException e) {
            emitters.remove(emitter);
        }
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderPaid(OrderPaidEvent event) {
        Map<String, Object> data = Map.of("orderId", event.orderId(), "orderNumber", event.orderNumber(),
                "pickupNumber", event.pickupNumber(), "orderName", event.orderName(),
                "payableAmount", event.payableAmount());
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("order-paid").data(data, MediaType.APPLICATION_JSON));
            } catch (IOException | RuntimeException e) {
                emitters.remove(emitter);
                log.debug("Dropped admin event stream: {}", e.getMessage());
            }
        }
    }

    int subscribers() {
        return emitters.size();
    }
}
