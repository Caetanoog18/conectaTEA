package com.github.caetanoog18.conectatea.messaging;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InvitationEventTest {
    @Test
    void shouldSerializeAndDeserializeEvent() {
        InvitationEvent event = new InvitationEvent(UUID.randomUUID());

        InvitationEvent result = InvitationEvent.deserialize(event.serialize());

        assertThat(result).isEqualTo(event);
    }

    @Test
    void shouldContainOnlyEventIdentifierAndVersion() {
        UUID id = UUID.randomUUID();
        InvitationEvent event = new InvitationEvent(id);

        String body = new String(event.serialize(), StandardCharsets.UTF_8);

        assertThat(body).isEqualTo(
                "{\"eventId\":\"" + id + "\",\"version\":1}"
        );
    }

    @Test
    void shouldRejectUnknownPayload() {
        byte[] invalid = "{\"email\":\"test@example.org\"}"
                .getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> InvitationEvent.deserialize(invalid))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectOversizedPayload() {
        byte[] body = new byte[1024];

        assertThatThrownBy(() -> InvitationEvent.deserialize(body))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectNullIdentifier() {
        assertThatThrownBy(() -> new InvitationEvent(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectUnsupportedVersion() {
        String body = "{\"eventId\":\"" + UUID.randomUUID() + "\",\"version\":2}";

        assertThatThrownBy(() ->
                InvitationEvent.deserialize(body.getBytes(StandardCharsets.UTF_8))
        ).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldCalculateExponentialBackoff() {
        assertThat(InvitationDeliveryService.calculateDelay(10, 1)).isEqualTo(10);
        assertThat(InvitationDeliveryService.calculateDelay(10, 2)).isEqualTo(20);
        assertThat(InvitationDeliveryService.calculateDelay(10, 3)).isEqualTo(40);
        assertThat(InvitationDeliveryService.calculateDelay(10, 4)).isEqualTo(80);
    }

    @Test
    void shouldLimitMaximumDelay() {
        assertThat(InvitationDeliveryService.calculateDelay(300, 10))
                .isEqualTo(3600);
    }
}