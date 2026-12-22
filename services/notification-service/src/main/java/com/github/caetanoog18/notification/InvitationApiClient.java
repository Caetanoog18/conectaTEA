package com.github.caetanoog18.notification;

import jakarta.annotation.PreDestroy;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Component
@ConditionalOnProperty(
        name = "notification.enabled",
        havingValue = "true"
)
public class InvitationApiClient {
    private final HttpClient client;
    private final URI baseUrl;

    public InvitationApiClient(@Value("${notification.api-url}") String apiUrl) throws Exception {
        baseUrl = URI.create(apiUrl);

        if (!"https".equalsIgnoreCase(baseUrl.getScheme())
                || baseUrl.getHost() == null
                || baseUrl.getUserInfo() != null
                || baseUrl.getQuery() != null
                || baseUrl.getFragment() != null) {
            throw new IllegalArgumentException("Invalid internal API URL");
        }

        client = HttpClient.newBuilder()
                .sslContext(InternalTls.create("worker", "backend"))
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public record Delivery(String email, String token, Instant expiresAt) {
        @Override
        public String toString() {
            return "Delivery[REDACTED]";
        }
    }

    public Optional<Delivery> prepare(UUID eventId) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(
                        endpoint(eventId, "prepare")
                )
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        var response = client.send(
                request,
                HttpResponse.BodyHandlers.ofByteArray()
        );

        if (response.statusCode() == 410) {
            return Optional.empty();
        }

        if (response.statusCode() != 200
                || response.body().length > 4096) {
            throw new IOException("Internal API unavailable");
        }

        try (DataInputStream input = new DataInputStream(
                new ByteArrayInputStream(response.body())
        )) {
            String email = input.readUTF();
            String token = input.readUTF();

            Instant expiresAt = Instant.ofEpochMilli(
                    input.readLong()
            );

            if (input.available() != 0
                    || email.isBlank()
                    || token.isBlank()) {
                throw new IOException("Invalid delivery response");
            }

            return Optional.of(new Delivery(email, token, expiresAt)
            );
        }
    }

    public void report(NotificationInbox.Result result) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(
                        endpoint(result.eventId(), "result")
                )
                .timeout(Duration.ofSeconds(10))
                .header("X-Delivery-Status", result.status())
                .header(
                        "X-Delivery-Attempts",
                        Integer.toString(result.attempts())
                )
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        var response = client.send(
                request,
                HttpResponse.BodyHandlers.discarding()
        );

        if (response.statusCode() != 204) {
            throw new IOException("Delivery report rejected");
        }
    }

    private URI endpoint(UUID eventId, String operation) {
        return baseUrl.resolve(
                "/internal/v1/invitations/"
                        + eventId
                        + "/"
                        + operation
        );
    }

    @PreDestroy
    public void close() {
        client.close();
    }
}