package com.duocuc.tickets_app.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Value("${app.rabbitmq.queue}")
    private String queueName;

    @Value("${app.rabbitmq.error-queue}")
    private String errorQueueName;

    @Bean
    public Queue ticketsQueue() {
        return QueueBuilder.durable(queueName)
                .withArgument("x-queue-type", "classic")
                .deadLetterExchange("")
                .deadLetterRoutingKey(errorQueueName)
                .build();
    }

    @Bean
    public Queue ticketsErrorQueue() {
        return QueueBuilder.durable(errorQueueName)
                .withArgument("x-queue-type", "classic")
                .build();
    }
}
