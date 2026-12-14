package com.duocuc.tickets_app.service;

import com.duocuc.tickets_app.model.TicketMessage;
import com.duocuc.tickets_app.repository.TicketOracleRepository;
import com.rabbitmq.client.GetResponse;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

@Service
public class TicketConsumer {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final TicketOracleRepository repository;

    @Value("${app.rabbitmq.queue}")
    private String queueName;

    @Value("${app.rabbitmq.error-queue}")
    private String errorQueueName;

    public TicketConsumer(RabbitTemplate rabbitTemplate,
                          ObjectMapper objectMapper,
                          TicketOracleRepository repository) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.repository = repository;
    }

    public Map<String, Object> procesar() {

        return rabbitTemplate.execute(channel -> {

            GetResponse response = channel.basicGet(queueName, false);

            if (response == null) {
                return Map.<String, Object>of(
                        "estado", "COLA_VACIA",
                        "mensaje", "No hay tickets pendientes"
                );
            }

            long deliveryTag = response.getEnvelope().getDeliveryTag();

            TicketMessage ticket;

            try {
                ticket = objectMapper.readValue(
                        response.getBody(),
                        TicketMessage.class
                );

                int registros = repository.guardar(ticket);

                if (registros != 1) {
                    throw new IllegalStateException(
                            "No se pudo guardar el ticket"
                    );
                }

            } catch (Exception e) {

                channel.basicReject(deliveryTag, false);

                return Map.<String, Object>of(
                        "estado", "ERROR",
                        "mensaje", "Error al procesar el ticket",
                        "colaDestino", errorQueueName
                );
            }

            channel.basicAck(deliveryTag, false);

            return Map.<String, Object>of(
                    "estado", "PROCESADO",
                    "mensaje", "Ticket almacenado en Oracle Cloud",
                    "nombreArchivo", ticket.nombreArchivo(),
                    "operacion", ticket.operacion()
            );
        });
    }
}
