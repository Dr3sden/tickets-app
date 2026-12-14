package com.duocuc.tickets_app.service;

import com.duocuc.tickets_app.model.TicketMessage;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class TicketProducer {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.rabbitmq.queue}")
    private String queueName;

    public TicketProducer(RabbitTemplate rabbitTemplate,
                          ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void enviar(TicketMessage ticket) {

        byte[] contenido = objectMapper.writeValueAsBytes(ticket);

        String messageId = UUID.randomUUID().toString();

        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(messageId);

        Message mensaje = new Message(contenido, properties);

        CorrelationData correlationData = new CorrelationData(messageId);

        try {
            rabbitTemplate.send("", queueName, mensaje, correlationData);

            CorrelationData.Confirm confirm = correlationData
                    .getFuture()
                    .get(10, TimeUnit.SECONDS);

            if (!confirm.ack()) {
                throw new IllegalStateException(
                        "RabbitMQ no confirmo la publicacion");
            }

            if (correlationData.getReturned() != null) {
                throw new IllegalStateException(
                        "El mensaje no llego a la cola");
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Publicacion interrumpida", e);

        } catch (Exception e) {
            throw new IllegalStateException(
                    "No se pudo confirmar el envio a RabbitMQ", e);
        }
    }
}
