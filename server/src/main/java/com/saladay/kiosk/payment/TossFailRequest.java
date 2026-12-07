package com.saladay.kiosk.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Query parameters of the Toss failUrl, forwarded by the kiosk. */
public record TossFailRequest(
        @NotBlank @Size(max = 64) String orderId,
        @Size(max = 100) String code,
        @Size(max = 400) String message) {
}
