package com.duocuc.tickets_app.model;

public record TicketMessage(
        String eventoId,
        String usuarioId,
        String nombreArchivo,
        String keyS3,
        String contenido,
        String operacion,
        String estado
) {
}
