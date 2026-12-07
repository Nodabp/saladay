package com.saladay.kiosk.payment;

/** Outcome of the Toss confirm call that the gateway actually answered. */
public sealed interface TossConfirmResult {

    /** Payment approved (HTTP 2xx, or the payment key was already confirmed before). */
    record Approved(String method) implements TossConfirmResult {
    }

    /** Toss refused the payment (HTTP 4xx); {@code code} is the Toss error code. */
    record Rejected(String code, String message) implements TossConfirmResult {
    }
}
