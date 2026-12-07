package com.saladay.support;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Local stand-in for {@code POST https://api.tosspayments.com/v1/payments/confirm} and
 * {@code POST /v1/payments/{paymentKey}/cancel}
 * (JDK HTTP server on a random loopback port, no real network). Thread safe, so
 * concurrent confirm calls can be tested.
 */
public final class TossStubServer {

    private final HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();
    private volatile int status = 200;
    private volatile String body = "{}";
    private volatile long delayMillis;
    private volatile String lastAuthorization;
    private volatile String lastIdempotencyKey;
    private volatile String lastRequestBody;
    private final AtomicInteger cancelCalls = new AtomicInteger();
    private volatile int cancelStatus = 200;
    private volatile String cancelBody = "{}";
    private volatile String lastCancelPath;
    private volatile String lastCancelIdempotencyKey;
    private volatile String lastCancelBody;

    private TossStubServer(HttpServer server) {
        this.server = server;
    }

    public static TossStubServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            TossStubServer stub = new TossStubServer(server);
            server.createContext("/v1/payments/confirm", stub::handle);
            server.createContext("/v1/payments/", stub::handleCancel);
            server.setExecutor(Executors.newCachedThreadPool(r -> {
                Thread t = new Thread(r, "toss-stub");
                t.setDaemon(true);
                return t;
            }));
            server.start();
            return stub;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Back to "approve everything immediately" and zero counters. */
    public void reset() {
        calls.set(0);
        delayMillis = 0;
        lastAuthorization = null;
        lastIdempotencyKey = null;
        lastRequestBody = null;
        approve();
        cancelCalls.set(0);
        lastCancelPath = null;
        lastCancelIdempotencyKey = null;
        lastCancelBody = null;
        approveCancel();
    }

    public void approve() {
        respond(200, """
                {"paymentKey":"from-stub","status":"DONE","method":"카드","totalAmount":0}""");
    }

    public void respond(int status, String body) {
        this.status = status;
        this.body = body;
    }

    public void approveCancel() {
        respondCancel(200, """
                {"status":"CANCELED","cancels":[{"cancelAmount":0,"cancelStatus":"DONE"}]}""");
    }

    public void respondCancel(int status, String body) {
        this.cancelStatus = status;
        this.cancelBody = body;
    }

    public int cancelCalls() { return cancelCalls.get(); }
    public String lastCancelPath() { return lastCancelPath; }
    public String lastCancelIdempotencyKey() { return lastCancelIdempotencyKey; }
    public String lastCancelBody() { return lastCancelBody; }

    public void delay(long millis) {
        this.delayMillis = millis;
    }

    public int calls() { return calls.get(); }
    public String lastAuthorization() { return lastAuthorization; }
    public String lastIdempotencyKey() { return lastIdempotencyKey; }
    public String lastRequestBody() { return lastRequestBody; }

    private void handleCancel(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            int status = 404;
            String responseBody = "{\"code\":\"NOT_FOUND\"}";
            if (path.endsWith("/cancel")) {
                cancelCalls.incrementAndGet();
                lastCancelPath = path;
                lastCancelIdempotencyKey = exchange.getRequestHeaders().getFirst("Idempotency-Key");
                status = cancelStatus;
                responseBody = cancelBody;
            }
            try (InputStream in = exchange.getRequestBody()) {
                String request = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                if (path.endsWith("/cancel")) {
                    lastCancelBody = request;
                }
            }
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        } catch (IOException e) {
            // client gave up
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            calls.incrementAndGet();
            lastAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
            lastIdempotencyKey = exchange.getRequestHeaders().getFirst("Idempotency-Key");
            try (InputStream in = exchange.getRequestBody()) {
                lastRequestBody = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            if (delayMillis > 0) {
                try {
                    Thread.sleep(delayMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        } catch (IOException e) {
            // Client gave up (timeout test) - nothing to do.
        }
    }
}
