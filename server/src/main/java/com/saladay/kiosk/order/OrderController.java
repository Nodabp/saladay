package com.saladay.kiosk.order;

import java.net.URI;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.saladay.kiosk.order.dto.CreateOrderResponse;
import com.saladay.kiosk.order.dto.OrderResponse;
import com.saladay.kiosk.order.dto.QuoteRequest;
import com.saladay.kiosk.order.dto.QuoteResponse;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/quote")
    public QuoteResponse quote(@Valid @RequestBody QuoteRequest request) {
        return orderService.quote(request);
    }

    @PostMapping
    public ResponseEntity<CreateOrderResponse> create(@Valid @RequestBody QuoteRequest request) {
        CreateOrderResponse created = orderService.create(request);
        return ResponseEntity.created(URI.create("/api/orders/" + created.orderNumber())).body(created);
    }

    @GetMapping("/{orderNumber}")
    public OrderResponse get(@PathVariable String orderNumber) {
        return orderService.get(orderNumber);
    }

    @PostMapping("/{orderNumber}/cancel")
    public OrderResponse cancel(@PathVariable String orderNumber) {
        return orderService.cancel(orderNumber);
    }
}
