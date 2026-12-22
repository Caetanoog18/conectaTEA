package com.github.caetanoog18.conectatea.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class InvitationPublisher {
    private static final Logger LOGGER = LoggerFactory.getLogger(InvitationPublisher.class);

    private static final int BATCH_SIZE = 20;

    private final InvitationOutbox outbox;
    private final RabbitTemplate rabbit;

    public InvitationPublisher(InvitationOutbox outbox, RabbitTemplate rabbit) {
        this.outbox = outbox;
        this.rabbit = rabbit;
    }

    @Scheduled(
            fixedDelayString = "${app.messaging.poll-ms:2000}",
            initialDelayString = "${app.messaging.initial-delay-ms:5000}"
    )
    public void publishPending() {
        for (int i = 0; i < BATCH_SIZE; i++) {
            var candidate = outbox.claim();

            if (candidate.isEmpty()) {
                return;
            }

            InvitationOutbox.Publication publication = candidate.get();

            try {
                publish(publication);
                outbox.confirmed(publication);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception exception) {
                LOGGER.warn(
                        "Invitation publication failed: {}",
                        exception.getClass().getSimpleName()
                );

                outbox.publicationFailed(publication);
                return;
            }
        }
    }

    private void publish(InvitationOutbox.Publication publication) throws Exception {
        boolean dead = "DEAD_PENDING".equals(publication.status());

        String exchange = dead
                ? MessagingConfiguration.DEAD_EXCHANGE
                : MessagingConfiguration.EXCHANGE;

        String routingKey = dead
                ? MessagingConfiguration.DEAD_KEY
                : MessagingConfiguration.ROUTING_KEY;

        InvitationEvent event = new InvitationEvent(publication.id());

        Message message = MessageBuilder
                .withBody(event.serialize())
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding("UTF-8")
                .setMessageId(publication.id().toString())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();

        CorrelationData correlation = new CorrelationData(UUID.randomUUID().toString());

        rabbit.send(exchange, routingKey, message, correlation);

        var confirmation = correlation.getFuture().get(5, TimeUnit.SECONDS);

        if (!confirmation.ack() || correlation.getReturned() != null) {
            throw new IllegalStateException("Message was not routed");
        }
    }
}