package com.github.caetanoog18.conectatea.messaging;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Exchange;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class RabbitMessagingIntegrationTest {
    private static final String PASSWORD = UUID.randomUUID().toString();

    @Container
    static final GenericContainer<?> BROKER =
            new GenericContainer<>(DockerImageName.parse("rabbitmq:4-management"))
                    .withEnv("RABBITMQ_DEFAULT_USER", "testuser")
                    .withEnv("RABBITMQ_DEFAULT_PASS", PASSWORD)
                    .withExposedPorts(5672)
                    .waitingFor(Wait.forListeningPort())
                    .withStartupTimeout(Duration.ofMinutes(2));

    private static CachingConnectionFactory connection;
    private static RabbitTemplate rabbit;
    private static RabbitAdmin admin;

    @BeforeAll
    static void setUp() {
        connection = new CachingConnectionFactory(
                BROKER.getHost(),
                BROKER.getMappedPort(5672)
        );

        connection.setUsername("testuser");
        connection.setPassword(PASSWORD);
        connection.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.CORRELATED);
        connection.setPublisherReturns(true);

        rabbit = new RabbitTemplate(connection);
        rabbit.setMandatory(true);

        admin = new RabbitAdmin(connection);

        var topology = new MessagingConfiguration().invitationTopology();

        topology.getDeclarablesByType(Exchange.class).forEach(admin::declareExchange);
        topology.getDeclarablesByType(Queue.class).forEach(admin::declareQueue);
        topology.getDeclarablesByType(Binding.class).forEach(admin::declareBinding);
    }

    @AfterAll
    static void close() {
        if (connection != null) {
            connection.destroy();
        }
    }

    @Test
    void shouldDeclareMainQueue() {
        assertThat(admin.getQueueProperties(MessagingConfiguration.QUEUE)).isNotNull();
    }

    @Test
    void shouldDeclareDeadLetterQueue() {
        assertThat(admin.getQueueProperties(MessagingConfiguration.DEAD_QUEUE)).isNotNull();
    }

    @Test
    void shouldConfirmAndRouteInvitation() throws Exception {
        InvitationEvent event = new InvitationEvent(UUID.randomUUID());

        Message message = MessageBuilder.withBody(event.serialize())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();

        CorrelationData correlation = new CorrelationData(UUID.randomUUID().toString());

        rabbit.send(
                MessagingConfiguration.EXCHANGE,
                MessagingConfiguration.ROUTING_KEY,
                message,
                correlation
        );

        assertThat(correlation.getFuture().get(10, TimeUnit.SECONDS).ack()).isTrue();
        assertThat(correlation.getReturned()).isNull();

        Message received = rabbit.receive(MessagingConfiguration.QUEUE, 5000);

        assertThat(received).isNotNull();
        assertThat(InvitationEvent.deserialize(received.getBody())).isEqualTo(event);
    }

    @Test
    void shouldDetectUnroutableMessage() throws Exception {
        InvitationEvent event = new InvitationEvent(UUID.randomUUID());
        CorrelationData correlation = new CorrelationData(UUID.randomUUID().toString());

        rabbit.send(
                MessagingConfiguration.EXCHANGE,
                "unknown.routing.key",
                new Message(event.serialize()),
                correlation
        );

        correlation.getFuture().get(10, TimeUnit.SECONDS);

        assertThat(correlation.getReturned()).isNotNull();
    }

    @Test
    void shouldRouteFailedEventToDeadLetterQueue() {
        InvitationEvent event = new InvitationEvent(UUID.randomUUID());

        rabbit.send(
                MessagingConfiguration.DEAD_EXCHANGE,
                MessagingConfiguration.DEAD_KEY,
                new Message(event.serialize())
        );

        Message received = rabbit.receive(MessagingConfiguration.DEAD_QUEUE, 5000);

        assertThat(received).isNotNull();
        assertThat(InvitationEvent.deserialize(received.getBody())).isEqualTo(event);
    }
}