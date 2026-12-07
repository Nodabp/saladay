package com.saladay.admin;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.saladay.common.config.AppProperties;
import com.saladay.domain.order.OrderStatus;

/** View helpers for the Thymeleaf templates ({@code ${@fmt.won(...)}}), in the store time zone. */
@Component("fmt")
public class AdminFormat {

    private final DateTimeFormatter dateTime;
    private final DateTimeFormatter time;

    public AdminFormat(AppProperties properties) {
        this.dateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(properties.order().zone());
        this.time = DateTimeFormatter.ofPattern("HH:mm").withZone(properties.order().zone());
    }

    public String won(Number amount) {
        return amount == null ? "-" : NumberFormat.getIntegerInstance(Locale.KOREA).format(amount) + "원";
    }

    public String dateTime(Instant instant) {
        return instant == null ? "-" : dateTime.format(instant);
    }

    public String time(Instant instant) {
        return instant == null ? "-" : time.format(instant);
    }

    public String status(OrderStatus status) {
        if (status == null) {
            return "-";
        }
        return switch (status) {
            case CREATED -> "결제 대기";
            case PAID -> "결제 완료";
            case PAYMENT_FAILED -> "결제 실패";
            case COMPLETED -> "전달 완료";
            case CANCELLED -> "취소";
        };
    }
}
