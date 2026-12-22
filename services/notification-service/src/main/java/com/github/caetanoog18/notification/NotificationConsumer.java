package com.github.caetanoog18.notification;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "notification.enabled",
        havingValue = "true"
)
public class NotificationConsumer {

    private final NotificationInbox inbox;

    public NotificationConsumer(NotificationInbox inbox) {
        this.inbox = inbox;
    }

    @RabbitListener(queues = MessagingConfiguration.QUEUE)
    public void consume(Message message) {
        InvitationEvent event;

        try {
            event = InvitationEvent.deserialize(message.getBody());
        } catch (IllegalArgumentException exception) {
            throw new AmqpRejectAndDontRequeueException(
                    "Invalid invitation event"
            );
        }

        inbox.receive(event.eventId());
    }
}
