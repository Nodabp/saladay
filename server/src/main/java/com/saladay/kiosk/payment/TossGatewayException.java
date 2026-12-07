package com.saladay.kiosk.payment;

/** Toss did not give a usable answer (network error, timeout, 5xx). The order state is unchanged. */
public class TossGatewayException extends RuntimeException {

    public TossGatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
