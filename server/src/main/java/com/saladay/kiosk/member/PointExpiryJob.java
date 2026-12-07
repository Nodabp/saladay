package com.saladay.kiosk.member;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Daily point expiry (default 04:00 store time). Disabled with {@code app.point.expiry-job-enabled=false}. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "app.point.expiry-job-enabled", havingValue = "true", matchIfMissing = true)
class PointExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(PointExpiryJob.class);

    private final PointExpiryService service;

    PointExpiryJob(PointExpiryService service) {
        this.service = service;
    }

    @Scheduled(cron = "${app.point.expiry-cron:0 0 4 * * *}", zone = "${app.order.zone:Asia/Seoul}")
    void run() {
        try {
            service.expireAll();
        } catch (RuntimeException e) {
            log.error("Point expiry job failed", e);
        }
    }
}
