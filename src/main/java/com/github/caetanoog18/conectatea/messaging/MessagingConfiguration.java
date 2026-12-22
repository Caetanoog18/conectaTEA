package com.github.caetanoog18.conectatea.messaging;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableRabbit
@EnableScheduling
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class MessagingConfiguration {
    public static final String EXCHANGE = "conectatea.invitation.exchange";
    public static final String QUEUE = "conectatea.invitation.queue";
    public static final String ROUTING_KEY = "invitation.send";

    public static final String DEAD_EXCHANGE = "conectatea.invitation.dlx";
    public static final String DEAD_QUEUE = "conectatea.invitation.dlq";
    public static final String DEAD_KEY = "invitation.failed";

    @Bean
    public Declarables invitationTopology() {
        DirectExchange exchange = new DirectExchange(EXCHANGE, true, false);
        DirectExchange deadExchange = new DirectExchange(DEAD_EXCHANGE, true, false);

        Queue queue = QueueBuilder.durable(QUEUE)
                .deadLetterExchange(DEAD_EXCHANGE)
                .deadLetterRoutingKey(DEAD_KEY)
                .build();

        Queue deadQueue = QueueBuilder.durable(DEAD_QUEUE).build();

        return new Declarables(
                exchange,
                deadExchange,
                queue,
                deadQueue,
                BindingBuilder.bind(queue).to(exchange).with(ROUTING_KEY),
                BindingBuilder.bind(deadQueue).to(deadExchange).with(DEAD_KEY)
        );
    }
}