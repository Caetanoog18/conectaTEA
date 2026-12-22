package com.github.caetanoog18.conectatea.messaging;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;

@Component
@Profile("!distributed")
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class InvitationConsumer {
    private final InvitationDeliveryService delivery;

    public InvitationConsumer(InvitationDeliveryService delivery) {
        this.delivery = delivery;
    }

    @RabbitListener(queues = MessagingConfiguration.QUEUE)
    public void consume(Message message) {
        InvitationEvent event;

        try {
            event = InvitationEvent.deserialize(message.getBody());
        } catch (IllegalArgumentException exception) {
            throw new AmqpRejectAndDontRequeueException("Invalid invitation event");
        }

        delivery.deliver(event.eventId());
    }
}