package com.github.caetanoog18.notification;

import org.junit.jupiter.api.Test;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationConsumerTest {
    @Test
    void shouldPersistValidEvent() {
        NotificationInbox inbox = mock(NotificationInbox.class);

        NotificationConsumer consumer = new NotificationConsumer(inbox);
        InvitationEvent event = new InvitationEvent(UUID.randomUUID());

        consumer.consume(new Message(event.serialize()));

        verify(inbox).receive(event.eventId());
    }

    @Test
    void shouldRejectMalformedEvent() {
        NotificationInbox inbox = mock(NotificationInbox.class);

        NotificationConsumer consumer = new NotificationConsumer(inbox);
        Message message = new Message("{}".getBytes(StandardCharsets.UTF_8));

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> consumer.consume(message));

        verifyNoInteractions(inbox);
    }

    @Test
    void shouldPropagateDatabaseFailure() {
        NotificationInbox inbox = mock(NotificationInbox.class);

        InvitationEvent event = new InvitationEvent(UUID.randomUUID());

        when(inbox.receive(event.eventId()))
                .thenThrow(new IllegalStateException());

        NotificationConsumer consumer = new NotificationConsumer(inbox);

        assertThrows(
                IllegalStateException.class,
                () -> consumer.consume(new Message(event.serialize()))
        );
    }
}