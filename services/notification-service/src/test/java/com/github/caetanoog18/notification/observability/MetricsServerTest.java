package com.github.caetanoog18.notification.observability;

import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MetricsServerTest {
    private final PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);

    private MetricsServer server;

    @AfterEach
    void cleanup() {

        if (server != null) {
            server.stop();
        }

        registry.close();
    }

    private int startServer() throws Exception {
        int port;

        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }

        server = new MetricsServer(registry, port);
        server.start();

        return port;
    }

    private HttpResponse<String> request(int port, String path, String method) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(
                        URI.create(
                                "http://127.0.0.1:"
                                        + port
                                        + path
                        )
                )
                .timeout(Duration.ofSeconds(5))
                .method(
                        method,
                        HttpRequest.BodyPublishers.noBody()
                )
                .build();

        try (HttpClient client = HttpClient.newHttpClient()) {

            return client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );
        }
    }

    @Test
    void shouldExposePrometheusMetrics() throws Exception {
        registry.counter("conectatea.test").increment();

        int port = startServer();

        var response = request(
                port,
                "/metrics",
                "GET"
        );

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("conectatea_test_total");
    }

    @Test
    void shouldRejectPost() throws Exception {
        int port = startServer();

        var response = request(
                port,
                "/metrics",
                "POST"
        );
        assertThat(response.statusCode()).isEqualTo(405);
    }

    @Test
    void shouldRejectUnknownPath() throws Exception {
        int port = startServer();

        var response = request(
                port,
                "/metrics/private",
                "GET"
        );

        assertThat(response.statusCode())
                .isEqualTo(404);
    }

    @Test
    void shouldRejectInvalidPort() {
        assertThatThrownBy(() -> new MetricsServer(registry, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectPrivilegedPort() {
        assertThatThrownBy(() -> new MetricsServer(registry, 80))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectPortAboveMaximum() {
        assertThatThrownBy(() -> new MetricsServer(registry, 70000))
                .isInstanceOf(IllegalArgumentException.class);
    }
}