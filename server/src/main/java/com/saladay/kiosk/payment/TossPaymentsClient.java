package com.saladay.kiosk.payment;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.saladay.common.config.AppProperties;

/**
 * Client of the Toss Payments confirm ({@code POST /v1/payments/confirm}) and cancel APIs.
 * Basic auth with {@code secretKey:}; the order number is sent as {@code Idempotency-Key}, so a
 * repeated call for the same order returns Toss' first answer instead of charging again.
 * The secret is never logged.
 */
@Component
public class TossPaymentsClient {

    private static final Logger log = LoggerFactory.getLogger(TossPaymentsClient.class);
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {
    };
    /** Toss answers this when the payment key was already confirmed. */
    static final String ALREADY_PROCESSED = "ALREADY_PROCESSED_PAYMENT";
    /** Toss answers this when the payment was already cancelled. */
    static final String ALREADY_CANCELED = "ALREADY_CANCELED_PAYMENT";

    private final AppProperties.Toss settings;
    private final RestClient restClient;

    public TossPaymentsClient(AppProperties properties) {
        this.settings = properties.toss();
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(settings.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(settings.readTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(settings.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    public boolean isConfigured() {
        return settings.configured();
    }

    /**
     * @throws TossGatewayException on network errors, timeouts and 5xx answers
     */
    public TossConfirmResult confirm(String paymentKey, String orderId, int amount) {
        String auth = basicAuth();
        try {
            return restClient.post()
                    .uri("/v1/payments/confirm")
                    .header(HttpHeaders.AUTHORIZATION, auth)
                    .header("Idempotency-Key", orderId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(Map.of("paymentKey", paymentKey, "orderId", orderId, "amount", amount))
                    .exchange((request, response) -> {
                        HttpStatusCode status = response.getStatusCode();
                        if (status.is2xxSuccessful()) {
                            Map<String, Object> body = readJson(response, orderId);
                            return new TossConfirmResult.Approved(string(body.get("method")));
                        }
                        if (status.is4xxClientError()) {
                            Map<String, Object> body = readJson(response, orderId);
                            String code = body.get("code") == null ? "HTTP_" + status.value() : string(body.get("code"));
                            String message = string(body.get("message"));
                            if (ALREADY_PROCESSED.equals(code)) {
                                log.info("Toss confirm for order {}: already processed, treated as approved", orderId);
                                return new TossConfirmResult.Approved(null);
                            }
                            log.info("Toss rejected order {}: {} {}", orderId, code, message);
                            return new TossConfirmResult.Rejected(code, message);
                        }
                        throw new TossGatewayException("Toss answered HTTP " + status.value() + " for order " + orderId,
                                null);
                    });
        } catch (RestClientException e) {
            throw new TossGatewayException("Toss confirm failed for order " + orderId + ": " + e.getMessage(), e);
        }
    }

    /**
     * Full cancel of an approved payment ({@code POST /v1/payments/{paymentKey}/cancel}).
     * {@code idempotencyKey} makes a retried refund of the same order return Toss' first answer.
     *
     * @throws TossGatewayException on network errors, timeouts and 5xx answers
     */
    public TossCancelResult cancel(String paymentKey, String idempotencyKey, String reason) {
        try {
            return restClient.post()
                    .uri("/v1/payments/{paymentKey}/cancel", paymentKey)
                    .header(HttpHeaders.AUTHORIZATION, basicAuth())
                    .header("Idempotency-Key", idempotencyKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(Map.of("cancelReason", reason))
                    .exchange((request, response) -> {
                        HttpStatusCode status = response.getStatusCode();
                        if (status.is2xxSuccessful()) {
                            Map<String, Object> body = readJson(response, idempotencyKey);
                            return new TossCancelResult.Cancelled(cancelledAmount(body));
                        }
                        if (status.is4xxClientError()) {
                            Map<String, Object> body = readJson(response, idempotencyKey);
                            String code = body.get("code") == null ? "HTTP_" + status.value() : string(body.get("code"));
                            String message = string(body.get("message"));
                            if (ALREADY_CANCELED.equals(code)) {
                                log.info("Toss cancel {}: already cancelled, treated as cancelled", idempotencyKey);
                                return new TossCancelResult.Cancelled(null);
                            }
                            log.info("Toss refused cancel {}: {} {}", idempotencyKey, code, message);
                            return new TossCancelResult.Rejected(code, message);
                        }
                        throw new TossGatewayException("Toss answered HTTP " + status.value() + " for cancel "
                                + idempotencyKey, null);
                    });
        } catch (RestClientException e) {
            throw new TossGatewayException("Toss cancel failed for " + idempotencyKey + ": " + e.getMessage(), e);
        }
    }

    /** Sum of {@code cancels[].cancelAmount}, or null when the answer does not say. */
    private static Integer cancelledAmount(Map<String, Object> body) {
        if (!(body.get("cancels") instanceof List<?> cancels) || cancels.isEmpty()) {
            return null;
        }
        int total = 0;
        for (Object cancel : cancels) {
            if (cancel instanceof Map<?, ?> map && map.get("cancelAmount") instanceof Number amount) {
                total += amount.intValue();
            }
        }
        return total;
    }

    private String basicAuth() {
        return "Basic " + Base64.getEncoder()
                .encodeToString((settings.secretKey() + ":").getBytes(StandardCharsets.UTF_8));
    }

    private static Map<String, Object> readJson(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response,
                                                String orderId) {
        try {
            Map<String, Object> body = response.bodyTo(JSON_MAP);
            return body == null ? Map.of() : body;
        } catch (RuntimeException e) {
            log.warn("Unreadable Toss response body for order {}: {}", orderId, e.getMessage());
            return Map.of();
        }
    }

    private static String string(Object value) {
        return value == null ? null : value.toString();
    }
}
