package com.duocuc.tickets_app.controller;

import com.duocuc.tickets_app.service.TicketService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {
    private final TicketService tickets;

    public TicketController(TicketService tickets) {
        this.tickets = tickets;
    }

    @PostMapping("/generar")
    public ResponseEntity<?> generar(@RequestParam String eventoId, @RequestParam String usuarioId,
            @RequestParam(defaultValue = "RESERVADO") String estado,
            @RequestParam(defaultValue = "0") long precio,
            @RequestParam(defaultValue = "Entrada general") String detalle) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tickets.generar(eventoId, usuarioId, estado, precio, detalle));
    }

    @PostMapping(value = "/subir", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> subir(@RequestParam String eventoId, @RequestParam String usuarioId,
            @RequestParam MultipartFile archivo) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED).body(tickets.subir(eventoId, usuarioId, archivo));
    }

    @GetMapping("/descargar")
    public ResponseEntity<byte[]> descargar(@RequestParam String keyS3) {
        byte[] contenido = tickets.descargar(keyS3);
        return adjunto(contenido, keyS3.substring(keyS3.lastIndexOf('/') + 1), "text/plain; charset=UTF-8");
    }

    @GetMapping("/descargar/usuario")
    public ResponseEntity<byte[]> descargarUsuario(@RequestParam String usuarioId) throws IOException {
        return adjunto(tickets.descargarPorUsuario(usuarioId), "tickets_" + usuarioId + ".zip", "application/zip");
    }

    @GetMapping("/descargar/evento")
    public ResponseEntity<byte[]> descargarEvento(@RequestParam String eventoId) throws IOException {
        return adjunto(tickets.descargarPorEvento(eventoId), "tickets_" + eventoId + ".zip", "application/zip");
    }

    @PutMapping("/modificar")
    public ResponseEntity<?> modificar(@RequestParam String eventoId, @RequestParam String usuarioId,
            @RequestParam String nombreArchivo, @RequestParam(required = false) String estado,
            @RequestParam(required = false) Long precio, @RequestParam(required = false) String detalle)
            throws IOException {
        return ResponseEntity.ok(tickets.modificar(eventoId, usuarioId, nombreArchivo, estado, precio, detalle));
    }

    @DeleteMapping("/eliminar")
    public ResponseEntity<?> eliminar(@RequestParam String keyS3) {
        tickets.eliminar(keyS3);
        return ResponseEntity.ok(Map.of("mensaje", "Ticket eliminado", "keyS3", keyS3));
    }

    @GetMapping("/historial")
    public List<String> historial(@RequestParam String eventoId, @RequestParam String usuarioId) {
        return tickets.historial(eventoId, usuarioId);
    }

    @GetMapping("/estadisticas")
    public Map<String, Object> estadisticas(@RequestParam String eventoId) {
        return tickets.estadisticas(eventoId);
    }

    private ResponseEntity<byte[]> adjunto(byte[] bytes, String nombre, String tipo) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(tipo))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
                .body(bytes);
    }
}