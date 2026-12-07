package com.saladay.kiosk.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import com.saladay.common.config.AppProperties;

/**
 * Periodically cancels unpaid (CREATED) orders older than {@code app.order.unpaid-expiry}.
 * Disable with {@code app.order.expiry-job-enabled=false}.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "app.order.expiry-job-enabled", havingValue = "true", matchIfMissing = true)
class OrderExpiryJob implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(OrderExpiryJob.class);

    private final OrderService orderService;
    private final AppProperties properties;

    OrderExpiryJob(OrderService orderService, AppProperties properties) {
        this.orderService = orderService;
        this.properties = properties;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addFixedDelayTask(this::run, properties.order().expiryJobInterval());
    }

    void run() {
        try {
            orderService.expireUnpaidOrders();
        } catch (RuntimeException e) {
            log.error("Unpaid order expiry failed", e);
        }
    }
}
