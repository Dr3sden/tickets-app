package com.duocuc.tickets_app.controller;

import com.duocuc.tickets_app.service.TicketConsumer;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/tickets")
public class TicketProcessingController {

    private final TicketConsumer consumer;

    public TicketProcessingController(TicketConsumer consumer) {
        this.consumer = consumer;
    }

    @PostMapping("/procesar")
    public ResponseEntity<Map<String, Object>> procesar() {

        Map<String, Object> resultado = consumer.procesar();

        if ("ERROR".equals(resultado.get("estado"))) {
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(resultado);
        }

        return ResponseEntity.ok(resultado);
    }
}
