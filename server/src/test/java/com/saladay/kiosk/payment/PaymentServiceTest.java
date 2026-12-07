package com.saladay.kiosk.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.saladay.common.config.AppProperties;
import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;

class PaymentServiceTest {

    private static AppProperties properties(String secretKey) {
        return new AppProperties(
                new AppProperties.Storage("./uploads", "/files/"),
                new AppProperties.Cors(List.of()),
                new AppProperties.Order(java.time.ZoneId.of("Asia/Seoul"), Duration.ofMinutes(30), false,
                        Duration.ofMinutes(1), 5, Duration.ofDays(1825)),
                new AppProperties.Toss(secretKey, "http://127.0.0.1:1", Duration.ofSeconds(1), Duration.ofSeconds(1)),
                new AppProperties.Admin("admin", null, 5_242_880));
    }

    @Test
    void confirmWithoutSecretKeyIsNotConfigured() {
        PaymentService service = new PaymentService(null, null, null,
                new TossPaymentsClient(properties(" ")), null, Clock.systemUTC());

        assertThatThrownBy(() -> service.confirm(new TossConfirmRequest("pk", "SD20261205-000001", 1_000)))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_NOT_CONFIGURED));
    }

    @Test
    void secretIsNeverPrinted() {
        assertThat(properties("test_sk_secret").toss().toString()).doesNotContain("test_sk_secret").contains("***");
        assertThat(ErrorCode.PAYMENT_NOT_CONFIGURED.status().value()).isEqualTo(503);
    }
}
