package com.saladay.kiosk.payment;

/** Outcome of the Toss cancel call that the gateway actually answered. */
public sealed interface TossCancelResult {

    /**
     * Payment cancelled (HTTP 2xx, or it was already cancelled before).
     *
     * @param cancelledAmount total cancelled amount reported by Toss, null if unknown
     */
    record Cancelled(Integer cancelledAmount) implements TossCancelResult {
    }

    /** Toss refused the cancel (HTTP 4xx); {@code code} is the Toss error code. */
    record Rejected(String code, String message) implements TossCancelResult {
    }
}
