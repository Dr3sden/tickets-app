package com.duocuc.tickets_app.service;

import com.duocuc.tickets_app.model.TicketData;
import com.duocuc.tickets_app.model.TicketMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);
    private final TicketEfsService efs;
    private final S3Service s3;
    private final TicketProducer producer;

    public TicketService(TicketEfsService efs, S3Service s3,
                         TicketProducer producer) {
        this.efs = efs;
        this.s3 = s3;
        this.producer = producer;
    }

    public Map<String, Object> generar(String evento, String usuario, String estado,
                                       long precio, String detalle) throws IOException {
        TicketData ticket = TicketData.crear(evento, usuario, estado, precio, detalle);
        Path archivo = efs.generarTicketEnEfs(ticket);
        String key = TicketData.key(evento, usuario, archivo.getFileName().toString());
        String contenido = Files.readString(archivo, StandardCharsets.UTF_8);

        guardar(key, archivo);
        publicar(key, contenido, "GENERAR", ticket.estado());

        return respuesta(key, ticket);
    }

    public Map<String, Object> subir(String evento, String usuario,
                                    MultipartFile archivo) throws IOException {
        TicketData.validarId(evento);
        TicketData.validarId(usuario);

        if (archivo.isEmpty() || archivo.getSize() > 65536)
            throw new IllegalArgumentException("Archivo vacio o superior a 64 KB");

        TicketData ticket = TicketData.desdeTexto(
                new String(archivo.getBytes(), StandardCharsets.UTF_8));

        if (!evento.equals(ticket.eventoId()) || !usuario.equals(ticket.usuarioId()))
            throw new IllegalArgumentException("Evento o usuario no coincide con el archivo");

        String key = TicketData.key(evento, usuario, "ticket_" + UUID.randomUUID() + ".txt");
        String contenido = ticket.aTexto();

        s3.subirArchivo(key, contenido.getBytes(StandardCharsets.UTF_8));
        publicar(key, contenido, "SUBIR", ticket.estado());

        return respuesta(key, ticket);
    }

    public byte[] descargar(String key) {
        comprobar(key);
        return s3.descargarArchivo(key);
    }

    public Map<String, Object> modificar(String evento, String usuario, String nombre,
            String estado, Long precio, String detalle) throws IOException {

        String key = TicketData.key(evento, usuario, nombre);
        byte[] actual = descargar(key);
        TicketData anterior;

        try {
            anterior = TicketData.desdeTexto(
                    new String(actual, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            if (estado == null || precio == null || detalle == null)
                throw new IllegalArgumentException(
                        "Ticket antiguo: indique estado, precio y detalle");

            anterior = TicketData.crear(evento, usuario, estado, precio, detalle);
        }

        TicketData ticket = new TicketData(evento, usuario,
                estado == null ? anterior.estado() : estado,
                precio == null ? anterior.precio() : precio,
                detalle == null ? anterior.detalle() : detalle,
                anterior.fecha());

        Path archivo = efs.generarTicketEnEfs(ticket);
        String contenido = Files.readString(archivo, StandardCharsets.UTF_8);

        guardar(key, archivo);
        publicar(key, contenido, "MODIFICAR", ticket.estado());

        return respuesta(key, ticket);
    }

    public void eliminar(String key) {
        byte[] actual = descargar(key);
        String contenido = new String(actual, StandardCharsets.UTF_8);

        s3.eliminarArchivo(key);
        publicar(key, contenido, "ELIMINAR", "ELIMINADO");
    }

    public List<String> historial(String evento, String usuario) {
        return s3.listarArchivos(
                prefijoEvento(evento) + TicketData.validarId(usuario) + "/");
    }

    public byte[] descargarPorEvento(String evento) throws IOException {
        return zip(s3.listarArchivos(prefijoEvento(evento)));
    }

    public byte[] descargarPorUsuario(String usuario) throws IOException {
        TicketData.validarId(usuario);

        return zip(s3.listarArchivos("eventos/").stream()
                .filter(k -> k.split("/")[2].equals(usuario)).toList());
    }

    public Map<String, Object> estadisticas(String evento) {
        List<String> keys = s3.listarArchivos(prefijoEvento(evento));

        long vendidos = 0;
        long reservados = 0;
        long ingresos = 0;
        long montoReservado = 0;

        for (String key : keys) {
            byte[] contenido = s3.descargarArchivo(key);

            try {
                TicketData ticket = TicketData.desdeTexto(
                        new String(contenido, StandardCharsets.UTF_8));

                if (!evento.equals(ticket.eventoId()) ||
                        !key.split("/")[2].equals(ticket.usuarioId()))
                    continue;

                if (ticket.estado().equals("VENDIDO")) {
                    vendidos++;
                    ingresos += ticket.precio();
                } else {
                    reservados++;
                    montoReservado += ticket.precio();
                }
            } catch (IllegalArgumentException e) {
                continue;
            }
        }

        return Map.of(
                "eventoId", evento,
                "totalTickets", keys.size(),
                "ticketsVendidos", vendidos,
                "ticketsReservados", reservados,
                "ticketsSinClasificar", keys.size() - vendidos - reservados,
                "ingresosTotalesCLP", ingresos,
                "montoReservadoCLP", montoReservado);
    }

    private void publicar(String key, String contenido,
                          String operacion, String estado) {

        String[] partes = key.split("/");

        TicketMessage mensaje = new TicketMessage(
                partes[1],
                partes[2],
                partes[3],
                key,
                contenido,
                operacion,
                estado
        );

        producer.enviar(mensaje);
    }

    private void guardar(String key, Path archivo) {
        s3.subirArchivo(key, archivo);

        try {
            Files.deleteIfExists(archivo);
        } catch (IOException e) {
            log.warn("No se pudo limpiar el temporal EFS", e);
        }
    }

    private void comprobar(String key) {
        if (!TicketData.keyValida(key))
            throw new IllegalArgumentException("Clave S3 no valida");

        if (!s3.existeArchivo(key))
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Ticket no encontrado");
    }

    private String prefijoEvento(String evento) {
        return "eventos/" + TicketData.validarId(evento) + "/";
    }

    private Map<String, Object> respuesta(String key, TicketData ticket) {
        return Map.of(
                "keyS3", key,
                "nombreArchivo", key.substring(key.lastIndexOf('/') + 1),
                "ticket", ticket);
    }

    private byte[] zip(List<String> keys) throws IOException {
        if (keys.isEmpty())
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "No hay tickets");

        if (keys.size() > 100)
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE, "Maximo 100 tickets");

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        long total = 0;

        try (ZipOutputStream zip = new ZipOutputStream(salida)) {
            for (String key : keys) {
                byte[] bytes = s3.descargarArchivo(key);
                total += bytes.length;

                if (total > 8L * 1024 * 1024)
                    throw new ResponseStatusException(
                            HttpStatus.PAYLOAD_TOO_LARGE, "Maximo 8 MB");

                zip.putNextEntry(new ZipEntry(key));
                zip.write(bytes);
                zip.closeEntry();
            }
        }

        return salida.toByteArray();
    }
}
