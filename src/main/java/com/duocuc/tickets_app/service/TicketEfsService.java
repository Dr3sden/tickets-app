package com.duocuc.tickets_app.service;

import com.duocuc.tickets_app.model.TicketData;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

@Service
public class TicketEfsService {
    private final Path efsPath;

    public TicketEfsService(@Value("${app.efs.path}") String ruta) {
        this.efsPath = Path.of(ruta).toAbsolutePath().normalize();
    }

    public Path generarTicketEnEfs(TicketData ticket) throws IOException {
        Path directorio = efsPath.resolve("evento_" + ticket.eventoId())
                .resolve("usuario_" + ticket.usuarioId());
        Files.createDirectories(directorio);
        Path archivo = directorio.resolve("ticket_" + UUID.randomUUID() + ".txt");
        return Files.writeString(archivo, ticket.aTexto(), StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE);
    }
}