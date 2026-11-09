package com.duocuc.tickets_app.service;

import org.springframework.stereotype.Service;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class TicketEfsService {

    private final String EFS_PATH = "/app/efs";

    public String generarTicketEnEfs(String eventoId, String usuarioId, String contenido) throws IOException {
        Path directorio = Paths.get(EFS_PATH, "evento_" + eventoId, "usuario_" + usuarioId);
        if (!Files.exists(directorio)) {
            Files.createDirectories(directorio);
        }
        String nombreArchivo = "ticket_" + System.currentTimeMillis() + ".txt";
        Path archivo = directorio.resolve(nombreArchivo);
        Files.writeString(archivo, contenido);
        return archivo.toString();
    }
}