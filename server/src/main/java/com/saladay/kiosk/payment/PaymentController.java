package com.saladay.kiosk.payment;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.saladay.kiosk.order.dto.OrderResponse;

@RestController
@RequestMapping("/api/payments/toss")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /** Confirms a Toss payment after the successUrl redirect. Idempotent per payment key. */
    @PostMapping("/confirm")
    public OrderResponse confirm(@Valid @RequestBody TossConfirmRequest request) {
        return paymentService.confirm(request);
    }

    /** Records a Toss failUrl redirect (user cancelled or card refused before confirm). */
    @PostMapping("/fail")
    public OrderResponse fail(@Valid @RequestBody TossFailRequest request) {
        return paymentService.fail(request);
    }
}
