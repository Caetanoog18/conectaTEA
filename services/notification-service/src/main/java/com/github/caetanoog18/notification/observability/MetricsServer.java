package com.github.caetanoog18.notification.observability;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
@ConditionalOnProperty(
        name = "app.observability.enabled",
        havingValue = "true"
)
public class MetricsServer {
    private final PrometheusMeterRegistry registry;
    private final int port;
    private HttpServer server;
    private ExecutorService executor;

    public MetricsServer(PrometheusMeterRegistry registry, @Value("${app.observability.port}") int port) {
        if (port < 1024 || port > 65535) {
            throw new IllegalArgumentException("Invalid observability port");
        }

        this.registry = registry;
        this.port = port;
    }

    @PostConstruct
    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 16);

        executor = Executors.newFixedThreadPool(2);

        server.setExecutor(executor);

        server.createContext("/metrics", this::metrics);

        server.start();
    }

    private void metrics(HttpExchange exchange) throws IOException {
        try (exchange) {

            if (!"/metrics".equals(
                    exchange.getRequestURI().getPath()
            )) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }

            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders()
                        .set("Allow", "GET");

                exchange.sendResponseHeaders(405, -1);
                return;
            }

            byte[] response = registry.scrape()
                    .getBytes(StandardCharsets.UTF_8);

            exchange.getResponseHeaders().set(
                    "Content-Type",
                    "text/plain; version=0.0.4; charset=utf-8"
            );

            exchange.getResponseHeaders().set(
                    "Cache-Control",
                    "no-store"
            );

            exchange.sendResponseHeaders(
                    200,
                    response.length
            );

            exchange.getResponseBody().write(response);
        }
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