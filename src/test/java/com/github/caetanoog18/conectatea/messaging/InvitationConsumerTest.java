package com.github.caetanoog18.conectatea.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class InvitationConsumerTest {
    private final InvitationDeliveryService delivery = mock(InvitationDeliveryService.class);
    private final InvitationConsumer consumer = new InvitationConsumer(delivery);

    @Test
    void shouldProcessValidEvent() {
        UUID id = UUID.randomUUID();
        InvitationEvent event = new InvitationEvent(id);

        consumer.consume(new Message(event.serialize()));

        verify(delivery).deliver(id);
    }

    @Test
    void shouldRejectInvalidEvent() {
        Message message = new Message("invalid".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> consumer.consume(message)).isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verifyNoInteractions(delivery);
    }
}