package com.github.caetanoog18.conectatea.messaging;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsParameters;
import com.sun.net.httpserver.HttpsServer;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
@ConditionalOnProperty(
        name = "app.notification.external",
        havingValue = "true"
)
public class InternalNotificationServer {
    private static final Logger LOGGER = LoggerFactory.getLogger(InternalNotificationServer.class);

    private final InternalInvitationService invitations;

    private HttpsServer server;
    private ExecutorService executor;

    public InternalNotificationServer(InternalInvitationService invitations) {
        this.invitations = invitations;
    }

    @PostConstruct
    public void start() throws Exception {
        var context = InternalTls.create("backend", "worker");

        server = HttpsServer.create(
                new InetSocketAddress(9443),
                32
        );

        server.setHttpsConfigurator(
                new HttpsConfigurator(context) {
                    @Override
                    public void configure(HttpsParameters parameters) {
                        var ssl = getSSLContext()
                                .getDefaultSSLParameters();

                        ssl.setNeedClientAuth(true);

                        parameters.setSSLParameters(ssl);
                    }
                }
        );

        executor = Executors.newFixedThreadPool(8);

        server.setExecutor(executor);

        server.createContext(
                "/internal/v1/invitations/",
                this::handle
        );

        server.start();

        LOGGER.info("Internal notification endpoint started");
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set(
                    "Cache-Control",
                    "no-store"
            );

            try {
                String[] parts = exchange.getRequestURI()
                        .getPath()
                        .split("/");

                if (parts.length != 6
                        || !"POST".equals(exchange.getRequestMethod())
                        || exchange.getRequestURI().getQuery() != null) {
                    empty(exchange, 404);
                    return;
                }

                UUID eventId = UUID.fromString(parts[4]);

                switch (parts[5]) {
                    case "prepare" -> prepare(exchange, eventId);
                    case "result" -> result(exchange, eventId);
                    default -> empty(exchange, 404);
                }
            } catch (IllegalArgumentException exception) {
                empty(exchange, 400);
            } catch (RuntimeException exception) {
                LOGGER.warn(
                        "Internal notification operation failed: {}",
                        exception.getClass().getSimpleName()
                );

                empty(exchange, 503);
            }
        }
    }

    private void prepare(HttpExchange exchange, UUID eventId) throws IOException {
        var delivery = invitations.prepare(eventId);

        if (delivery.isEmpty()) {
            empty(exchange, 410);
            return;
        }

        var data = delivery.get();

        ByteArrayOutputStream buffer =
                new ByteArrayOutputStream();

        try (DataOutputStream output =
                     new DataOutputStream(buffer)) {
            output.writeUTF(data.email());
            output.writeUTF(data.token());
            output.writeLong(data.expiresAt().toEpochMilli());
        }

        byte[] body = buffer.toByteArray();

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/octet-stream"
        );

        exchange.sendResponseHeaders(200, body.length);

        exchange.getResponseBody().write(body);
    }

    private void result(HttpExchange exchange, UUID eventId) throws IOException {
        String status = exchange.getRequestHeaders()
                .getFirst("X-Delivery-Status");

        String attempts = exchange.getRequestHeaders()
                .getFirst("X-Delivery-Attempts");

        if (status == null || attempts == null) {
            empty(exchange, 400);
            return;
        }

        boolean accepted = invitations.report(
                eventId,
                status,
                Integer.parseInt(attempts)
        );

        empty(exchange, accepted ? 204 : 409);
    }

    private void empty(HttpExchange exchange, int status) throws IOException {
        exchange.sendResponseHeaders(status, -1);
    }

    @PreDestroy
    public void stop() {
        if (server != null) {
            server.stop(1);
        }

        if (executor != null) {
            executor.shutdownNow();
        }
    }
}